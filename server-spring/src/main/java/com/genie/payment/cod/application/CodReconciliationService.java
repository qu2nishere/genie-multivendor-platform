// Đối soát tiền thu hộ COD với bảng kê của hãng (UC-LOG-03 luồng phụ; API_SPEC 11.7; plan C4 D16, N7; plan sửa C4 Q1)
package com.genie.payment.cod.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.ClientInfo;
import com.genie.order.checkout.application.OrderMoney;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.payment.escrow.application.EscrowFacade;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mỗi dòng bảng kê khớp đúng một vận đơn COD của hãng của phiên: {@code MATCHED} (đơn COD {@code DELIVERED}, số tiền =
 * {@code grand_total}), {@code AMOUNT_MISMATCH}, {@code NOT_FOUND}, {@code ALREADY_RECONCILED} (đã nạp / lặp trong tệp).
 * Σ(tiền − phí) phải bằng tiền thực nhận, lệch → {@code 422 GNE-LOG-4221} kèm bảng. <b>Xác nhận chỉ khi mọi dòng
 * {@code MATCHED}</b> (Q1 — tiền vào là một khoản gộp, ghi nhận một phần để lại tiền không giải thích được); xác nhận lại
 * phiên {@code DONE} → trả kết quả cũ, không ghi gì thêm.
 */
@Service
@RequiredArgsConstructor
public class CodReconciliationService {

    static final int MAX_LINES = 10_000;
    private static final long MAX_AMOUNT = 999_999_999_999_999L;

    private final JdbcTemplate jdbc;
    private final EscrowFacade escrow;
    private final OrderPaymentFacade orders;
    private final AuditLogger audit;
    private final Clock clock;
    private final ObjectMapper json;

    private static final String SELECT = """
            SELECT id, remittance_code AS code, carrier_type AS carrier, received_amount, received_at, bank_reference,
                   status, statement_file_name, lines_json::text AS statement
            FROM cod_remittances
            """;

    /** Bộ lọc danh sách — cùng giá trị với cột {@code cod_remittances.status}. */
    public enum RemittanceFilter { WAITING, DONE }

    public record Checked(String trackingCode, long amount, long fee, long statementAmount, Long orderId,
                          String orderCode, Long orderAmount, String result) {
    }

    public record Totals(long statementNet, long receivedAmount, int matchedCount, boolean isBalanced) {
    }

    public record Preview(List<Checked> lines, Totals totals) {
    }

    /** {@code status} null = mọi phiên. */
    @Transactional(readOnly = true)
    public Page<Map<String, Object>> list(RemittanceFilter status, int page, int size) {
        PageRequest paging = PageRequest.of(Math.max(page, 1) - 1, Math.clamp(size, 1, 100));
        List<Map<String, Object>> rows = jdbc.queryForList(
                SELECT + " WHERE (?::text IS NULL OR status = ?) ORDER BY received_at DESC, id DESC LIMIT ? OFFSET ?",
                name(status), name(status), paging.getPageSize(), paging.getOffset());
        rows.forEach(row -> row.remove("statement"));
        Long total = jdbc.queryForObject("SELECT count(*) FROM cod_remittances WHERE (?::text IS NULL OR status = ?)",
                Long.class, name(status), name(status));
        return new PageImpl<>(rows, paging, total == null ? 0 : total);
    }

    /** Số phiên và số tiền còn chờ bảng kê, tính trên mọi trang chứ không chỉ trang đang xem. */
    @Transactional(readOnly = true)
    public Map<String, Object> waitingSummary() {
        return jdbc.queryForMap("""
                SELECT count(*) AS waiting_count, COALESCE(sum(received_amount), 0) AS waiting_amount
                FROM cod_remittances WHERE status = 'WAITING'
                """);
    }

    private static String name(RemittanceFilter status) {
        return status == null ? null : status.name();
    }

    /** Chi tiết phiên; phiên đã đối soát kèm {@code lines} + {@code totals} đã lưu. */
    @Transactional(readOnly = true)
    public Map<String, Object> detail(long id) {
        Map<String, Object> row = remittance(id, false);
        String statement = (String) row.remove("statement");
        if (statement != null) {
            try {
                var saved = json.readTree(statement);
                row.put("lines", saved.path("lines"));
                row.put("totals", saved.path("totals"));
            } catch (JsonProcessingException e) {
                throw new IllegalStateException(e);
            }
        }
        return row;
    }

    @Transactional(readOnly = true)
    public Preview preview(long id, List<CodStatementParser.Line> lines) {
        return check(remittance(id, false), lines, false);
    }

