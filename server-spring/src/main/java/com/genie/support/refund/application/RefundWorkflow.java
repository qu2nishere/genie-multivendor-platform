// Ba máy trạng thái đi cùng nhau + thực hiện hoàn tiền (UC-SUP-02, 03, 04; plan C8 N1, N4, D7, D8, D10–D12, D14, D23)
package com.genie.support.refund.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.application.CancellationRefunds;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.order.order.application.OrderReturnService;
import com.genie.order.order.event.OrderPaidEvent;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.event.PaymentRefundSucceededEvent;
import com.genie.payment.refund.application.RefundPaymentFacade;
import com.genie.promotion.coin.application.CoinFacade;
import com.genie.support.refund.domain.DisputeOutcome;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestItem;
import com.genie.support.refund.domain.RefundRequestItemRepository;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Service của từng màn đã đổi {@link RefundRequest} bằng phương thức entity; lớp này đổi đơn ({@link OrderReturnService}) và
 * ký quỹ ({@link EscrowFacade}) cùng transaction theo bảng 3.1 của plan (= ENTITY 8.1). Gọi cổng / hãng vận chuyển luôn
 * <b>sau commit</b> ({@link GatewayDue}, {@link ReturnWaybillDue}).
 */
@Component
public class RefundWorkflow {

    private static final Logger log = LoggerFactory.getLogger(RefundWorkflow.class);

    /** Lệnh hoàn VNPay cần gọi cổng sau commit. */
    record GatewayDue(long paymentRefundId) {
    }

    /** Yêu cầu vừa được duyệt có trả hàng — tạo vận đơn chiều về sau commit (D7). */
    record ReturnWaybillDue(long refundRequestId) {
    }

