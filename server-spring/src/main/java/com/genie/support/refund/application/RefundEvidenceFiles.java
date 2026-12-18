// Tệp bằng chứng trả hàng — nhận tệp tạm, đặt ở khóa chính thức, link xem ký tạm 10 phút (UC-SUP-01, 03; plan C8 D4, N6)
package com.genie.support.refund.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.storage.ObjectStorage;
import com.genie.common.storage.UploadPurpose;
import com.genie.common.storage.UploadService;
import com.genie.support.refund.domain.EvidenceRole;
import com.genie.support.refund.domain.MediaType;
import com.genie.support.refund.domain.RefundEvidence;
import com.genie.support.refund.domain.RefundEvidenceRepository;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Bucket riêng tư {@code refund-evidence}, khóa {@code refund/{id}/{customer|vendor}/{uuid}.{ext}} (LUU_TRU). Loại tệp suy từ
 * đuôi khóa do chính backend sinh lúc cấp link tải lên ({@code .mp4} = video) — không tin {@code media_type} client gửi.
 * Quyền xem kiểm ở service gọi (khách của đơn, chủ shop của đơn, Staff {@code HANDLE_DISPUTE}).
 */
@Component
public class RefundEvidenceFiles {

    static final Duration LINK_TTL = Duration.ofMinutes(10);
    static final int MAX_PER_ROUND = 10;

    /** Một tệp đã đặt ở khóa chính thức. */
    public record Stored(String objectKey, MediaType mediaType) {
    }

    private final UploadService uploads;
    private final ObjectStorage storage;
    private final RefundEvidenceRepository evidences;

    public RefundEvidenceFiles(UploadService uploads, ObjectStorage storage, RefundEvidenceRepository evidences) {
        this.uploads = uploads;
        this.storage = storage;
        this.evidences = evidences;
    }

    /** Loại tệp theo đuôi khóa tạm (trước khi chuyển) — dùng để kiểm "≥ 1 ảnh + ≥ 1 video" (D2). */
    public static MediaType typeOf(String objectKey) {
        String k = objectKey == null ? "" : objectKey.toLowerCase(Locale.ROOT);
        return k.endsWith(".mp4") ? MediaType.VIDEO : MediaType.IMAGE;
    }

    /** Kiểm số tệp của một lượt nộp. */
    public static void checkCount(List<String> keys) {
        if (keys.size() > MAX_PER_ROUND) {
            throw InvalidRequestException.of("evidence", "TOO_MANY", keys.size(),
                    "Tối đa " + MAX_PER_ROUND + " tệp bằng chứng mỗi lần.");
        }
    }

    /** Chuyển tệp tạm của {@code userId} vào khóa của yêu cầu rồi ghi dòng {@code refund_evidences}. */
    public List<RefundEvidence> attach(long userId, long refundRequestId, EvidenceRole role, int round, List<String> keys) {
        if (keys.isEmpty()) {
            throw new BusinessException(ErrorCode.REFUND_EVIDENCE_MISSING, "Chọn ít nhất một ảnh / video bằng chứng.");
        }
        checkCount(keys);
        String prefix = "refund/" + refundRequestId + "/" + role.name().toLowerCase(Locale.ROOT) + "/";
        int order = evidences.findByRefundRequestIdOrderBySubmissionRoundAscDisplayOrderAsc(refundRequestId).size();
        List<RefundEvidence> out = new ArrayList<>();
        for (String key : keys) {
            MediaType type = typeOf(key);
            UploadService.StoredFile f = uploads.promoteTo(userId, UploadPurpose.REFUND_EVIDENCE, key, prefix);
            out.add(evidences.save(RefundEvidence.builder().refundRequestId(refundRequestId).mediaUrl(f.objectKey())
                    .mediaType(type).displayOrder(++order).submissionRound(round).uploadedByRole(role).build()));
        }
        return out;
    }

    /** Link GET ký tạm 10 phút. */
    public String signedUrl(String objectKey) {
        return storage.presignGet(UploadPurpose.REFUND_EVIDENCE.bucket(), objectKey, LINK_TTL);
    }

    public List<RefundEvidence> of(long refundRequestId) {
        return evidences.findByRefundRequestIdOrderBySubmissionRoundAscDisplayOrderAsc(refundRequestId);
    }
}
