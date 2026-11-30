package com.genie.order.order;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.genie.common.domain.UserRole;
import com.genie.payment.PaymentTestSupport;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Dựng đơn cho test C5 (plan 2026-11-30 C5 mục 3.5): đặt hàng + thanh toán đi đúng luồng thật (C2 / C3); các bước của shop /
 * hãng (C4 chưa có) dựng bằng SQL — xác nhận, đang giao, đã giao, đối soát COD, vận đơn, yêu cầu trả hàng.
 */
public abstract class BuyerOrderTestSupport extends PaymentTestSupport {

    /** Một đơn con: {orderId, buyer, vendorUserId, variantId, sessionId}. */
    protected record One(long orderId, long buyer, long vendor, long variantId, long sessionId) {
    }

    /** Đơn VNPay đã thanh toán (IPN thành công) — đơn {@code PAID}, ký quỹ {@code HELD}, tồn đã trừ cứng. */
    protected One paidVnpay(long price) throws Exception {
        Placed p = placeOneShop("VNPAY", price);
        ipn(vnpayCallback(latestCode(p.sessionId()), p.amount(), true));
        return one(p);
    }

    /** Đơn VNPay chưa thanh toán (phiên còn chờ). */
    protected One pendingVnpay(long price) throws Exception {
        return one(placeOneShop("VNPAY", price));
    }

    /** Đơn COD vừa đặt — {@code PENDING_PAYMENT}, giữ chỗ đã chốt, ký quỹ {@code PENDING_FUNDING}. */
    protected One cod(long price) throws Exception {
        return one(placeOneShop("COD", price));
    }

