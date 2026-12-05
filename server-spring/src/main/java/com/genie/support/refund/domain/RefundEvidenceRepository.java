package com.genie.support.refund.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundEvidenceRepository extends JpaRepository<RefundEvidence, Long> {

    List<RefundEvidence> findByRefundRequestIdOrderBySubmissionRoundAscDisplayOrderAsc(Long refundRequestId);

    int countByRefundRequestIdAndUploadedByRole(Long refundRequestId, EvidenceRole role);
}
