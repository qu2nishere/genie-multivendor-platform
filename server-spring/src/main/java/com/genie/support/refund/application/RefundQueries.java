// Đọc yêu cầu trả hàng cho 3 màn (khách 7.2/D19, shop 10.4, Admin 11.4) — read-model SQL (plan C8 D6, D14, D19)
package com.genie.support.refund.application;

import com.genie.common.domain.RefundClosure;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.refund.application.RefundPaymentFacade;
import com.genie.support.refund.domain.AtFaultParty;
import com.genie.support.refund.domain.DisputeOutcome;
import com.genie.support.refund.domain.EvidenceRole;
import com.genie.support.refund.domain.RefundReasonCode;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * JOIN thẳng {@code orders}, {@code order_items}, {@code customer_profiles}, {@code vendor_profiles} (read-model như C10 —
 * không import domain của module khác). Bằng chứng trả link ký tạm 10 phút; người gọi đã kiểm quyền xem.
 */
@Component
public class RefundQueries {

    static final int MAX_SIZE = 100;
    private static final Set<String> CLOSED_WITHOUT_REFUND = Set.of("REJECTED", "RETURN_FAILED");

    /** Một dòng yêu cầu + đơn. */
    public record Row(long id, long orderId, String status, String requestType, String reason, long refundAmount,
               String evidenceRequestNote, OffsetDateTime evidenceRequestedAt, String resolutionNote,
               OffsetDateTime shopResponseDueAt, OffsetDateTime shopRejectedAt, OffsetDateTime returnDueAt,
               OffsetDateTime returnShippedAt, OffsetDateTime resolvedAt, OffsetDateTime requestedAt,
               String refundBankMasked, String refundBankSnapshot, String customerNote, boolean systemGenerated,
               OffsetDateTime disputedAt, String disputeOutcome, long shippingRefund, long coinRefund, String refundCode,
               String orderCode, String paymentMethod, long customerId, long vendorUserId, String customerName,
               Long shopId, String shopName, String atFault, long returnFee, long outboundFee, long refundGross,
               long orderNetPaid, Long resolvedByStaffId) {

        /** Đã duyệt → bên chụp lúc duyệt; chưa → theo lý do khách chọn. Yêu cầu hệ thống → {@code null}. */
        String atFaultParty() {
            if (atFault != null || systemGenerated) {
                return atFault;
            }
            return AtFaultParty.of(RefundReasonCode.valueOf(reason), disputeOutcome == null ? null
                    : DisputeOutcome.valueOf(disputeOutcome)).name();
        }

        public String code() {
            return "RFN-" + String.format("%04d", id);
        }
    }

    private static final String SELECT = """
            SELECT r.id, r.order_id, r.status, r.request_type, r.reason, r.refund_amount, r.evidence_request_note,
                   r.evidence_requested_at, r.resolution_note, r.shop_response_due_at, r.shop_rejected_at, r.return_due_at,
                   r.return_shipped_at, r.resolved_at, r.requested_at, r.refund_bank_masked, r.refund_bank_snapshot_json,
                   r.customer_note, r.system_generated, r.disputed_at, r.dispute_outcome, r.shipping_refund_amount,
                   r.coin_refund_amount, r.refund_code, r.at_fault_party, r.return_shipping_fee,
                   r.outbound_shipping_charge, r.refund_gross_amount, r.resolved_by_staff_id,
                   o.grand_total - o.refunded_amount AS order_net_paid,
                   o.order_code, o.payment_method, o.customer_id, o.vendor_id,
                   cp.full_name AS customer_name, vp.id AS shop_id, vp.shop_name
            FROM refund_requests r
            JOIN orders o ON o.id = r.order_id
            LEFT JOIN customer_profiles cp ON cp.user_id = o.customer_id
            LEFT JOIN vendor_profiles vp ON vp.user_id = o.vendor_id
            """;

    /** Trạng thái Admin (API 11.4) ← trạng thái gốc; trước khi lên sàn không hiện ở Admin. */
    static final Map<String, List<String>> ADMIN_STATUS = Map.of(
            "OPEN", List.of("DISPUTED"),
            "AWAITING_RETURN", List.of("AWAITING_RETURN_SHIPMENT"),
            "REFUNDED", List.of("APPROVED", "REFUNDED"),
            "DENIED", List.of("REJECTED", "RETURN_FAILED"));

