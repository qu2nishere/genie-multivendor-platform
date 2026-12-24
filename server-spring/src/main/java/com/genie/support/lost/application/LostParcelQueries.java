// Màn "Hàng thất lạc và đòi hãng" — danh sách / chi tiết (API_SPEC 11.19; plan sửa sổ cái L03.09, L04.04)
package com.genie.support.lost.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.payment.claim.application.CarrierClaimFacade;
import com.genie.payment.claim.application.CarrierClaimFacade.ClaimView;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Thông tin đơn / vận đơn / ký quỹ đọc thẳng bảng (read-model — support không import domain của module khác). */
@Service
public class LostParcelQueries {

    public record OrderRef(long id, String code, String status, String paymentMethod) {
    }

    public record Row(ClaimView claim, OrderRef order, String trackingCode) {
    }

    public record Event(String status, OffsetDateTime occurredAt, String location, String description) {
    }

    /** Xem trước tiền khi xác nhận: khách nhận lại, Điểm hoàn, shop nhận, sàn ứng. */
    public record Preview(long customerCash, long customerCoins, long vendorNet, long platformAdvance) {
    }

    public record Detail(ClaimView claim, OrderRef order, String trackingCode, List<Event> events, Preview preview) {
    }

    public record Rows(List<Row> items, long total, Map<String, Long> counts) {
    }

    private final CarrierClaimFacade claims;
    private final JdbcTemplate jdbc;

    public LostParcelQueries(CarrierClaimFacade claims, JdbcTemplate jdbc) {
        this.claims = claims;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Rows list(String status, String kind, String carrier, int page, int size) {
        CarrierClaimFacade.ClaimPage p = claims.search(status, kind, carrier, page, size);
        List<Row> rows = p.items().stream().map(c -> new Row(c, order(c.orderId()), tracking(c))).toList();
        Map<String, Long> counts = new java.util.LinkedHashMap<>();
        for (String s : List.of("PENDING_REVIEW", "OPEN", "SETTLED", "WRITTEN_OFF", "DISMISSED")) {
            counts.put(s, claims.count(s, kind, carrier));
        }
        return new Rows(rows, p.total(), counts);
    }

    @Transactional(readOnly = true)
    public Detail detail(long id) {
        ClaimView c = claims.find(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        OrderRef o = order(c.orderId());
        List<Event> events = c.shipmentId() == null ? List.of() : jdbc.query("""
                SELECT event_status, occurred_at, location, description FROM shipment_events
                WHERE shipment_id = ? ORDER BY occurred_at, id""",
                (rs, n) -> new Event(rs.getString(1), rs.getObject(2, OffsetDateTime.class), rs.getString(3),
                        rs.getString(4)), c.shipmentId());
        return new Detail(c, o, tracking(c), events, preview(c, o));
    }

    private Preview preview(ClaimView c, OrderRef o) {
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT o.grand_total, o.refunded_amount, o.coin_discount_amount, o.payment_confirmed_at,
                       coalesce(e.net_amount, 0) AS net_amount
                FROM orders o LEFT JOIN escrow_ledgers e ON e.order_id = o.id WHERE o.id = ?""", c.orderId());
        long grand = whole(row.get("grand_total"));
        long refunded = whole(row.get("refunded_amount"));
        long coins = whole(row.get("coin_discount_amount"));
        boolean cod = "COD".equals(o.paymentMethod());
        boolean paid = !cod && row.get("payment_confirmed_at") != null;
        long cash = paid ? Math.max(grand - refunded, 0) : 0;
        long advance = cod ? grand : cash;
        return new Preview(cash, coins, whole(row.get("net_amount")), advance);
    }

    private OrderRef order(long orderId) {
        return jdbc.query("SELECT id, order_code, status, payment_method FROM orders WHERE id = ?",
                (rs, n) -> new OrderRef(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)), orderId)
                .stream().findFirst().orElse(new OrderRef(orderId, null, null, null));
    }

    private String tracking(ClaimView c) {
        if (c.shipmentId() == null) {
            return null;
        }
        return jdbc.queryForList("SELECT tracking_code FROM shipment_trackings WHERE id = ?", String.class, c.shipmentId())
                .stream().findFirst().orElse(null);
    }

    private static long whole(Object v) {
        return v == null ? 0 : ((BigDecimal) v).longValue();
    }
}
