// Admin phong tỏa / gỡ phong tỏa ký quỹ (UC-SUP-03; API 11.4; plan C8 D13, U06.02)
package com.genie.support.dispute.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.application.OrderReturnService;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.support.refund.application.RefundWorkflow;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundStatus;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code FROZEN}: không giải ngân (job bỏ qua vì không còn {@code HELD}), không hoàn. Đã {@code RELEASED / REFUNDED} →
 * {@code 409 GNE-PAY-4093}. Gỡ → trạng thái đã nhớ; yêu cầu đã duyệt đang chờ vì phong tỏa → mở lệnh hoàn ngay.
 */
@Service
public class EscrowFreezeService {

    public record EscrowStatusView(long id, String status) {
    }

    private final EscrowFacade escrow;
    private final RefundRequestRepository requests;
    private final RefundWorkflow workflow;
    private final OrderReturnService orderReturns;
    private final AuditLogger audit;

    public EscrowFreezeService(EscrowFacade escrow, RefundRequestRepository requests, RefundWorkflow workflow,
                               OrderReturnService orderReturns, AuditLogger audit) {
        this.escrow = escrow;
        this.requests = requests;
        this.workflow = workflow;
        this.orderReturns = orderReturns;
        this.audit = audit;
    }

    @Transactional
    public EscrowStatusView freeze(long staffId, long escrowId, String reason, ClientInfo client) {
        String why = reason == null ? "" : reason.strip();
        if (why.isEmpty() || why.length() > 500) {
            throw InvalidRequestException.of("reason", "REQUIRED", null, "Nhập lý do phong tỏa (≤ 500 ký tự).");
        }
        EscrowFacade.EscrowSnapshot s = escrow.freeze(escrowId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        record(AuditAction.ESCROW_FROZEN, staffId, s, why, client);
        return new EscrowStatusView(s.id(), s.status());
    }

    @Transactional
    public EscrowStatusView unfreeze(long staffId, long escrowId, ClientInfo client) {
        // khóa đơn trước ký quỹ: gỡ phong tỏa có thể mở lệnh hoàn / hoàn Điểm ngay (thứ tự khóa — plan sửa sổ cái mục 5)
        escrow.orderIdOf(escrowId).ifPresent(orderReturns::lockOrder);
        EscrowFacade.EscrowSnapshot s = escrow.unfreeze(escrowId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        record(AuditAction.ESCROW_UNFROZEN, staffId, s, null, client);
        requests.findFirstByOrderIdAndStatusOrderByIdDesc(s.orderId(), RefundStatus.APPROVED)
                .ifPresent(r -> workflow.startRefund(requests.lockById(r.getId()).orElseThrow()));
        return new EscrowStatusView(s.id(), s.status());
    }

    private void record(AuditAction action, long staffId, EscrowFacade.EscrowSnapshot s, String reason,
                        ClientInfo client) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("escrow_id", s.id());
        details.put("order_id", s.orderId());
        details.put("status", s.status());
        details.put("reason", reason);
        audit.record(action, staffId, String.valueOf(s.id()), details, client, true);
    }
}