    private final JdbcTemplate jdbc;
    private final RefundEvidenceFiles files;
    private final RefundPaymentFacade payments;
    private final EscrowFacade escrows;
    private final RefundBankAccounts banks;

    public RefundQueries(JdbcTemplate jdbc, RefundEvidenceFiles files, RefundPaymentFacade payments,
                         EscrowFacade escrows, RefundBankAccounts banks) {
        this.jdbc = jdbc;
        this.files = files;
        this.payments = payments;
        this.escrows = escrows;
        this.banks = banks;
    }

    // ===== khách =====

    /** Yêu cầu của khách (chỉ của đơn khách đó). */
    public Optional<Row> forCustomer(long refundRequestId, long customerId) {
        return one(SELECT + " WHERE r.id = ? AND o.customer_id = ?", refundRequestId, customerId);
    }

    public Optional<Row> forVendor(long refundRequestId, long vendorUserId) {
        return one(SELECT + " WHERE r.id = ? AND o.vendor_id = ? AND r.system_generated = FALSE", refundRequestId,
                vendorUserId);
    }

    public Optional<Row> byId(long refundRequestId) {
        return one(SELECT + " WHERE r.id = ?", refundRequestId);
    }

    @Transactional(readOnly = true)
    public Page<RefundViews.Buyer> buyerPage(long customerId, int page, int size) {
        PageRequest p = pageRequest(page, size);
        Long total = jdbc.queryForObject("SELECT count(*) FROM refund_requests r JOIN orders o ON o.id = r.order_id "
                + "WHERE o.customer_id = ?", Long.class, customerId);
        List<RefundViews.Buyer> items = jdbc.query(SELECT + " WHERE o.customer_id = ? ORDER BY r.id DESC LIMIT ? OFFSET ?",
                RefundQueries::row, customerId, p.getPageSize(), p.getOffset()).stream().map(RefundQueries::buyer).toList();
        return new PageImpl<>(items, p, total == null ? 0 : total);
    }

    public static RefundViews.Buyer buyer(Row r) {
        return new RefundViews.Buyer(r.id(), r.code(), r.orderId(), r.status(), r.requestType(), r.reason(),
                r.refundAmount(), message(r).text(), message(r).fromName(), RefundClosure.name(closed(r)), deadline(r),
                r.refundBankMasked(), r.resolvedAt());
    }

    @Transactional(readOnly = true)
    public RefundViews.BuyerDetail buyerDetail(Row r, List<String> actions) {
        return new RefundViews.BuyerDetail(r.id(), r.code(), r.orderId(), r.orderCode(), r.status(), r.requestType(),
                r.reason(), r.customerNote(), r.refundAmount(), r.shippingRefund(), r.coinRefund(), message(r).text(),
                message(r).fromName(), RefundClosure.name(closed(r)), deadline(r), r.refundBankMasked(), r.requestedAt(), r.resolvedAt(), items(r.id()), evidence(r.id()),
                actions);
    }

    // ===== shop =====

