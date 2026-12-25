package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.order.order.BuyerOrderTestSupport;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import com.genie.support.FakeVnpayRefundGateway;
import com.genie.support.OrderTestData;
import com.genie.support.refund.application.RefundDeadlineJob;
import io.minio.PutObjectArgs;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Dữ liệu + lời gọi API dùng chung cho IT chuỗi C8 (plan C8 U03.04, U04.05, U05.05, U06.03). */
public abstract class RefundTestSupport extends BuyerOrderTestSupport {

    private static final AtomicLong SEPAY_ID = new AtomicLong(System.nanoTime() % 1_000_000_000L + 7_000_000_000L);

    @Autowired
    protected FakeVnpayRefundGateway vnpayRefunds;

    @Autowired
    protected RefundDeadlineJob deadlines;

    @Autowired
    protected ApplicationEventPublisher publisher;

    @Autowired
    protected PlatformTransactionManager txManager;

    @BeforeEach
    void resetRefundGateway() {
        vnpayRefunds.reset();
    }

    /** Đơn một shop đã giao lúc {@code deliveredAt}: {@code qty} món, VNPay / VietQR đã trả, COD chưa đối soát. */
    protected One deliveredOrder(String method, long price, int qty, OffsetDateTime deliveredAt) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        OrderTestData.Sku sku = data.sku(shop, price, 50);
        long line = addLine(u, sku.variantId(), qty);
        var r = place(u, addr, method, line).andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        long total = Long.parseLong(json(r, "$.data.summary.grand_total"));
        if ("VNPAY".equals(method)) {
            ipn(vnpayCallback(latestCode(session), total, true));
        } else if ("VIETQR".equals(method)) {
            sepay("in", total, latestCode(session)).andExpect(status().isOk());
        }
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        shipment(orderId, deliveredAt.minusDays(1));
        delivered(orderId, deliveredAt);
        return new One(orderId, u, shop, sku.variantId(), session);
    }

    protected One deliveredOrder(String method, long price, int qty) throws Exception {
        return deliveredOrder(method, price, qty, now().minusDays(3));
    }

    protected ResultActions sepay(String type, long amount, String content) throws Exception {
        long id = SEPAY_ID.incrementAndGet();
        String body = """
                {"id":%d,"gateway":"MBBank","transactionDate":"2026-06-08 14:25:00","accountNumber":"0001234567890",
                 "code":null,"content":"%s","transferType":"%s","transferAmount":%d,"accumulated":0,"subAccount":null,
                 "referenceCode":"FT%d","description":"BankAPINotify"}""".formatted(id, content, type, amount, id);
        return mvc.perform(post("/api/v1/payments/sepay/webhook").contentType(MediaType.APPLICATION_JSON).content(body)
                .header(HttpHeaders.AUTHORIZATION, "Apikey test-sepay-key"));
    }

    protected long itemId(long orderId) {
        return jdbc.queryForObject("SELECT min(id) FROM order_items WHERE order_id = ?", Long.class, orderId);
    }

    protected long grandTotal(long orderId) {
        return jdbc.queryForObject("SELECT grand_total FROM orders WHERE id = ?", BigDecimal.class, orderId).longValue();
    }

    /** Tệp tạm của {@code user} đã "tải lên" bucket {@code refund-evidence} (thay link PUT). */
    protected String upload(long user, String ext) throws Exception {
        String key = "tmp/user/" + user + "/" + UUID.randomUUID() + "." + ext;
        byte[] bytes = new byte[2048];
        siloClient().putObject(PutObjectArgs.builder().bucket("refund-evidence").object(key)
                .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                .contentType("mp4".equals(ext) ? "video/mp4" : "image/jpeg").build());
        return key;
    }

    protected List<String> imageAndVideo(long user) throws Exception {
        return List.of(upload(user, "jpg"), upload(user, "mp4"));
    }

    protected ResultActions createRefund(long user, long orderId, String type, String reason, List<long[]> items,
                                         List<String> keys, String bankJson, String key) throws Exception {
        String itemsJson = items.stream().map(i -> "{\"order_item_id\":" + i[0] + ",\"quantity\":" + i[1] + "}")
                .collect(Collectors.joining(","));
        String evidence = keys.stream().map(k -> "{\"object_key\":\"" + k + "\",\"media_type\":\"IMAGE\"}")
                .collect(Collectors.joining(","));
        String body = "{\"order_id\":" + orderId + ",\"request_type\":\"" + type + "\",\"reason_code\":\"" + reason
                + "\",\"items\":[" + itemsJson + "],\"evidence\":[" + evidence + "]"
                + (bankJson == null ? "" : ",\"refund_bank\":" + bankJson) + "}";
        var req = post("/api/v1/me/refund-requests").header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON).content(body);
        if (key != null) {
            req.header("Idempotency-Key", key);
        }
        return mvc.perform(req);
    }

    static final String BANK = "{\"bank_code\":\"VCB\",\"account_number\":\"0071000006712\",\"account_holder\":\"tran thi mai\"}";

    /** Yêu cầu chuẩn (hàng lỗi — shop có lỗi): {@code qty} món của dòng đầu, có ảnh + video. Trả id yêu cầu. */
    protected long openRefund(One o, String type, int qty) throws Exception {
        return openRefund(o, type, qty, "DEFECTIVE");
    }

    protected long openRefund(One o, String type, int qty, String reason) throws Exception {
        String bank = "VNPAY".equals(paymentMethod(o.orderId())) ? null : BANK;
        var r = createRefund(o.buyer(), o.orderId(), type, reason,
                List.<long[]>of(new long[] {itemId(o.orderId()), qty}), imageAndVideo(o.buyer()), bank,
                OrderTestData.key()).andExpect(status().isCreated()).andReturn();
        return Long.parseLong(json(r, "$.data.id"));
    }

    protected String paymentMethod(long orderId) {
        return jdbc.queryForObject("SELECT payment_method FROM orders WHERE id = ?", String.class, orderId);
    }

    protected String vendorAuth(long vendor) {
        return "Bearer " + jwtService.issue(vendor, UserRole.VENDOR, 1L).token();
    }

    protected ResultActions seller(long vendor, long id, String action, String body) throws Exception {
        var req = post("/api/v1/seller/refund-requests/" + id + "/" + action)
                .header(HttpHeaders.AUTHORIZATION, vendorAuth(vendor)).contentType(MediaType.APPLICATION_JSON);
        return mvc.perform(body == null ? req : req.content(body));
    }

    protected ResultActions me(long user, long id, String action, String body) throws Exception {
        var req = post("/api/v1/me/refund-requests/" + id + "/" + action).header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON);
        return mvc.perform(body == null ? req : req.content(body));
    }

    /** Khối {@code refund_request} khách thấy: trang đơn (order) và danh sách trả hàng (support) phải nói giống nhau. */
    protected void assertClosure(One o, long id, String closeReason, String messageFrom, String message) throws Exception {
        for (String[] at : new String[][] {{"/api/v1/me/orders/" + o.orderId(), "$.data.refund_request"},
                {"/api/v1/me/refund-requests/" + id, "$.data"}}) {
            mvc.perform(get(at[0]).header(HttpHeaders.AUTHORIZATION, auth(o.buyer()))).andExpect(status().isOk())
                    .andExpect(jsonPath(at[1] + ".close_reason").value(closeReason))
                    .andExpect(jsonPath(at[1] + ".message_from").value(messageFrom))
                    .andExpect(jsonPath(at[1] + ".shop_message").value(message));
        }
    }

    /** Nhân viên chỉ có các quyền cho trước. */
    protected String staffToken(String... permissions) {
        long id = staffUser();
        Long admin = jdbc.queryForObject("SELECT id FROM users WHERE email = 'yen.dh@genie.example'", Long.class);
        for (String p : permissions) {
            jdbc.update("INSERT INTO staff_permissions (staff_user_id, permission, granted_by_admin_id, granted_at) "
                    + "VALUES (?, ?, ?, now())", id, p, admin);
        }
        return staffAuth(id);
    }

    protected ResultActions admin(String token, String path, String body) throws Exception {
        var req = post("/api/v1/admin" + path).header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON);
        return mvc.perform(body == null ? req : req.content(body));
    }

    protected ResultActions adminGet(String token, String path) throws Exception {
        return mvc.perform(get("/api/v1/admin" + path).header(HttpHeaders.AUTHORIZATION, token));
    }

    protected Map<String, Object> rr(long id) {
        return jdbc.queryForMap("SELECT * FROM refund_requests WHERE id = ?", id);
    }

    protected String rrStatus(long id) {
        return jdbc.queryForObject("SELECT status FROM refund_requests WHERE id = ?", String.class, id);
    }

    protected Map<String, Object> paymentRefund(long rrId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM payment_refunds WHERE refund_request_id = ?",
                rrId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    protected long refunded(long orderId) {
        return jdbc.queryForObject("SELECT refunded_amount FROM orders WHERE id = ?", BigDecimal.class, orderId)
                .longValue();
    }

    protected Map<String, Object> escrow(long orderId) {
        return jdbc.queryForMap("SELECT * FROM escrow_ledgers WHERE order_id = ?", orderId);
    }

    /** Bút toán của một tham chiếu cân Nợ / Có; trả tổng phát sinh của tài khoản (Có − Nợ). */
    protected void assertLedgerBalanced(String reference) {
        Map<String, Object> sums = jdbc.queryForMap("SELECT coalesce(sum(debit), 0) AS d, coalesce(sum(credit), 0) AS c "
                + "FROM financial_ledger WHERE reference_id = ?", reference);
        assertThat((BigDecimal) sums.get("d")).isPositive().isEqualByComparingTo((BigDecimal) sums.get("c"));
    }

    protected long ledger(String reference, String account, boolean credit) {
        return jdbc.queryForObject("SELECT coalesce(sum(" + (credit ? "credit" : "debit") + "), 0) FROM financial_ledger "
                + "WHERE reference_id = ? AND account = ?", BigDecimal.class, reference, account).longValue();
    }

    protected int stockOf(long variantId) {
        return data.stock(variantId);
    }

    /** Hãng báo trạng thái vận đơn chiều về (thay webhook — phát đồng bộ trong transaction như CarrierWebhookService). */
    protected void returnShipmentEvent(long orderId, long rrId, String status) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> publisher.publishEvent(
                new ShipmentStatusChangedEvent(0, orderId, "RETURN", rrId, "RET-" + rrId, status, now())));
    }

    /** Phiên đối soát chỉ có một đơn (thay webhook SePay của hãng) rồi Staff xác nhận bảng kê qua API C4. */
    protected void remit(long orderId) throws Exception {
        long total = grandTotal(orderId);
        String code = "COD-" + orderId + "-" + System.nanoTime();
        Long id = jdbc.queryForObject("""
                INSERT INTO cod_remittances (remittance_code, carrier_type, received_amount, bank_reference, received_at,
                                             status, created_at)
                VALUES (?, 'GHN', ?, ?, now(), 'WAITING', now()) RETURNING id""", Long.class, code, total, code);
        String body = "{\"statement_file_name\":\"bang-ke.csv\",\"lines\":[{\"tracking_code\":\"GHN" + orderId
                + "\",\"amount\":" + total + ",\"fee\":0}]}";
        mvc.perform(post("/api/v1/admin/cod-remittances/" + id + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, staffToken("PROCESS_PAYOUT"))
                        .header("Idempotency-Key", OrderTestData.key()).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }
}
