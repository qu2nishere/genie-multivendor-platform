// Sàn phân xử tranh chấp trả hàng (UC-SUP-03; API 11.4; plan C8 D14, U06.01)
package com.genie.support.dispute.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.order.order.application.OrderReturnService;
import com.genie.payment.refund.application.RefundPaymentFacade;
import com.genie.support.refund.application.RefundNotifier;
import com.genie.support.refund.application.RefundWorkflow;
import com.genie.support.refund.domain.DisputeOutcome;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundRequestType;
import com.genie.support.refund.domain.RefundResolution;
import com.genie.support.refund.domain.RefundStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phán quyết ({@code outcome}): {@code REFUND_NOW} (hoàn ngay), {@code RETURN_THEN_REFUND} (vận đơn chiều về, khách 7 ngày),
 * {@code DENY} (bác — đơn {@code COMPLETED}, ký quỹ {@code HELD}, phán quyết cuối), {@code CARRIER_FAULT} (sàn ứng tiền hoàn
 * khách, shop vẫn được giải ngân). {@code verdict} bắt buộc. Mở lại chỉ phán quyết có lợi cho khách, chưa hoàn, trong 24 giờ.
 */
@Service
public class DisputeService {

    private final RefundRequestRepository requests;
    private final OrderRefundFacade orders;
    private final RefundWorkflow workflow;
    private final RefundPaymentFacade payments;
    private final RefundNotifier notifier;
    private final AuditLogger audit;
    private final Clock clock;

    public DisputeService(RefundRequestRepository requests, OrderRefundFacade orders, RefundWorkflow workflow,
                          RefundPaymentFacade payments, RefundNotifier notifier, AuditLogger audit, Clock clock) {
        this.requests = requests;
        this.orders = orders;
        this.workflow = workflow;
        this.payments = payments;
        this.notifier = notifier;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public long resolve(long staffId, long id, String outcomeRaw, String verdict, ClientInfo client) {
        RefundRequest r = lock(id);
        DisputeOutcome outcome;
        try {
            outcome = DisputeOutcome.valueOf(outcomeRaw == null ? "" : outcomeRaw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw InvalidRequestException.of("outcome", "INVALID_VALUE", outcomeRaw, "Phán quyết không hợp lệ.");
        }
        String note = verdict == null ? "" : verdict.strip();
        if (note.isEmpty() || note.length() > 2000) {
            throw InvalidRequestException.of("verdict", "REQUIRED", null, "Nhập biên bản phân xử (≤ 2000 ký tự).");
        }
        if (r.getStatus() != RefundStatus.DISPUTED) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        switch (outcome) {
            case REFUND_NOW, CARRIER_FAULT -> {
                r.approve(staffId, RefundResolution.APPROVE_REFUND_ONLY, note, now);
                r.recordOutcome(outcome);
                workflow.afterApproval(r, OrderReturnService.Actor.SYSTEM, staffId, client);
            }
            case RETURN_THEN_REFUND -> {
                if (r.getRequestType() == RefundRequestType.REFUND_ONLY) {
                    throw new BusinessException(ErrorCode.REFUND_INVALID_STEP,
                            "Khách chọn hoàn tiền không trả hàng — chọn REFUND_NOW hoặc DENY.");
                }
                r.approve(staffId, RefundResolution.APPROVE_WITH_RETURN, note, now);
                r.recordOutcome(outcome);
                workflow.afterApproval(r, OrderReturnService.Actor.SYSTEM, staffId, client);
            }
            case DENY -> {
                r.reject(staffId, note, now);
                r.recordOutcome(outcome);
                workflow.closeWithoutRefund(r, OrderReturnService.Actor.SYSTEM, staffId, "DISPUTE_DENIED", client);
            }
        }
        requests.save(r);
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("refund_code", r.getRefundCode());
        details.put("order_code", o.code());
        details.put("outcome", outcome.name());
        details.put("amount", r.getRefundAmount().longValue());
        details.put("verdict", note);
        audit.record(AuditAction.DISPUTE_RESOLVED, staffId, String.valueOf(r.getId()), details, client, true);
        notifier.resolved(r, o, outcome.name(), note);
        return id;
    }

    /** "Hàng đã về kho shop" — Staff xác nhận thay shop (webhook hãng không về). */
    @Transactional
    public long confirmReturnReceived(long staffId, long id) {
        RefundRequest r = lock(id);
        if (r.getStatus() != RefundStatus.AWAITING_RETURN_SHIPMENT) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP);
        }
        if (r.getReturnShippedAt() == null) {
            r.markReturnShipped(OffsetDateTime.now(clock));
        }
        r.confirmReturnReceived(OffsetDateTime.now(clock));
        requests.save(r);
        workflow.startRefund(r);
        return id;
    }

    /** "Mở lại" → {@code OPEN} — chỉ khi chưa có lệnh hoàn đang chạy / đã xong (D14). */
    @Transactional
    public long reopen(long staffId, long id) {
        RefundRequest r = lock(id);
        Optional<RefundPaymentFacade.RefundView> refund = payments.ofRequest(id);
        if (refund.isPresent() && !"FAILED".equals(refund.get().status())) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP, "Yêu cầu đang / đã hoàn tiền — không mở lại được.");
        }
        try {
            r.reopenDispute(OffsetDateTime.now(clock));
        } catch (IllegalStateException e) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP, "Không mở lại được: " + e.getMessage() + ".");
        }
        requests.save(r);
        return id;
    }

    private RefundRequest lock(long id) {
        return requests.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
    }
}