    @Transactional(readOnly = true)
    public Page<RefundViews.Seller> sellerPage(long vendorUserId, String status, int page, int size) {
        PageRequest p = pageRequest(page, size);
        String where = " WHERE o.vendor_id = ? AND r.system_generated = FALSE"
                + (status == null || status.isBlank() ? "" : " AND r.status = ?");
        Object[] args = status == null || status.isBlank() ? new Object[] {vendorUserId}
                : new Object[] {vendorUserId, status.trim().toUpperCase()};
        Long total = jdbc.queryForObject("SELECT count(*) FROM refund_requests r JOIN orders o ON o.id = r.order_id"
                + where, Long.class, args);
        List<Object> withPage = new ArrayList<>(List.of(args));
        withPage.add(p.getPageSize());
        withPage.add(p.getOffset());
        List<RefundViews.Seller> items = jdbc.query(SELECT + where + " ORDER BY r.id DESC LIMIT ? OFFSET ?",
                RefundQueries::row, withPage.toArray()).stream().map(this::seller).toList();
        return new PageImpl<>(items, p, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public RefundViews.Seller seller(Row r) {
        List<RefundViews.SellerItem> items = items(r.id()).stream()
                .map(i -> new RefundViews.SellerItem(i.productName(), i.variantName(), i.sku(), i.quantity())).toList();
        return new RefundViews.Seller(r.id(), r.code(), new RefundViews.OrderRef(r.orderId(), r.orderCode()),
                r.customerName(), items, r.requestType(), r.reason(), evidence(r.id()), r.refundAmount(), r.status(),
                deadline(r), r.evidenceRequestedAt() != null, message(r).text(), r.atFaultParty(), shippingCharge(r));
    }

    /** {@code null} khi shop không phải chịu ship: lỗi hãng, yêu cầu hệ thống, yêu cầu bị bác. */
    private RefundViews.ShippingCharge shippingCharge(Row r) {
        if (!AtFaultParty.VENDOR.name().equals(r.atFaultParty()) || CLOSED_WITHOUT_REFUND.contains(r.status())) {
            return null;
        }
        if ("REFUNDED".equals(r.status())) {
            return new RefundViews.ShippingCharge(r.returnFee(), r.outboundFee(), r.returnFee() + r.outboundFee(), false);
        }
        EscrowFacade.ReturnCharge c = escrows.returnCharge(r.orderId(), r.id(),
                "RETURN_AND_REFUND".equals(r.requestType()), r.refundAmount() == r.orderNetPaid(), r.refundGross());
        return new RefundViews.ShippingCharge(c.returnFee(), c.outboundFee(), c.total(), true);
    }

    // ===== Admin =====

    @Transactional(readOnly = true)
    public Page<RefundViews.Dispute> adminPage(String status, int page, int size) {
        PageRequest p = pageRequest(page, size);
        List<String> raw = status == null || status.isBlank() ? null : ADMIN_STATUS.get(status.trim().toUpperCase());
        if (status != null && !status.isBlank() && raw == null) {
            return new PageImpl<>(List.of(), p, 0);
        }
        List<String> statuses = raw == null ? ADMIN_STATUS.values().stream().flatMap(List::stream).toList() : raw;
        String in = String.join(",", statuses.stream().map(s -> "'" + s + "'").toList());
        Long total = jdbc.queryForObject("SELECT count(*) FROM refund_requests r WHERE r.status IN (" + in + ")",
                Long.class);
        List<RefundViews.Dispute> items = jdbc.query(SELECT + " WHERE r.status IN (" + in + ") "
                        + "ORDER BY coalesce(r.disputed_at, r.updated_at) DESC, r.id DESC LIMIT ? OFFSET ?",
                RefundQueries::row, p.getPageSize(), p.getOffset()).stream().map(this::dispute).toList();
        return new PageImpl<>(items, p, total == null ? 0 : total);
    }

    /** {@code summary.counts} theo trạng thái Admin. */
    @Transactional(readOnly = true)
    public Map<String, Object> adminCounts() {
        Map<String, Object> counts = new LinkedHashMap<>();
        ADMIN_STATUS.keySet().stream().sorted().forEach(k -> counts.put(k, 0L));
        jdbc.query("SELECT status, count(*) FROM refund_requests GROUP BY status", rs -> {
            String s = rs.getString(1);
            long n = rs.getLong(2);
            ADMIN_STATUS.forEach((k, v) -> {
                if (v.contains(s)) {
                    counts.merge(k, n, (a, b) -> (Long) a + (Long) b);
                }
            });
        });
        return Map.of("counts", counts);
    }

    @Transactional(readOnly = true)
    public RefundViews.Dispute dispute(Row r) {
        List<RefundViews.Evidence> ev = evidence(r.id());
        List<RefundViews.Media> customer = ev.stream().filter(e -> EvidenceRole.CUSTOMER.name().equals(e.uploadedBy()))
                .map(e -> new RefundViews.Media(e.mediaType(), e.url())).toList();
        List<RefundViews.Media> shop = ev.stream().filter(e -> EvidenceRole.VENDOR.name().equals(e.uploadedBy()))
                .map(e -> new RefundViews.Media(e.mediaType(), e.url())).toList();
        Optional<RefundBankAccounts.Account> account = banks.decrypt(r.refundBankSnapshot());
        String toAccount = account.map(a -> a.masked() + " · " + a.accountHolder()).orElse(r.refundBankMasked());
        Optional<EscrowFacade.EscrowSnapshot> escrow = escrows.snapshot(r.orderId());
        RefundViews.RefundBlock refund = payments.ofRequest(r.id()).map(v -> block(v, r, account, toAccount))
                .orElseGet(() -> awaitingBlock(r, escrow, account, toAccount));
        List<String> suggested = "COUNTERFEIT".equals(r.reason())
                && ("REFUND_NOW".equals(r.disputeOutcome()) || "RETURN_THEN_REFUND".equals(r.disputeOutcome()))
                ? List.of("LOCK_PRODUCT") : List.of();
        return new RefundViews.Dispute(r.id(), r.code(), new RefundViews.AdminOrder(r.orderId(), r.orderCode(),
                r.paymentMethod()), new RefundViews.Party(r.customerId(), r.customerName()),
                new RefundViews.Party(r.shopId() == null ? 0 : r.shopId(), r.shopName()), r.reason(), r.refundAmount(),
                adminStatus(r.status()), r.status(), r.disputedAt() == null ? r.requestedAt() : r.disputedAt(),
                customer, shop, toAccount, escrow.map(e -> new RefundViews.EscrowRef(e.id(), e.status(),
                        escrows.refundInFlight(r.orderId()))).orElse(null),
                refund, r.resolutionNote(), r.disputeOutcome(), r.systemGenerated(), r.resolvedAt(), suggested,
                r.atFaultParty(), shippingCharge(r));
    }

    /** Khối {@code refund} (API 11.4) của một lệnh hoàn — sau {@code sync / retry / mark-transferred}. */
    @Transactional(readOnly = true)
    public RefundViews.RefundBlock refundBlock(long paymentRefundId) {
        RefundPaymentFacade.RefundView v = payments.view(paymentRefundId);
        Row r = byId(v.refundRequestId()).orElseThrow();
        Optional<RefundBankAccounts.Account> account = banks.decrypt(r.refundBankSnapshot());
        String toAccount = account.map(a -> a.masked() + " · " + a.accountHolder()).orElse(r.refundBankMasked());
        return block(v, r, account, toAccount);
    }

    static String adminStatus(String raw) {
        return ADMIN_STATUS.entrySet().stream().filter(e -> e.getValue().contains(raw)).map(Map.Entry::getKey)
                .findFirst().orElse("PENDING_SHOP");
    }

    private RefundViews.RefundBlock block(RefundPaymentFacade.RefundView v, Row r,
                                          Optional<RefundBankAccounts.Account> account, String toAccount) {
        RefundViews.ManualTransfer manual = v.manual() ? new RefundViews.ManualTransfer(toAccount, r.refundCode(),
                account.map(RefundBankAccounts.Account::bankCode).orElse(null),
                account.map(RefundBankAccounts.Account::accountNumber).orElse(null),
                account.map(RefundBankAccounts.Account::accountHolder).orElse(null), false) : null;
        return new RefundViews.RefundBlock(v.id(), v.manual() ? null : "VNPAY", v.originalTransactionId(),
                v.gatewayRefundId(), v.amount(), v.status(), v.createdAt(), manual, v.failureReason());
    }

    /** Yêu cầu đã duyệt nhưng chưa có lệnh hoàn: COD chờ đối soát (D11) / ký quỹ đang phong tỏa. */
    private RefundViews.RefundBlock awaitingBlock(Row r, Optional<EscrowFacade.EscrowSnapshot> escrow,
                                                  Optional<RefundBankAccounts.Account> account, String toAccount) {
        if (!"APPROVED".equals(r.status()) || !"COD".equals(r.paymentMethod())
                || escrow.map(EscrowFacade.EscrowSnapshot::funded).orElse(true)) {
            return null;
        }
        return new RefundViews.RefundBlock(0, null, null, null, r.refundAmount(), "PENDING", null,
                new RefundViews.ManualTransfer(toAccount, r.refundCode(),
                        account.map(RefundBankAccounts.Account::bankCode).orElse(null),
                        account.map(RefundBankAccounts.Account::accountNumber).orElse(null),
                        account.map(RefundBankAccounts.Account::accountHolder).orElse(null), true), null);
    }

    // ===== dùng chung =====

    public List<RefundViews.Item> items(long refundRequestId) {
        return jdbc.query("""
                SELECT i.order_item_id, oi.product_name_snapshot, coalesce(oi.variant_name_snapshot, oi.sku_snapshot),
                       i.quantity, i.item_refund_amount, oi.sku_snapshot
                FROM refund_request_items i JOIN order_items oi ON oi.id = i.order_item_id
                WHERE i.refund_request_id = ? ORDER BY i.id""", (rs, n) -> new RefundViews.Item(rs.getLong(1),
                rs.getString(2), rs.getString(3), rs.getInt(4), money(rs.getBigDecimal(5)), rs.getString(6)),
                refundRequestId);
    }

    public List<RefundViews.Evidence> evidence(long refundRequestId) {
        return files.of(refundRequestId).stream().map(e -> new RefundViews.Evidence(files.signedUrl(e.getMediaUrl()),
                e.getMediaType().name(), e.getMediaUrl().substring(e.getMediaUrl().lastIndexOf('/') + 1),
                e.getUploadedByRole().name(), e.getSubmissionRound())).toList();
    }

    /** Hạn của bước hiện tại (API 7.2 {@code deadline_at}). */
    static OffsetDateTime deadline(Row r) {
        return switch (r.status()) {
            case "REQUESTED" -> r.shopResponseDueAt();
            case "AWAITING_EVIDENCE" -> RefundNotifier.plus48h(r.evidenceRequestedAt());
            case "SHOP_REJECTED" -> RefundNotifier.plus48h(r.shopRejectedAt());
            case "AWAITING_RETURN_SHIPMENT" -> r.returnShippedAt() == null ? r.returnDueAt() : null;
            default -> null;
        };
    }

    private static RefundClosure.CloseReason closed(Row r) {
        return RefundClosure.reasonOf(r.status(), r.resolvedByStaffId(), r.shopRejectedAt(), r.resolvedAt());
    }

    /** Lời nhắn cho khách kèm người viết; câu do hệ thống tự ghi khi quá hạn không đưa ra đây. */
    private static RefundClosure.Message message(Row r) {
        return RefundClosure.messageOf(r.status(), closed(r), r.evidenceRequestNote(), r.resolutionNote());
    }

    private Optional<Row> one(String sql, Object... args) {
        return jdbc.query(sql, RefundQueries::row, args).stream().findFirst();
    }

    static PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(1, page) - 1, Math.min(MAX_SIZE, Math.max(1, size)));
    }

