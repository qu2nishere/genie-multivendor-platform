// Sàn vừa duyệt / từ chối đề xuất danh mục của shop — UC-CAT-17 bước 5, 5a
package com.genie.catalog.proposal.event;

/**
 * @param categoryId danh mục vừa tạo ({@code null} khi từ chối)
 * @param reason     lý do từ chối ({@code null} khi duyệt)
 */
public record CategoryProposalReviewedEvent(long proposalId, long vendorUserId, String proposedName, Long categoryId,
                                            String reason) {

    public boolean approved() {
        return categoryId != null;
    }
}
