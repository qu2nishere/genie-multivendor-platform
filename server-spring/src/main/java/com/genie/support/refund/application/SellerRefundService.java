// Shop xử lý yêu cầu trả hàng (UC-SUP-02; API 10.4; plan C8 D4, D6, D7)
package com.genie.support.refund.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.order.order.application.OrderReturnService;
import com.genie.support.refund.domain.EvidenceRole;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundRequestType;
import com.genie.support.refund.domain.RefundResolution;
import com.genie.support.refund.domain.RefundStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chỉ yêu cầu của đơn thuộc shop người gọi ({@code orders.vendor_id = users.id} của chủ shop); khác → {@code 404}. Sai bước →
 * {@code 409 GNE-SUP-4093}; yêu cầu bổ sung lần hai → {@code 409 GNE-SUP-4091}.
 */
@Service
public class SellerRefundService {

    private static final Set<RefundStatus> SHOP_EVIDENCE_ALLOWED = Set.of(RefundStatus.REQUESTED,
            RefundStatus.AWAITING_EVIDENCE, RefundStatus.SHOP_REJECTED, RefundStatus.DISPUTED);

    private final RefundRequestRepository requests;
    private final OrderRefundFacade orders;
    private final RefundWorkflow workflow;
    private final RefundEvidenceFiles files;
    private final RefundNotifier notifier;
    private final Clock clock;

    public SellerRefundService(RefundRequestRepository requests, OrderRefundFacade orders, RefundWorkflow workflow,
                               RefundEvidenceFiles files, RefundNotifier notifier, Clock clock) {
        this.requests = requests;
        this.orders = orders;
        this.workflow = workflow;
        this.files = files;
        this.notifier = notifier;
        this.clock = clock;
    }

    /** "Yêu cầu bổ sung" — một lần, đồng hồ 48 giờ của shop dừng, khách có 48 giờ. */
    @Transactional
    public long requestEvidence(long vendorUserId, long id, String message) {
        Owned x = owned(vendorUserId, id);
        String msg = required(message, "message", 500);
        if (x.r().getEvidenceRequestedAt() != null) {
            throw new BusinessException(ErrorCode.REFUND_EVIDENCE_ALREADY_REQUESTED);
        }
        step(x.r(), RefundStatus.REQUESTED);
        x.r().requestMoreEvidence(msg, now());
        requests.save(x.r());
        notifier.updated(x.r(), x.o(), "EVIDENCE_REQUESTED", "Shop cần thêm bằng chứng",
                "Shop yêu cầu bổ sung cho yêu cầu " + x.r().displayCode() + ": " + msg + " — bạn có 48 giờ để gửi.");
        return id;
    }

