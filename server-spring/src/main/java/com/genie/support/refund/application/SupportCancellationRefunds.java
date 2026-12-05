// Hoàn tiền đơn online đã trả bị hủy / hãng hoàn hàng về shop (UC-ORD-10 b4, UC-LOG-03; plan C8 D17, U05.04)
package com.genie.support.refund.application;

import com.genie.order.order.application.CancellationRefunds;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestItem;
import com.genie.support.refund.domain.RefundRequestItemRepository;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundRequestType;
import com.genie.support.refund.domain.RefundResolution;
import com.genie.support.refund.domain.RefundStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

/**
 * Thay bản mặc định của C5 (báo Staff hoàn tay). Gọi TRONG transaction hủy / nhận hàng hoàn: tạo yêu cầu hệ thống
 * {@code REFUND_ONLY} {@code APPROVED} cho toàn bộ đơn (kể cả phí ship) + lệnh hoàn; gọi cổng sau commit (N4). Không hoàn
 * Điểm / voucher / tồn kho — C5 / C6 / C4 đã làm lúc hủy (D17).
 */
@Component
public class SupportCancellationRefunds implements CancellationRefunds {

    private final RefundRequestRepository requests;
    private final RefundRequestItemRepository items;
    private final OrderRefundFacade orders;
    private final RefundWorkflow workflow;
    private final Clock clock;

    /**
     * {@code @Lazy}: {@code OrderLifecycleService} cần cổng này lúc khởi tạo, còn {@link OrderRefundFacade} /
     * {@link RefundWorkflow} lại cần {@code OrderLifecycleService} — proxy lười cắt vòng bean.
     */
    public SupportCancellationRefunds(RefundRequestRepository requests, RefundRequestItemRepository items,
                                      @Lazy OrderRefundFacade orders, @Lazy RefundWorkflow workflow, Clock clock) {
        this.requests = requests;
        this.items = items;
        this.orders = orders;
        this.workflow = workflow;
        this.clock = clock;
    }

    @Override
    public void refund(long orderId, String orderCode, String reasonCode) {
        OrderRefundFacade.Snapshot o = orders.find(orderId).orElseThrow();
        if (o.netPaid() <= 0 || requests.existsByOrderIdAndStatusIn(orderId, List.of(RefundStatus.APPROVED,
                RefundStatus.REFUNDED))) {
            return;   // đã hoàn hết / đã có yêu cầu hoàn — gọi lại không tạo lần hai
        }
        RefundAmounts.Breakdown b = RefundAmounts.compute(o, o.items().stream()
                .map(i -> new RefundAmounts.Request(i.id(), i.quantity())).toList(), Map.of());
        OffsetDateTime now = OffsetDateTime.now(clock);
        RefundRequest r = requests.save(RefundRequest.builder().orderId(orderId).requestedByUserId(o.customerId())
                .refundAmount(BigDecimal.valueOf(b.cash())).reason(reasonCode).requestType(RefundRequestType.REFUND_ONLY)
                .resolutionMode(RefundResolution.APPROVE_REFUND_ONLY).status(RefundStatus.APPROVED).requestedAt(now)
                .shopResponseDueAt(now).resolvedAt(now).systemGenerated(true)
                .refundGrossAmount(BigDecimal.valueOf(b.gross())).refundCommissionAmount(BigDecimal.valueOf(b.commission()))
                .platformDiscountRefund(BigDecimal.valueOf(b.platform())).coinRefundAmount(BigDecimal.valueOf(b.coin()))
                .shippingRefundAmount(BigDecimal.valueOf(b.shipping()))
                .resolutionNote("Hoàn tiền tự động — " + reasonCode).build());
        r.setRefundCode("TRRF" + r.getId());
        requests.save(r);
        for (RefundAmounts.Line l : b.lines()) {
            items.save(RefundRequestItem.builder().refundRequestId(r.getId()).orderItemId(l.orderItemId())
                    .quantity(l.quantity()).itemRefundAmount(BigDecimal.valueOf(l.cash())).build());
        }
        workflow.startRefund(r);
    }
}