    /** 🔁 Xác nhận: mỗi dòng → ký quỹ {@code HELD} + đơn {@code PAID} + bút toán; phiên {@code DONE}; audit. */
    @Transactional
    public int confirm(long id, String fileName, List<CodStatementParser.Line> lines, long staffId, ClientInfo client) {
        Map<String, Object> batch = remittance(id, true);
        if ("DONE".equals(batch.get("status"))) {
            try {
                return json.readValue((String) batch.get("statement"), Preview.class).totals().matchedCount();
            } catch (JsonProcessingException e) {
                throw new IllegalStateException(e);
            }
        }
        Preview checked = check(batch, lines, true);
        int unmatched = lines.size() - checked.totals().matchedCount();
        if (unmatched > 0) {
            throw new BusinessException(ErrorCode.COD_UNBALANCED,
                    "Còn " + unmatched + " dòng bảng kê chưa khớp — chỉ xác nhận khi mọi dòng khớp.",
                    Map.of("lines", checked.lines(), "totals", checked.totals()));
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (Checked row : checked.lines()) {
            OrderMoney money = orders.moneyOf(List.of(row.orderId())).getFirst();
            escrow.fundCod(money, row.fee(), now);
            orders.markCodRemitted(row.orderId(), now);
        }
        try {
            jdbc.update("""
                    UPDATE cod_remittances SET status = 'DONE', statement_file_name = ?, lines_json = cast(? AS jsonb),
                           reconciled_by_staff_id = ?, reconciled_at = ?
                    WHERE id = ?
                    """, fileName, json.writeValueAsString(checked), staffId, now, id);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        audit.record(AuditAction.COD_RECONCILED, audit.resolve(staffId), Long.toString(id),
                Map.of("funded_order_count", lines.size(), "received_amount", batch.get("received_amount")), client, true);
        return lines.size();
    }

    private Map<String, Object> remittance(long id, boolean lock) {
        return jdbc.queryForList(SELECT + " WHERE id = ?" + (lock ? " FOR UPDATE" : ""), id).stream().findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    /**
     * Trạng thái đơn COD (đã giao, {@code funded_at} trống) nhận tiền thu hộ được: {@code DELIVERED}, hoặc đang / vừa trả
     * hàng (plan C8 D23 — khớp {@code OrderLifecycleService.COD_REMITTABLE}; payment không import order..domain).
     */
    static final Set<String> REMITTABLE = Set.of("DELIVERED", "RETURN_REQUESTED", "RETURN_APPROVED", "RETURN_REJECTED",
            "COMPLETED");

    private Preview check(Map<String, Object> batch, List<CodStatementParser.Line> lines, boolean lock) {
        if (lines == null || lines.isEmpty() || lines.size() > MAX_LINES) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Bảng kê trống hoặc quá " + MAX_LINES + " dòng.");
        }
        List<Checked> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        long net = 0;
        int matches = 0;
        for (CodStatementParser.Line line : lines) {
            if (line == null || line.trackingCode() == null || line.trackingCode().isBlank() || line.amount() < 0
                    || line.amount() > MAX_AMOUNT || line.fee() < 0 || line.fee() > line.amount()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Dòng bảng kê không hợp lệ.");
            }
            List<Map<String, Object>> hits = jdbc.queryForList("""
                    SELECT o.id, o.order_code, o.status, o.grand_total, o.funded_at
                    FROM orders o JOIN shipment_trackings s ON s.order_id = o.id
                    WHERE s.direction = 'OUTBOUND' AND s.carrier_type = ? AND s.tracking_code = ?
                      AND o.payment_method = 'COD'
                    """ + (lock ? " FOR UPDATE OF o" : ""), batch.get("carrier"), line.trackingCode());
            Map<String, Object> hit = hits.isEmpty() ? null : hits.getFirst();
            Long orderAmount = hit == null ? null : ((Number) hit.get("grand_total")).longValue();
            String result;
            if (hit == null) {
                result = "NOT_FOUND";
            } else if (!seen.add(line.trackingCode()) || hit.get("funded_at") != null) {
                result = "ALREADY_RECONCILED";
            } else if (!REMITTABLE.contains((String) hit.get("status"))) {
                result = "NOT_FOUND";   // chưa giao xong — chưa được đối soát
            } else if (orderAmount != line.amount()) {
                result = "AMOUNT_MISMATCH";
            } else {
                result = "MATCHED";
                matches++;
            }
            out.add(new Checked(line.trackingCode(), line.amount(), line.fee(), line.amount(),
                    hit == null ? null : ((Number) hit.get("id")).longValue(),
                    hit == null ? null : (String) hit.get("order_code"), orderAmount, result));
            net = Math.addExact(net, line.amount() - line.fee());
        }
        long received = ((Number) batch.get("received_amount")).longValue();
        Totals totals = new Totals(net, received, matches, net == received);
        if (net != received) {
            throw new BusinessException(ErrorCode.COD_UNBALANCED, Map.of("lines", out, "totals", totals));
        }
        return new Preview(out, totals);
    }
}