    /** "Đồng ý hoàn tiền" / "Đồng ý nhận lại hàng" (D6, D7). {@code WITH_RETURN} cho yêu cầu chỉ hoàn tiền → 409. */
    @Transactional
    public long approve(long vendorUserId, long id, String resolution, ClientInfo client) {
        Owned x = owned(vendorUserId, id);
        RefundResolution mode = RefundRequestService.parse(RefundResolution.class, resolution, "resolution");
        step(x.r(), RefundStatus.REQUESTED);
        if (mode == RefundResolution.APPROVE_WITH_RETURN && x.r().getRequestType() == RefundRequestType.REFUND_ONLY) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP,
                    "Khách chọn hoàn tiền không trả hàng — không thể yêu cầu gửi trả hàng.");
        }
        if (x.r().needsPlatformConfirmation()) {
            workflow.askPlatformToConfirm(x.r(), "VENDOR");   // lỗi hãng: sàn ứng tiền nên sàn xác nhận trước (policy 11.4)
            return id;
        }
        x.r().approveByShop(mode, null, now());
        workflow.afterApproval(x.r(), OrderReturnService.Actor.VENDOR, vendorUserId, client);
        notifier.updated(x.r(), x.o(), "APPROVED", "Shop đã đồng ý yêu cầu trả hàng",
                mode == RefundResolution.APPROVE_WITH_RETURN
                        ? "Vui lòng gửi trả hàng trong 7 ngày — vận đơn chiều về đã được tạo cho yêu cầu " + x.r().displayCode() + "."
                        : "Yêu cầu " + x.r().displayCode() + " được hoàn tiền ngay.");
        return id;
    }

    /** "Từ chối" — đơn giữ {@code RETURN_REQUESTED}, khách có 48 giờ khiếu nại lên sàn (D6, D15). */
    @Transactional
    public long reject(long vendorUserId, long id, String reason) {
        Owned x = owned(vendorUserId, id);
        String why = required(reason, "reason", 500);
        step(x.r(), RefundStatus.REQUESTED);
        x.r().shopReject(why, now());
        requests.save(x.r());
        notifier.updated(x.r(), x.o(), "REJECTED", "Shop từ chối yêu cầu trả hàng",
                "Lý do: " + why + ". Bạn có 48 giờ để khiếu nại lên Genie, quá hạn yêu cầu sẽ đóng.");
        return id;
    }

    /** "Nhờ Sàn phân xử". */
    @Transactional
    public long escalate(long vendorUserId, long id) {
        Owned x = owned(vendorUserId, id);
        if (x.r().getStatus() != RefundStatus.REQUESTED && x.r().getStatus() != RefundStatus.AWAITING_EVIDENCE
                && x.r().getStatus() != RefundStatus.SHOP_REJECTED) {
            throw RefundRequestService.invalidStep();
        }
        x.r().escalateToDispute("VENDOR", now());
        requests.save(x.r());
        notifier.updated(x.r(), x.o(), "ESCALATED", "Yêu cầu trả hàng đã chuyển Genie phân xử",
                "Shop đã nhờ Genie phân xử yêu cầu " + x.r().displayCode() + ".");
        notifier.disputeOpened(x.r(), x.o());
        return id;
    }

    /** "Đã nhận hàng hoàn" — khi webhook hãng chưa về (D6) → {@code APPROVED} → hoàn tiền. */
    @Transactional
    public long confirmReturnReceived(long vendorUserId, long id) {
        Owned x = owned(vendorUserId, id);
        step(x.r(), RefundStatus.AWAITING_RETURN_SHIPMENT);
        receive(x.r(), now());
        workflow.startRefund(x.r());
        notifier.updated(x.r(), x.o(), "RETURN_RECEIVED", "Shop đã nhận hàng hoàn",
                "Yêu cầu " + x.r().displayCode() + " đang được hoàn tiền.");
        return id;
    }

    /** Shop gửi bằng chứng (D4) — trước khi sàn ra phán quyết. */
    @Transactional
    public long addEvidence(long vendorUserId, long id, List<String> keys) {
        Owned x = owned(vendorUserId, id);
        if (!SHOP_EVIDENCE_ALLOWED.contains(x.r().getStatus())) {
            throw RefundRequestService.invalidStep();
        }
        List<String> clean = keys == null ? List.of() : keys.stream().filter(k -> k != null && !k.isBlank()).toList();
        files.attach(vendorUserId, id, EvidenceRole.VENDOR, 1, clean);
        return id;
    }

    /** Ghi nhận hàng hoàn về kho (lỡ webhook lấy hàng → coi như đã lấy). Dùng chung cho Admin. */
    static void receive(RefundRequest r, OffsetDateTime now) {
        if (r.getReturnShippedAt() == null) {
            r.markReturnShipped(now);
        }
        r.confirmReturnReceived(now);
    }

    // ===== nội bộ =====

    private record Owned(RefundRequest r, OrderRefundFacade.Snapshot o) {
    }

    private Owned owned(long vendorUserId, long id) {
        RefundRequest r = requests.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        if (o.vendorUserId() != vendorUserId || r.isSystemGenerated()) {
            throw new BusinessException(ErrorCode.REFUND_NOT_FOUND);
        }
        return new Owned(r, o);
    }

    private static void step(RefundRequest r, RefundStatus expected) {
        if (r.getStatus() != expected) {
            throw RefundRequestService.invalidStep();
        }
    }

    private static String required(String value, String field, int max) {
        String v = value == null ? "" : value.strip();
        if (v.isEmpty() || v.length() > max) {
            throw InvalidRequestException.of(field, "REQUIRED", null, "Nhập nội dung (≤ " + max + " ký tự).");
        }
        return v;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
