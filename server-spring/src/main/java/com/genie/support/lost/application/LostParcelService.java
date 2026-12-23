// Hàng thất lạc: mở khoản đòi khi hãng báo mất, nhân viên xác nhận / bỏ qua (UC-LOG-03 luồng phụ; policy 10.6; plan sửa sổ cái L03)
package com.genie.support.lost.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.order.order.application.OrderLifecycleService;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.order.order.application.OrderReturnService;
import com.genie.payment.claim.application.CarrierClaimFacade;
import com.genie.payment.claim.application.CarrierClaimFacade.ClaimView;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.shipping.shipment.application.CarrierWebhookService;
import com.genie.shipping.shipment.event.LostShipmentUpdatedEvent;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Hãng có thể báo nhầm hoặc tìm lại được hàng nên <b>không tự hoàn</b> (S3): hãng báo {@code LOST} chỉ mở khoản
 * {@code PENDING_REVIEW}; nhân viên {@code HANDLE_DISPUTE} xác nhận mới đóng đơn và chi tiền. Mọi thao tác một transaction,
 * khóa theo thứ tự đơn → ký quỹ → lệnh hoàn → ví (plan mục 5).
 */
@Service
public class LostParcelService {

    private final CarrierClaimFacade claims;
    private final OrderLifecycleService orders;
    private final OrderReturnService orderLocks;
    private final OrderRefundFacade orderViews;
    private final OrderPaymentFacade orderMoney;
    private final EscrowFacade escrow;
    private final CarrierWebhookService shipments;
    private final NotificationFacade notifications;
    private final AdminInboxFacade staff;
    private final AuditLogger audit;
    private final Clock clock;

    public LostParcelService(CarrierClaimFacade claims, OrderLifecycleService orders, OrderReturnService orderLocks,
                             OrderRefundFacade orderViews, OrderPaymentFacade orderMoney, EscrowFacade escrow,
                             CarrierWebhookService shipments, NotificationFacade notifications, AdminInboxFacade staff,
                             AuditLogger audit, Clock clock) {
        this.claims = claims;
        this.orders = orders;
        this.orderLocks = orderLocks;
        this.orderViews = orderViews;
        this.orderMoney = orderMoney;
        this.escrow = escrow;
        this.shipments = shipments;
        this.notifications = notifications;
        this.staff = staff;
        this.audit = audit;
        this.clock = clock;
    }

    /** Hãng báo mất kiện chiều đi (L03.03) — đồng bộ trong transaction webhook; chiều về do L04 xử lý. */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onShipmentStatus(ShipmentStatusChangedEvent e) {
        if (!"LOST".equals(e.status()) || !e.outbound()) {
            return;
        }
        ClaimView c = claims.openLost(e.orderId(), e.shipmentId(), true, null, e.previousStatus());
        OrderRefundFacade.Snapshot o = orderViews.find(e.orderId()).orElseThrow();
        String title = "Đơn vị vận chuyển báo thất lạc";
        notify(o.customerId(), o, title, "Genie đang xác minh với đơn vị vận chuyển. Bạn sẽ được hoàn tiền nếu hàng thất lạc thật.");
        notify(o.vendorUserId(), o, title, "Genie đang xác minh. Nếu hàng thất lạc thật, shop vẫn nhận đủ tiền hàng.");
        staff.raise(StaffAlertKind.SYSTEM_ALERT, "Hàng thất lạc chờ xác minh — đơn " + o.code(),
                "Vận đơn " + e.trackingCode() + " bị hãng báo thất lạc. Xác minh với hãng rồi xác nhận hoặc bỏ qua ở màn "
                        + "Hàng thất lạc và đòi hãng (khoản #" + c.id() + ").", "/admin/carrier-claims");
    }

    /** Hãng báo tiếp khi vận đơn đang chờ xác minh thất lạc: không tự đóng khoản đòi, báo nhân viên (L03.10). */
    @EventListener
    public void onLostShipmentUpdated(LostShipmentUpdatedEvent e) {
        claims.lostOf(e.shipmentId()).filter(ClaimView::pendingReview).ifPresent(c -> staff.raise(
                StaffAlertKind.SYSTEM_ALERT, "Hãng báo " + e.status() + " cho vận đơn đang chờ xác minh thất lạc",
                "Vận đơn " + e.trackingCode() + " (khoản đòi #" + c.id() + ") vừa được hãng báo " + e.status()
                        + ". Kiểm tra với hãng: tìm thấy hàng thì bấm \"Hãng đã tìm thấy\" để đơn chạy tiếp.",
                "/admin/carrier-claims"));
    }

