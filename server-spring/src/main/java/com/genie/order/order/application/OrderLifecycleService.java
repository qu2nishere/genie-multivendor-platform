// Vòng đời đơn phía shop / hãng (UC-LOG-16, 01, 02, 03; plan C4 N1, D1–D4, D10, D12, D18; plan sửa C4 S01.04, S02)
package com.genie.order.order.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.domain.PaymentMethod;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.ClientInfo;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.order.checkout.application.CheckoutCompensation;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.order.order.event.OrderStatusChangedEvent;
import com.genie.order.reservation.application.ReservationService;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mọi chuyển trạng thái đơn của C4 (C5 / C8 thêm phương thức ở đây) đi qua lớp này: gọi phương thức của {@link Order}, ghi
 * {@code ORDER_STATUS_CHANGED} và phát {@link OrderStatusChangedEvent} đồng bộ. Không {@code UPDATE orders SET status} tay.
 * Thông báo khách / shop ghi sau commit ({@link NotificationFacade#send}).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OrderLifecycleService {

    /** Lý do shop từ chối (D2). {@code OTHER} bắt buộc ghi chú. */
    public enum Reason { OUT_OF_STOCK, WRONG_PRICE, CANNOT_DELIVER_AREA, OTHER }

    private final CancellationRefunds refunds;
    private final CheckoutCompensation compensation;
    private final ReservationService reservations;
    private final NotificationFacade notifications;
    private final AdminInboxFacade staffInbox;
    private final OrderRepository orders;
    private final AuditLogger audit;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    // ===== Shop xử lý đơn (UC-LOG-16, UC-LOG-01) =====

    /** Shop xác nhận (D1): online {@code PAID} / COD {@code PENDING_PAYMENT} → {@code CONFIRMED}; gọi lại → 200. */
    public void confirm(long vendorId, long id, ClientInfo client) {
        confirm(owned(vendorId, id), false, client);
    }

    /**
     * Sàn tự xác nhận đơn quá 24 giờ (D3) — {@code AutoConfirmOrdersJob} gọi mỗi đơn một transaction. Đơn đã đổi trạng thái
     * (shop vừa xác nhận / hủy) hoặc chưa đủ hạn → bỏ qua.
     */
    public void autoConfirm(long id, OffsetDateTime cutoff) {
        Order order = orders.lockById(id).orElse(null);
        if (order == null || order.getStatus() != awaitingStatus(order)) {
            return;
        }
        OffsetDateTime since = isCod(order) ? order.getCreatedAt() : order.getPaymentConfirmedAt();
        if (since != null && since.isAfter(cutoff)) {
            return;
        }
        confirm(order, true, ClientInfo.system());
    }

    private void confirm(Order order, boolean automatic, ClientInfo client) {
        OrderStatus previous = order.getStatus();
        if (previous == OrderStatus.CONFIRMED) {
            return;
        }
        if (previous != awaitingStatus(order)) {
            throw invalidStep();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.confirmByVendor();
        order.setConfirmedAt(now);
        order.setAutoConfirmed(automatic);
        changed(order, previous, now, automatic ? AuditActor.SYSTEM : audit.resolve(order.getVendorId()), client);
        notify(order.getCustomerId(), order, "Shop đã xác nhận đơn hàng", "Shop đang chuẩn bị hàng cho bạn");
        if (automatic) {
            notify(order.getVendorId(), order, "Sàn đã tự xác nhận đơn", "Đơn chờ xác nhận quá 24 giờ");
        }
    }

    /**
     * Shop từ chối (D2): từ {@code PAID} / COD {@code PENDING_PAYMENT} / {@code CONFIRMED} / {@code PREPARING} chưa có vận
     * đơn → {@code CANCELLED_BY_VENDOR}; hoàn tồn; voucher / Điểm qua {@link CheckoutCompensation#onOrderCancelled}; online đã
     * trả → {@link CancellationRefunds}. Ký quỹ COD chưa thu do payment đóng khi nghe sự kiện (plan sửa C4 F1).
     */
    public void reject(long vendorId, long id, Reason reason, String note, ClientInfo client) {
        Order order = owned(vendorId, id);
        if (reason == Reason.OTHER && (note == null || note.isBlank())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Cần ghi chú cho lý do khác.");
        }
        OrderStatus previous = order.getStatus();
        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean handingOver = order.getShipmentClaimUntil() != null && order.getShipmentClaimUntil().isAfter(now);
        boolean allowed = previous == awaitingStatus(order) || previous == OrderStatus.CONFIRMED
                || previous == OrderStatus.PREPARING;
        if (!allowed || handingOver) {
            throw invalidStep();
        }
        order.cancel(OrderStatus.CANCELLED_BY_VENDOR);
        order.setCancelledAt(now);
        order.setCancelledBy("VENDOR");
        order.setCancelReason(note == null || note.isBlank() ? reason.name() : reason.name() + " — " + note.strip());
        reservations.restoreOrder(id, now);
        compensation.onOrderCancelled(id);
        if (!isCod(order)) {
            refunds.refund(id, order.getCancelReason());
        }
        changed(order, previous, now, audit.resolve(vendorId), client);
        notify(order.getCustomerId(), order, "Shop đã từ chối đơn hàng", order.getCancelReason());
    }

    /** Bắt đầu chuẩn bị (D4): {@code CONFIRMED} → {@code PREPARING}, hạn bàn giao {@code now + 24h}. */
    public void prepare(long vendorId, long id, ClientInfo client) {
        Order order = owned(vendorId, id);
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw invalidStep();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.startPreparing();
        order.setShippingExpectedAt(now.plusHours(24));
        changed(order, OrderStatus.CONFIRMED, now, audit.resolve(vendorId), client);
    }

    /** Đã có vận đơn (D8): {@code PREPARING} → {@code READY_FOR_PICKUP}. Người gọi đã khóa đơn và kiểm trạng thái. */
    public void handedOver(Order order, String trackingCode, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.readyForPickup();
        order.setReadyForPickupAt(now);
        order.setShipmentClaimUntil(null);
        order.setGhnOrderCode(trackingCode);   // cột lịch sử tên GHN — chứa mã vận đơn của mọi hãng (ENTITY 5.2)
        changed(order, OrderStatus.PREPARING, now, audit.resolve(order.getVendorId()), client);
        notify(order.getCustomerId(), order, "Đơn hàng đã giao cho đơn vị vận chuyển", "Mã vận đơn " + trackingCode);
    }

    // ===== Hãng vận chuyển (UC-LOG-03) =====

    /**
     * Đổi đơn theo trạng thái vận đơn chiều đi (D10) — {@code OrderShipmentListener} gọi đồng bộ trong transaction webhook.
     * Sự kiện có thể nhảy cóc (lỡ webhook lấy hàng) nên đi qua các bước trung gian hợp lệ.
     */
    public void applyShipmentStatus(ShipmentStatusChangedEvent event) {
        Order order = orders.lockById(event.orderId()).orElseThrow();
        OffsetDateTime at = event.occurredAt();
        String next = event.status();
        if (next.equals("AWAITING_PICKUP")) {
            return;
        }
        if (next.equals("LOST")) {
            staffInbox.raise(StaffAlertKind.SYSTEM_ALERT, "Vận đơn thất lạc",
                    "Đơn " + order.getOrderCode() + " — vận đơn " + event.trackingCode() + " bị hãng báo thất lạc / hư hỏng."
                            + " Liên hệ hãng và shop để xử lý.", null);
            return;
        }
        if (order.getStatus() == OrderStatus.READY_FOR_PICKUP) {
            systemStep(order, at, order::startDelivering);
            notify(order.getCustomerId(), order, "Đơn hàng đang được giao", "Hãng vận chuyển đã lấy hàng");
        }
        boolean retry = next.equals("OUT_FOR_DELIVERY") || next.equals("DELIVERED");
        if (retry && order.getStatus() == OrderStatus.DELIVERY_FAILED) {
            systemStep(order, at, order::retryDelivery);
        }
        boolean returning = next.equals("RETURNING") || next.equals("RETURNED");
        if ((next.equals("FAILED") || returning) && order.getStatus() == OrderStatus.DELIVERING) {
            systemStep(order, at, order::markDeliveryFailed);
            notify(order.getCustomerId(), order, "Giao hàng chưa thành công", "Vui lòng giữ liên lạc với bưu tá");
        }
        if (returning && order.getStatus() == OrderStatus.DELIVERY_FAILED) {
            systemStep(order, at, order::startReturning);
        }
        if (next.equals("RETURNED") && order.getStatus() == OrderStatus.RETURNING) {
            // D12: hoàn tồn; online → hoàn tiền; COD → payment đóng ký quỹ chưa thu (EscrowOrderStatusListener)
            systemStep(order, at, order::markReturnedToVendor);
            reservations.restoreOrder(order.getId(), at);
            if (!isCod(order)) {
                refunds.refund(order.getId(), "DELIVERY_FAILED_RETURNED");
            }
        }
        if (next.equals("DELIVERED") && order.getStatus() == OrderStatus.DELIVERING) {
            systemStep(order, at, () -> order.markDelivered(at));
            notify(order.getCustomerId(), order, "Giao hàng thành công", "Vui lòng xác nhận đã nhận hàng");
        }
    }

    // ===== Đối soát COD (UC-LOG-03 luồng phụ) =====

    /**
     * Tiền COD đã về sàn (D16): {@code DELIVERED} → {@code PAID}. {@code OrderPaymentFacade.markCodRemitted} gọi rồi phát
     * {@code OrderPaidEvent} (C5 D7 nghe để hoàn tất).
     *
     * @throws BusinessException {@code 409 GNE-ORD-4092} khi không phải đơn COD đã giao
     */
    public Order codRemitted(long id, OffsetDateTime at) {
        Order order = orders.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
        if (!isCod(order) || order.getStatus() != OrderStatus.DELIVERED) {
            throw invalidStep();
        }
        order.markPaid(at);
        changed(order, OrderStatus.DELIVERED, at, AuditActor.SYSTEM, ClientInfo.system());
        return order;
    }

    // ===== Nội bộ =====

    private void systemStep(Order order, OffsetDateTime at, Runnable transition) {
        OrderStatus previous = order.getStatus();
        transition.run();
        changed(order, previous, at, AuditActor.SYSTEM, ClientInfo.system());
    }

    private Order owned(long vendorId, long id) {
        return orders.lockForVendor(id, vendorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    /** Trạng thái "đơn mới chờ shop" (D1). */
    private static OrderStatus awaitingStatus(Order order) {
        return isCod(order) ? OrderStatus.PENDING_PAYMENT : OrderStatus.PAID;
    }

    private static boolean isCod(Order order) {
        return order.getPaymentMethod() == PaymentMethod.COD;
    }

    static BusinessException invalidStep() {
        return new BusinessException(ErrorCode.ORDER_CANNOT_CANCEL, "Trạng thái đơn hàng không phù hợp với thao tác này.");
    }

    private void notify(long userId, Order order, String title, String detail) {
        notifications.send(NotificationCommand.of(userId, NotificationKind.ORDER_STATUS_CHANGED, title,
                order.getOrderCode() + " — " + detail, NotificationLink.of("ORDER", order.getId())));
    }

    private void changed(Order order, OrderStatus previous, OffsetDateTime at, AuditActor actor, ClientInfo client) {
        audit.record(AuditAction.ORDER_STATUS_CHANGED, actor, order.getId().toString(),
                Map.of("from", previous.name(), "to", order.getStatus().name(), "order_code", order.getOrderCode()),
                client, true);
        events.publishEvent(new OrderStatusChangedEvent(order.getId(), order.getOrderCode(), order.getCustomerId(),
                order.getVendorId(), previous.name(), order.getStatus().name(),
                order.getPaymentMethod() == null ? null : order.getPaymentMethod().name(), at));
    }
}