    static Row row(ResultSet rs, int n) throws SQLException {
        return new Row(rs.getLong("id"), rs.getLong("order_id"), rs.getString("status"), rs.getString("request_type"),
                rs.getString("reason"), money(rs.getBigDecimal("refund_amount")), rs.getString("evidence_request_note"),
                rs.getObject("evidence_requested_at", OffsetDateTime.class), rs.getString("resolution_note"),
                rs.getObject("shop_response_due_at", OffsetDateTime.class),
                rs.getObject("shop_rejected_at", OffsetDateTime.class), rs.getObject("return_due_at", OffsetDateTime.class),
                rs.getObject("return_shipped_at", OffsetDateTime.class), rs.getObject("resolved_at", OffsetDateTime.class),
                rs.getObject("requested_at", OffsetDateTime.class), rs.getString("refund_bank_masked"),
                rs.getString("refund_bank_snapshot_json"), rs.getString("customer_note"), rs.getBoolean("system_generated"),
                rs.getObject("disputed_at", OffsetDateTime.class), rs.getString("dispute_outcome"),
                money(rs.getBigDecimal("shipping_refund_amount")), money(rs.getBigDecimal("coin_refund_amount")),
                rs.getString("refund_code"), rs.getString("order_code"), rs.getString("payment_method"),
                rs.getLong("customer_id"), rs.getLong("vendor_id"), rs.getString("customer_name"),
                rs.getObject("shop_id", Long.class), rs.getString("shop_name"), rs.getString("at_fault_party"),
                money(rs.getBigDecimal("return_shipping_fee")), money(rs.getBigDecimal("outbound_shipping_charge")),
                money(rs.getBigDecimal("refund_gross_amount")), money(rs.getBigDecimal("order_net_paid")),
                rs.getObject("resolved_by_staff_id", Long.class));
    }

    static long money(BigDecimal v) {
        return v == null ? 0 : v.longValue();
    }
}