    /**
     * Nhân viên xác nhận hàng mất thật (L03.04–L03.09). Chiều đi: đơn → {@code CANCELLED} ({@code CARRIER_LOST}); đã trả
     * online → hoàn khách (sàn ứng, đòi hãng); COD → sàn nạp ký quỹ bằng khoản đòi; shop được giải ngân ngay (S4) — đang
     * phong tỏa thì chờ gỡ (V42). Khoản đòi → {@code OPEN}.
     */
    @Transactional
    public ClaimView confirm(long staffId, long claimId, ClientInfo client) {
        ClaimView peek = claims.find(claimId).orElseThrow(() -> new com.genie.common.error.BusinessException(
                com.genie.common.error.ErrorCode.NOT_FOUND));
        orderLocks.lockOrder(peek.orderId());          // đơn trước ký quỹ
        ClaimView c = claims.lockPendingReview(claimId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (!"LOST_OUTBOUND".equals(c.kind())) {
            throw new UnsupportedOperationException("Thất lạc chiều về chưa hỗ trợ ở bước này");
        }
        ClaimView confirmed = claims.confirm(claimId, staffId, now);   // OPEN trước: hoàn tiền / nạp ký quỹ cộng vào khoản này
        OrderLifecycleService.LostClosure closure = orders.closeLost(c.orderId(), now);
        if (closure.cod()) {
            escrow.fundByCarrierClaim(orderMoney.moneyOf(List.of(c.orderId())).getFirst(), now);
        }
        escrow.releaseNow(c.orderId(), now, "CARRIER_LOST");
        record(AuditAction.PARCEL_LOST_CONFIRMED, staffId, confirmed, null, client);
        OrderRefundFacade.Snapshot o = orderViews.find(c.orderId()).orElseThrow();
        notify(o.customerId(), o, "Đơn hàng đã hủy do thất lạc", closure.cod()
                ? "Đơn vị vận chuyển làm thất lạc hàng. Đơn đã hủy, bạn không bị thu tiền."
                : "Đơn vị vận chuyển làm thất lạc hàng. Genie đang hoàn tiền và Điểm cho bạn.");
        notify(o.vendorUserId(), o, "Đơn hàng thất lạc đã được xác nhận",
                "Đơn vị vận chuyển làm thất lạc hàng. Shop vẫn nhận đủ tiền hàng, Genie đòi hãng bồi thường.");
        return claims.find(claimId).orElseThrow();
    }

    /** Hãng tìm lại được hàng (L03.10): bỏ qua khoản đòi, vận đơn về trạng thái trước khi {@code LOST}, đơn chạy tiếp. */
    @Transactional
    public ClaimView dismiss(long staffId, long claimId, String note, ClientInfo client) {
        String why = note == null ? "" : note.strip();
        if (why.isEmpty() || why.length() > 500) {
            throw InvalidRequestException.of("note", "REQUIRED", null, "Nhập ghi chú (≤ 500 ký tự).");
        }
        ClaimView peek = claims.find(claimId).orElseThrow(() -> new com.genie.common.error.BusinessException(
                com.genie.common.error.ErrorCode.NOT_FOUND));
        orderLocks.lockOrder(peek.orderId());
        ClaimView c = claims.lockPendingReview(claimId);
        ClaimView dismissed = claims.dismiss(claimId, staffId, why, OffsetDateTime.now(clock));
        if (c.shipmentId() != null) {
            shipments.restoreFromLost(c.shipmentId(), c.shipmentStatusBefore());
        }
        record(AuditAction.PARCEL_LOST_DISMISSED, staffId, dismissed, why, client);
        OrderRefundFacade.Snapshot o = orderViews.find(c.orderId()).orElseThrow();
        notify(o.customerId(), o, "Đơn vị vận chuyển đã tìm thấy hàng", "Đơn hàng tiếp tục được giao tới bạn.");
        notify(o.vendorUserId(), o, "Đơn vị vận chuyển đã tìm thấy hàng", "Đơn hàng tiếp tục được giao.");
        return dismissed;
    }

    private void record(AuditAction action, long staffId, ClaimView c, String note, ClientInfo client) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("claim_id", c.id());
        details.put("order_id", c.orderId());
        details.put("shipment_id", c.shipmentId());
        details.put("kind", c.kind());
        details.put("carrier", c.carrierType());
        details.put("advanced_amount", c.advancedAmount());
        details.put("note", note);
        audit.record(action, staffId, String.valueOf(c.id()), details, client, true);
    }

    private void notify(long userId, OrderRefundFacade.Snapshot o, String title, String detail) {
        notifications.send(NotificationCommand.of(userId, NotificationKind.ORDER_STATUS_CHANGED, title,
                o.code() + " — " + detail, NotificationLink.of("ORDER", o.id())));
    }
}