    private final RefundRequestRepository requests;
    private final RefundRequestItemRepository items;
    private final OrderRefundFacade orders;
    private final OrderReturnService orderReturns;
    private final EscrowFacade escrow;
    private final RefundPaymentFacade payments;
    private final CoinFacade coins;
    private final RefundNotifier notifier;
    private final AuditLogger audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public RefundWorkflow(RefundRequestRepository requests, RefundRequestItemRepository items, OrderRefundFacade orders,
                          OrderReturnService orderReturns, EscrowFacade escrow, RefundPaymentFacade payments,
                          CoinFacade coins, RefundNotifier notifier, AuditLogger audit, ApplicationEventPublisher events,
                          Clock clock) {
        this.requests = requests;
        this.items = items;
        this.orders = orders;
        this.orderReturns = orderReturns;
        this.escrow = escrow;
        this.payments = payments;
        this.coins = coins;
        this.notifier = notifier;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Sau khi yêu cầu đã sang {@code APPROVED} / {@code AWAITING_RETURN_SHIPMENT} (shop, cron, sàn): đơn → {@code RETURN_APPROVED},
     * ký quỹ giữ {@code DISPUTED}; hoàn ngay hoặc hẹn tạo vận đơn chiều về.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void afterApproval(RefundRequest r, OrderReturnService.Actor actor, Long actorUserId, ClientInfo client) {
        orderReturns.approveReturn(r.getOrderId(), actor, actorUserId, client);
        requests.save(r);
        if (r.getStatus() == RefundStatus.APPROVED) {
            startRefund(r);
        } else if (r.getStatus() == RefundStatus.AWAITING_RETURN_SHIPMENT) {
            events.publishEvent(new ReturnWaybillDue(r.getId()));
        }
    }

    /** Yêu cầu đóng không hoàn tiền ({@code REJECTED} / {@code RETURN_FAILED}): đơn → {@code COMPLETED}, ký quỹ → {@code HELD}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeWithoutRefund(RefundRequest r, OrderReturnService.Actor actor, Long actorUserId, String reason,
                                   ClientInfo client) {
        requests.save(r);
        orderReturns.closeReturnWithoutRefund(r.getOrderId(), actor, actorUserId, reason, client);
        escrow.releaseDisputeHold(r.getOrderId());
    }

    /**
     * Mở lệnh hoàn cho yêu cầu {@code APPROVED} (D10, D11): ký quỹ đang phong tỏa → chờ gỡ; đơn COD chưa đối soát → chờ tiền
     * về (D23 — {@link #onOrderPaid}); VNPay → gọi cổng sau commit; VietQR / COD → Staff chuyển khoản {@code TRRF{id}}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void startRefund(RefundRequest r) {
        if (r.getStatus() != RefundStatus.APPROVED) {
            return;
        }
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        EscrowFacade.EscrowSnapshot e = escrow.snapshot(o.id()).orElse(null);
        if (e != null && "FROZEN".equals(e.status())) {
            notifier.staffAlert("Hoàn tiền " + r.getRefundCode() + " chờ gỡ phong tỏa",
                    "Ký quỹ đơn " + o.code() + " đang phong tỏa — gỡ phong tỏa để hoàn tiền cho khách.");
            return;
        }
        if (o.cod() && (e == null || !e.funded())) {
            notifier.staffAlert("Hoàn tiền " + r.getRefundCode() + " chờ đối soát COD",
                    "Đơn " + o.code() + " (COD) chưa đối soát tiền thu hộ — lệnh chuyển khoản hoàn mở khi tiền về.");
            return;
        }
        RefundPaymentFacade.RefundView v = payments.open(new RefundPaymentFacade.OpenCommand(r.getId(), o.id(), o.code(),
                o.checkoutSessionId(), o.paymentMethod(), r.getRefundAmount().longValueExact()));
        if (!v.manual() && "PENDING".equals(v.status())) {
            events.publishEvent(new GatewayDue(v.id()));
        } else if (v.manual() && "PENDING".equals(v.status())) {
            notifier.staffAlert("Chờ chuyển khoản hoàn tiền " + r.getRefundCode(),
                    "Chuyển " + r.getRefundAmount().toPlainString() + "đ cho khách đơn " + o.code() + ", nội dung "
                            + r.getRefundCode() + ". SePay sẽ tự xác nhận khi tiền ra.");
        }
    }

    /**
     * Hoàn xong (D12) — phát đồng bộ trong transaction của payment: yêu cầu {@code REFUNDED}; đơn {@code REFUNDED} /
     * {@code PARTIALLY_REFUNDED}; ký quỹ rút phần tiền hàng (hết → {@code REFUNDED}, một phần → {@code HELD} với
     * {@code netAmount} mới); trả kho món đã nhận; hoàn Điểm phân bổ; sổ cái {@code REFUND}; nhật ký; báo khách.
     */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onRefundSucceeded(PaymentRefundSucceededEvent event) {
        RefundRequest r = requests.lockById(event.refundRequestId()).orElse(null);
        if (r == null || r.getStatus() != RefundStatus.APPROVED) {
            log.warn("Lệnh hoàn {} thành công nhưng yêu cầu {} không còn APPROVED ({}) — bỏ qua",
                    event.paymentRefundId(), event.refundRequestId(), r == null ? "không có" : r.getStatus());
            return;
        }
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        orderReturns.lockOrder(o.id());
        OffsetDateTime now = OffsetDateTime.now(clock);
        EscrowFacade.OnlineChannel channel = "VNPAY".equals(o.paymentMethod()) ? EscrowFacade.OnlineChannel.VNPAY
                : EscrowFacade.OnlineChannel.VIETQR;   // VIETQR = tài khoản ngân hàng của sàn (cả COD)
        String reference = r.getRefundCode();
        java.math.BigDecimal amount = r.getRefundAmount();
        int coinsBack = 0;
        r.markRefunded();
        requests.save(r);
        String orderStatus;
        if (r.isSystemGenerated()) {
            escrow.refund(posting(r, o.id(), reference, channel));
            orderStatus = orderReturns.recordCancellationRefund(o.id(), amount, ClientInfo.system());
        } else if (r.getDisputeOutcome() == DisputeOutcome.CARRIER_FAULT) {
            escrow.advanceCarrierClaim(o.id(), reference, amount.longValueExact(), channel);
            escrow.releaseDisputeHold(o.id());
            orderStatus = orderReturns.recordReturnRefund(o.id(), amount, List.of(), ClientInfo.system());
            if ("REFUNDED".equals(orderStatus)) {
                escrow.releaseNow(o.id(), now, "CARRIER_FAULT");   // đơn REFUNDED không bao giờ COMPLETED → giải ngân ngay
            }
            coinsBack = refundCoins(r, o);
        } else {
            escrow.refund(posting(r, o.id(), reference, channel));
            List<OrderReturnService.Restock> restock = new ArrayList<>();
            if (r.getReturnReceivedAt() != null) {
                for (RefundRequestItem i : items.findByRefundRequestIdOrderByIdAsc(r.getId())) {
                    o.item(i.getOrderItemId()).ifPresent(it -> restock.add(
                            new OrderReturnService.Restock(it.variantId(), i.getQuantity())));
                }
            }
            orderStatus = orderReturns.recordReturnRefund(o.id(), amount, restock, ClientInfo.system());
            coinsBack = refundCoins(r, o);
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("refund_code", reference);
        details.put("order_code", o.code());
        details.put("amount", amount.longValueExact());
        details.put("coins", coinsBack);
        details.put("method", event.method());
        details.put("gateway_refund_id", event.gatewayRefundId());
        details.put("bank_reference", event.bankReference());
        details.put("order_status", orderStatus);
        details.put("outcome", r.getDisputeOutcome() == null ? null : r.getDisputeOutcome().name());
        audit.record(AuditAction.REFUND_PROCESSED, AuditActor.SYSTEM, String.valueOf(r.getId()), details,
                ClientInfo.system(), true);
        notifier.refunded(r, o, coinsBack, event.method(),
                event.gatewayRefundId() != null ? event.gatewayRefundId() : event.bankReference(), event.at());
    }

    /** Tiền COD vừa về (C4 đối soát — D23): yêu cầu đã duyệt đang chờ tiền → mở lệnh chuyển khoản hoàn (D11). */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onOrderPaid(OrderPaidEvent event) {
        if (!"COD".equals(event.paymentMethod())) {
            return;
        }
        requests.findFirstByOrderIdAndStatusOrderByIdDesc(event.orderId(), RefundStatus.APPROVED)
                .filter(r -> payments.ofRequest(r.getId()).isEmpty())
                .ifPresent(r -> startRefund(requests.lockById(r.getId()).orElseThrow()));
    }

    /** Gọi API hoàn VNPay sau khi transaction mở lệnh đã commit (N4) — lỗi không làm hỏng thao tác của người dùng. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void dispatchGateway(GatewayDue due) {
        try {
            payments.executeGateway(due.paymentRefundId());
        } catch (RuntimeException e) {
            log.error("Gọi VNPay hoàn lệnh {} lỗi — Staff đồng bộ / thử lại: {}", due.paymentRefundId(), e.toString());
        }
    }

    private int refundCoins(RefundRequest r, OrderRefundFacade.Snapshot o) {
        int amount = r.getCoinRefundAmount().intValue();
        if (amount <= 0 || o.checkoutSessionId() == null) {
            return 0;
        }
        boolean done = coins.refundForRefundRequest(o.customerId(), o.checkoutSessionId(), r.getId(), amount,
                "Hoàn Điểm yêu cầu trả hàng " + r.displayCode());
        if (!done) {
            notifier.staffAlert("Chưa hoàn được Điểm " + r.getRefundCode(),
                    "Không hoàn được " + amount + " Điểm cho khách đơn " + o.code() + " — kiểm ví Điểm và hoàn tay.");
            return 0;
        }
        return amount;
    }

    /** Yêu cầu hệ thống lưu {@link CancellationRefunds.Cause}; còn lại là khách trả hàng. */
    private static EscrowFacade.RefundKind kindOf(RefundRequest r) {
        if (!r.isSystemGenerated()) {
            return EscrowFacade.RefundKind.RETURN;
        }
        return switch (CancellationRefunds.Cause.valueOf(r.getReason())) {
            case ORDER_CANCELLED -> EscrowFacade.RefundKind.CANCELLED_BEFORE_SHIP;
            case DELIVERY_FAILED_RETURNED -> EscrowFacade.RefundKind.DELIVERY_FAILED;
        };
    }

    private static EscrowFacade.RefundPosting posting(RefundRequest r, long orderId, String reference,
                                                      EscrowFacade.OnlineChannel channel) {
        return new EscrowFacade.RefundPosting(orderId, reference, kindOf(r), r.getRefundGrossAmount().longValueExact(),
                r.getRefundCommissionAmount().longValueExact(), r.getPlatformDiscountRefund().longValueExact(),
                r.getCoinRefundAmount().longValueExact(), r.getShippingRefundAmount().longValueExact(),
                r.getRefundAmount().longValueExact(), channel);
    }
}
