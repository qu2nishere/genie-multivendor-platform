// Vận đơn chiều về của yêu cầu trả hàng (UC-SUP-02 phương án 2; plan C8 D7, U04.02)
package com.genie.support.refund.application;

import com.genie.order.order.application.OrderRefundFacade;
import com.genie.shipping.shipment.application.ShipmentFacade;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundStatus;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tạo vận đơn {@code RETURN} SAU commit quyết định duyệt (lỗi hãng không chặn quyết định của shop — báo Staff tạo tay); cùng
 * hãng của vận đơn chiều đi. Webhook hãng ({@link ShipmentStatusChangedEvent} chiều {@code RETURN}, đồng bộ trong transaction
 * webhook): đã lấy hàng → {@code return_shipped_at}; giao về kho shop → {@code APPROVED} → hoàn tiền.
 */
@Component
public class ReturnShipments {

    private static final Logger log = LoggerFactory.getLogger(ReturnShipments.class);
    private static final Set<String> PICKED = Set.of("PICKED_UP", "IN_TRANSIT", "OUT_FOR_DELIVERY");

    private final RefundRequestRepository requests;
    private final OrderRefundFacade orders;
    private final ShipmentFacade shipments;
    private final RefundWorkflow workflow;
    private final RefundNotifier notifier;
    private final TransactionTemplate newTx;

    public ReturnShipments(RefundRequestRepository requests, OrderRefundFacade orders, ShipmentFacade shipments,
                           RefundWorkflow workflow, RefundNotifier notifier, PlatformTransactionManager txManager) {
        this.requests = requests;
        this.orders = orders;
        this.shipments = shipments;
        this.workflow = workflow;
        this.notifier = notifier;
        this.newTx = new TransactionTemplate(txManager);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApprovedWithReturn(RefundWorkflow.ReturnWaybillDue due) {
        create(due.refundRequestId());
    }

    /** Tạo vận đơn chiều về (idempotent — {@code ShipmentFacade.createReturn} trả vận đơn cũ nếu đã có). */
    public void create(long refundRequestId) {
        try {
            newTx.executeWithoutResult(s -> {
                RefundRequest r = requests.findById(refundRequestId).orElseThrow();
                if (r.getStatus() != RefundStatus.AWAITING_RETURN_SHIPMENT) {
                    return;
                }
                String carrier = shipments.outbound(r.getOrderId()).map(w -> w.carrier()).orElse(null);
                if (carrier == null) {
                    throw new IllegalStateException("Đơn chưa có vận đơn chiều đi");
                }
                shipments.createReturn(refundRequestId, orders.returnParcel(r.getOrderId()), carrier);
            });
        } catch (RuntimeException e) {
            log.warn("Không tạo được vận đơn chiều về cho yêu cầu {}: {}", refundRequestId, e.toString());
            notifier.staffAlert("Cần tạo vận đơn chiều về TRRF" + refundRequestId,
                    "Hãng vận chuyển chưa tạo được vận đơn hoàn hàng (" + e.getMessage() + "). Tạo tay và báo khách.");
        }
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onShipmentStatusChanged(ShipmentStatusChangedEvent event) {
        if (event.outbound() || event.refundRequestId() == null) {
            return;
        }
        RefundRequest r = requests.lockById(event.refundRequestId()).orElse(null);
        if (r == null || r.getStatus() != RefundStatus.AWAITING_RETURN_SHIPMENT) {
            return;
        }
        if (PICKED.contains(event.status())) {
            r.markReturnShipped(event.occurredAt());
            requests.save(r);
        } else if ("DELIVERED".equals(event.status())) {
            SellerRefundService.receive(r, event.occurredAt());
            requests.save(r);
            workflow.startRefund(r);
            orders.find(r.getOrderId()).ifPresent(o -> notifier.updated(r, o, "RETURN_RECEIVED",
                    "Hàng hoàn đã về shop", "Yêu cầu " + r.displayCode() + " đang được hoàn tiền."));
        }
    }
}
