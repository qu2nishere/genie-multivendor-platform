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
import com.genie.payment.claim.application.CarrierClaimFacade;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.event.PaymentRefundSucceededEvent;
import com.genie.payment.refund.application.RefundPaymentFacade;
import com.genie.promotion.coin.application.CoinFacade;
import com.genie.support.refund.domain.AtFaultParty;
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

    /** Cách hoàn khi yêu cầu chỉ gồm Điểm, không có tiền mặt. */
    static final String COINS_ONLY = "COINS_ONLY";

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
    private final CarrierClaimFacade claims;
    private final RefundNotifier notifier;
    private final AuditLogger audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public RefundWorkflow(RefundRequestRepository requests, RefundRequestItemRepository items, OrderRefundFacade orders,
                          OrderReturnService orderReturns, EscrowFacade escrow, RefundPaymentFacade payments,
                          CoinFacade coins, RefundNotifier notifier, AuditLogger audit, ApplicationEventPublisher events,
                          Clock clock, CarrierClaimFacade claims) {
        this.claims = claims;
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
        r.setAtFaultParty(r.faultParty());
        orderReturns.approveReturn(r.getOrderId(), actor, actorUserId, client);
        requests.save(r);
        if (r.getStatus() == RefundStatus.APPROVED) {
            startRefund(r);
        } else if (r.getStatus() == RefundStatus.AWAITING_RETURN_SHIPMENT) {
            events.publishEvent(new ReturnWaybillDue(r.getId()));
        }
    }

    /**
     * Shop đồng ý (hoặc im lặng 48 giờ) với lý do thuộc lỗi hãng: chưa hoàn, chuyển sàn xác nhận (policy 11.4). Sàn chọn
     * {@code CARRIER_FAULT} thì sàn ứng tiền, chọn {@code REFUND_NOW / RETURN_THEN_REFUND} thì tính là lỗi shop.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void askPlatformToConfirm(RefundRequest r, String by) {
        r.escalateToDispute(by, OffsetDateTime.now(clock));
        requests.save(r);
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        String why = "VENDOR".equals(by) ? "Shop đã đồng ý" : "Shop không phản hồi trong 48 giờ";
        notifier.updated(r, o, "ESCALATED", "Genie đang xác nhận lỗi vận chuyển",
                why + ". Yêu cầu " + r.displayCode() + " thuộc lỗi vận chuyển nên Genie xác nhận trước khi hoàn tiền cho bạn.");
        notifier.toShop(r, o, "Yêu cầu trả hàng chờ Genie xác nhận", "Yêu cầu " + r.displayCode() + " (đơn " + o.code()
                + ") thuộc lỗi vận chuyển. Nếu đúng lỗi của đơn vị vận chuyển, shop vẫn nhận đủ tiền.");
        notifier.disputeOpened(r, o);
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
        orderReturns.lockOrder(r.getOrderId());   // thứ tự khóa đơn → ký quỹ (plan sửa sổ cái mục 5)
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        // khóa dòng ký quỹ tới hết transaction: Admin phong tỏa cùng lúc phải chờ rồi thấy lệnh hoàn → 409 (policy 9.3)
        EscrowFacade.EscrowSnapshot e = escrow.lockSnapshot(o.id()).orElse(null);
        if (e != null && "FROZEN".equals(e.status())) {
            notifier.staffAlert("Hoàn tiền " + r.getRefundCode() + " chờ gỡ phong tỏa",
                    "Tiền của đơn " + o.code() + " đang bị phong tỏa. Gỡ phong tỏa để hoàn tiền cho khách.");
            return;
        }
        if (o.cod() && (e == null || !e.funded())) {
            notifier.staffAlert("Hoàn tiền " + r.getRefundCode() + " chờ đối soát COD",
                    "Đơn " + o.code() + " (COD) chưa đối soát tiền thu hộ — lệnh chuyển khoản hoàn mở khi tiền về.");
            return;
        }
        if (r.getRefundAmount().signum() == 0) {   // chỉ còn Điểm: không có tiền để gọi cổng → hoàn Điểm rồi đóng luôn (policy 11.2)
            finish(r, COINS_ONLY, null, null, OffsetDateTime.now(clock));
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
        finish(r, event.method(), event.gatewayRefundId(), event.bankReference(), event.at());
    }

    /** {@code method} ∈ {@code VNPAY_API, MANUAL_TRANSFER}, {@link #COINS_ONLY}. */
    private void finish(RefundRequest r, String method, String gatewayRefundId, String bankReference, OffsetDateTime at) {
        orderReturns.lockOrder(r.getOrderId());
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        OffsetDateTime now = OffsetDateTime.now(clock);
        EscrowFacade.OnlineChannel channel = "VNPAY".equals(o.paymentMethod()) && !"MANUAL_TRANSFER".equals(method)
                ? EscrowFacade.OnlineChannel.VNPAY
                : EscrowFacade.OnlineChannel.VIETQR;   // VIETQR = tài khoản ngân hàng của sàn (cả COD, VNPay chuyển sang tay)
        String reference = r.getRefundCode();
        java.math.BigDecimal amount = r.getRefundAmount();
        int coinsBack = 0;
        r.markRefunded();
        requests.saveAndFlush(r);   // sổ phí ship đọc return_received_at bằng JDBC trong cùng transaction
        String orderStatus;
        if (carrierLost(r)) {
            // policy 10.6: sàn ứng tiền hoàn khách rồi đòi hãng, ký quỹ không bị rút (shop đã / sẽ được giải ngân); Điểm và
            // voucher đã trả lúc đóng đơn (OrderLifecycleService.closeLost) nên không trả ở đây
            escrow.advanceCarrierClaim(o.id(), reference, amount.longValueExact(), channel, EscrowFacade.ClaimKind.LOST_OUTBOUND,
                    r.getId());
            orderStatus = orderReturns.recordCancellationRefund(o.id(), amount, ClientInfo.system());
        } else if (r.isSystemGenerated()) {
            escrow.refund(posting(r, o.id(), reference, channel));
            orderStatus = orderReturns.recordCancellationRefund(o.id(), amount, ClientInfo.system());
        } else if (fault(r) == AtFaultParty.CARRIER) {
            // hàng trả bị mất trên đường về shop (policy 10.6) cộng vào khoản đòi đã xác nhận; còn lại là vỡ khi giao
            escrow.advanceCarrierClaim(o.id(), reference, amount.longValueExact(), channel, claims.hasLostReturn(r.getId())
                    ? EscrowFacade.ClaimKind.LOST_RETURN : EscrowFacade.ClaimKind.DELIVERED_DAMAGED, r.getId());
            escrow.releaseDisputeHold(o.id());
            orderStatus = orderReturns.recordReturnRefund(o.id(), amount, List.of(), ClientInfo.system());
            if ("REFUNDED".equals(orderStatus)) {
                escrow.releaseNow(o.id(), now, "CARRIER_FAULT");   // đơn REFUNDED không bao giờ COMPLETED → giải ngân ngay
            }
            coinsBack = refundCoins(r, o);
        } else {
            boolean wholeOrder = amount.longValueExact() == o.netPaid();
            EscrowFacade.ReturnCharge charge = escrow.returnCharge(o.id(), r.getId(), r.getReturnReceivedAt() != null,
                    wholeOrder, r.getRefundGrossAmount().longValueExact());
            r.setReturnShippingFee(java.math.BigDecimal.valueOf(charge.returnFee()));
            r.setOutboundShippingCharge(java.math.BigDecimal.valueOf(charge.outboundFee()));
            requests.save(r);
            String escrowStatus = escrow.refund(posting(r, o.id(), reference, channel));
            List<OrderReturnService.Restock> restock = new ArrayList<>();
            if (r.getReturnReceivedAt() != null) {
                for (RefundRequestItem i : items.findByRefundRequestIdOrderByIdAsc(r.getId())) {
                    o.item(i.getOrderItemId()).ifPresent(it -> restock.add(
                            new OrderReturnService.Restock(it.variantId(), i.getQuantity())));
                }
            }
            orderStatus = orderReturns.recordReturnRefund(o.id(), amount, restock, ClientInfo.system());
            if (wholeOrder && !"REFUNDED".equals(escrowStatus)) {
                // các món trả trước đó do lỗi hãng nên tiền của shop còn trong ký quỹ; đơn REFUNDED không bao giờ COMPLETED →
                // ghi quyền nhận tiền; ký quỹ đang phong tỏa thì job giải ngân sau khi gỡ (V42)
                escrow.releaseNow(o.id(), now, "RETURN_CLOSED");
            }
            coinsBack = refundCoins(r, o);
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("refund_code", reference);
        details.put("order_code", o.code());
        details.put("amount", amount.longValueExact());
        details.put("coins", coinsBack);
        details.put("method", method);
        details.put("gateway_refund_id", gatewayRefundId);
        details.put("bank_reference", bankReference);
        details.put("at_fault_party", r.getAtFaultParty() == null ? null : r.getAtFaultParty().name());
        details.put("vendor_shipping_charge", vendorCharge(r));
        details.put("order_status", orderStatus);
        details.put("outcome", r.getDisputeOutcome() == null ? null : r.getDisputeOutcome().name());
        audit.record(AuditAction.REFUND_PROCESSED, AuditActor.SYSTEM, String.valueOf(r.getId()), details,
                ClientInfo.system(), true);
        notifier.refunded(r, o, coinsBack, method, gatewayRefundId != null ? gatewayRefundId : bankReference, at,
                vendorCharge(r));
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

    /** Bên có lỗi đã chụp lúc duyệt; yêu cầu duyệt trước V40 chưa chụp → suy từ lý do / phán quyết. */
    private static AtFaultParty fault(RefundRequest r) {
        return r.getAtFaultParty() != null ? r.getAtFaultParty() : r.faultParty();
    }

    private static long vendorCharge(RefundRequest r) {
        return r.getReturnShippingFee().add(r.getOutboundShippingCharge()).longValueExact();
    }

    /** Yêu cầu hệ thống lưu {@link CancellationRefunds.Cause}; còn lại là khách trả hàng. */
    private static EscrowFacade.RefundKind kindOf(RefundRequest r) {
        if (!r.isSystemGenerated()) {
            return EscrowFacade.RefundKind.RETURN;
        }
        return switch (CancellationRefunds.Cause.valueOf(r.getReason())) {
            case ORDER_CANCELLED -> EscrowFacade.RefundKind.CANCELLED_BEFORE_SHIP;
            case DELIVERY_FAILED_RETURNED -> EscrowFacade.RefundKind.DELIVERY_FAILED;
            case CARRIER_LOST -> throw new IllegalStateException("Thất lạc không rút ký quỹ (policy 10.6)");
        };
    }

    /** Yêu cầu hệ thống do nhân viên xác nhận hãng làm mất kiện chiều đi. */
    private static boolean carrierLost(RefundRequest r) {
        return r.isSystemGenerated() && CancellationRefunds.Cause.CARRIER_LOST.name().equals(r.getReason());
    }

    private static EscrowFacade.RefundPosting posting(RefundRequest r, long orderId, String reference,
                                                      EscrowFacade.OnlineChannel channel) {
        return new EscrowFacade.RefundPosting(orderId, reference, kindOf(r), r.getRefundGrossAmount().longValueExact(),
                r.getRefundCommissionAmount().longValueExact(), r.getPlatformDiscountRefund().longValueExact(),
                r.getCoinRefundAmount().longValueExact(), r.getShippingRefundAmount().longValueExact(),
                r.getRefundAmount().longValueExact(), vendorCharge(r), channel);
    }
}