    /** Thêm một đơn một shop cho khách {@code buyer} có sẵn (địa chỉ {@code addr}). VNPAY → đã thanh toán. */
    protected One orderFor(long buyer, long addr, String method, long price) throws Exception {
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        var sku = data.sku(shop, price, 10);
        long line = addLine(buyer, sku.variantId(), 1);
        var r = place(buyer, addr, method, line).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated()).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        if ("VNPAY".equals(method)) {
            ipn(vnpayCallback(latestCode(session), Long.parseLong(json(r, "$.data.summary.grand_total")), true));
        }
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        return new One(orderId, buyer, shop, sku.variantId(), session);
    }

    private One one(Placed p) {
        Map<String, Object> o = jdbc.queryForMap("SELECT id, vendor_id FROM orders WHERE checkout_session_id = ?",
                p.sessionId());
        return new One(((Number) o.get("id")).longValue(), p.buyer(), ((Number) o.get("vendor_id")).longValue(),
                p.a().variantId(), p.sessionId());
    }

    protected OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    protected void setStatus(long orderId, String status) {
        jdbc.update("UPDATE orders SET status = ? WHERE id = ?", status, orderId);
    }

    /** Hãng báo giao thành công lúc {@code at} (thay webhook C4): đơn {@code DELIVERED}, ký quỹ hẹn giải ngân {@code at + 7 ngày}. */
    protected void delivered(long orderId, OffsetDateTime at) {
        jdbc.update("""
                UPDATE orders SET status = 'DELIVERED', delivered_at = ?,
                       payment_confirmed_at = CASE WHEN payment_method = 'COD' THEN ? ELSE payment_confirmed_at END,
                       funding_status = CASE WHEN payment_method = 'COD' THEN 'PENDING' ELSE funding_status END
                WHERE id = ?""", at, at, orderId);
        jdbc.update("UPDATE escrow_ledgers SET release_eligible_at = ? WHERE order_id = ?", at.plusDays(7), orderId);
    }

    /** Staff đối soát COD (thay C4): ký quỹ đủ tiền {@code HELD}, đơn {@code PAID}. */
    protected void codRemitted(long orderId) {
        jdbc.update("UPDATE escrow_ledgers SET status = 'HELD', cod_funded_amount = gross_amount, funded_at = now() "
                + "WHERE order_id = ?", orderId);
        jdbc.update("UPDATE orders SET status = 'PAID', funding_status = 'FUNDED', funded_at = now() WHERE id = ?", orderId);
    }

    /** Vận đơn chiều đi + sự kiện hãng (thay C4). */
    protected long shipment(long orderId, OffsetDateTime pickedAt) {
        Long id = jdbc.queryForObject("""
                INSERT INTO shipment_trackings (order_id, direction, tracking_code, carrier_type, status)
                VALUES (?, 'OUTBOUND', ?, 'GHN', 'IN_TRANSIT') RETURNING id""", Long.class, orderId, "GHN" + orderId);
        jdbc.update("""
                INSERT INTO shipment_events (shipment_id, event_status, location, occurred_at, description, received_at)
                VALUES (?, 'PICKED_UP', 'Kho Q.1', ?, 'Đã lấy hàng', now())""", id, pickedAt);
        return id;
    }

    /** Yêu cầu trả hàng ở trạng thái {@code status} (thay C8). */
    protected long refundRequest(long orderId, long buyer, String status) {
        return jdbc.queryForObject("""
                INSERT INTO refund_requests (order_id, requested_by_user_id, refund_amount, reason, request_type, status,
                                             requested_at, shop_response_due_at, updated_at)
                VALUES (?, ?, 1000, 'DAMAGED_IN_TRANSIT', 'REFUND_ONLY', ?, now(), now() + interval '48 hours', now())
                RETURNING id""", Long.class, orderId, buyer, status);
    }

    protected String orderStatus(long orderId) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }

    protected String escrowStatus(long orderId) {
        return jdbc.queryForObject("SELECT status FROM escrow_ledgers WHERE order_id = ?", String.class, orderId);
    }

    protected java.math.BigDecimal wallet(long vendor) {
        var b = jdbc.queryForList("SELECT balance FROM vendor_wallets WHERE vendor_id = ?", java.math.BigDecimal.class,
                vendor);
        return b.isEmpty() ? java.math.BigDecimal.ZERO : b.get(0);
    }

    protected long staffUser() {
        long id = customer();
        jdbc.update("UPDATE users SET role = 'STAFF' WHERE id = ?", id);
        jdbc.update("INSERT INTO admin_profiles (user_id, full_name, is_active_moderator, staff_title, created_at, updated_at) "
                + "VALUES (?, 'Nhân viên test', FALSE, NULL, now(), now())", id);
        return id;
    }

    protected String staffAuth(long userId) {
        return "Bearer " + jwtService.issue(userId, UserRole.STAFF, 1L).token();
    }

    // ===== gọi API =====

    protected ResultActions listOrders(long user, String query) throws Exception {
        return mvc.perform(get("/api/v1/me/orders" + (query == null ? "" : "?" + query))
                .header(HttpHeaders.AUTHORIZATION, auth(user)));
    }

    protected ResultActions orderDetail(long user, long orderId) throws Exception {
        return mvc.perform(get("/api/v1/me/orders/" + orderId).header(HttpHeaders.AUTHORIZATION, auth(user)));
    }

    protected ResultActions cancel(long user, long orderId, String reason, String note) throws Exception {
        return mvc.perform(post("/api/v1/me/orders/" + orderId + "/cancel").header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON).content(cancelBody(reason, note)));
    }

    protected ResultActions cancelSession(long user, long sessionId, String reason) throws Exception {
        return mvc.perform(post("/api/v1/me/checkout-sessions/" + sessionId + "/cancel")
                .header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON).content(cancelBody(reason, null)));
    }

    protected ResultActions confirmReceipt(long user, long orderId) throws Exception {
        return mvc.perform(post("/api/v1/me/orders/" + orderId + "/confirm-receipt")
                .header(HttpHeaders.AUTHORIZATION, auth(user)));
    }

    private static String cancelBody(String reason, String note) {
        return "{\"reason_code\":" + (reason == null ? "null" : "\"" + reason + "\"") + ",\"note\":"
                + (note == null ? "null" : "\"" + note + "\"") + "}";
    }
}
