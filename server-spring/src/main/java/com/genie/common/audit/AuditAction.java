package com.genie.common.audit;

/**
 * Enum AuditAction — ENTITY.md Phụ lục A. ← SystemLog.actionType (mở rộng: MFA_ENABLED, MFA_DISABLED, MFA_CHALLENGE_FAILED, PAYOUT_REVIEWED)
 * Từ {@code PASSWORD_CHANGED} trở đi: bổ sung cho phân hệ AUTH (plan AUTH D20, V14__auth_additions.sql) — giữ đồng bộ với
 * {@code ck_system_logs_action_type}.
 */
public enum AuditAction {                                                                      // ← SystemLog.actionType (mở rộng: MFA_ENABLED, MFA_DISABLED, MFA_CHALLENGE_FAILED, PAYOUT_REVIEWED)
    LOGIN_SUCCESS, LOGIN_FAILED, ACCOUNT_LOCKED, ACCOUNT_SUSPENDED, ACCOUNT_REACTIVATED,
    KYC_SUBMITTED, KYC_APPROVED, KYC_REJECTED, ORDER_STATUS_CHANGED, ESCROW_RELEASED,
    PAYOUT_APPROVED, PAYOUT_REJECTED, REFUND_PROCESSED, REVIEW_HIDDEN, COMMISSION_UPDATED,
    PERMISSION_GRANTED, PERMISSION_REVOKED, RBAC_ROLE_CHANGED, STAFF_INVITED, PII_ANONYMIZED,
    ACCESS_DENIED, PRODUCT_MODERATED,                 // lần truy cập bị chặn quyền (màn Nhật ký), kết quả duyệt sản phẩm
    // ===== AUTH (plan AUTH D20) =====
    PASSWORD_CHANGED, PASSWORD_RESET, EMAIL_CHANGED, OAUTH_LINKED, OAUTH_UNLINKED, SESSION_REVOKED,
    ACCOUNT_DELETION_REQUESTED, ACCOUNT_DELETION_CANCELLED,
    // ===== Banner trang chủ (plan 2026-11-16 banner D1, V18) — CHỈ CÒN cho bản ghi cũ (details.op); code mới ghi 5 mã bên dưới =====
    BANNER_CHANGED,
    // ===== Mở shop & KYC (plan 2026-11-16 Mở shop & KYC D3, V20) =====
    KYC_SUPPLEMENT_REQUESTED, KYC_REQUEUED, KYC_DOCUMENT_VIEWED, PAYOUT_ACCOUNT_CHANGED,
    // ===== Banner theo động từ cụ thể (plan 2026-11-22 nhật ký banner N1, V24) — sửa kèm details.changes {trường: {from, to}} =====
    BANNER_CREATED, BANNER_UPDATED, BANNER_ACTIVATED, BANNER_DEACTIVATED, BANNER_DELETED,
    // ===== Thông báo toàn sàn (UC-NOT-05) + voucher sàn (UC-PRO-02) — plan 2026-11-26, V27 =====
    PLATFORM_NOTIFICATION_PUBLISHED, PLATFORM_NOTIFICATION_UPDATED, PLATFORM_NOTIFICATION_DELETED,
    VOUCHER_CREATED, VOUCHER_UPDATED, VOUCHER_DISABLED, VOUCHER_DELETED,
    // ===== Flash Sale (UC-PRO-05 — plan C6 D12, V30) =====
    FLASH_SALE_CREATED, FLASH_SALE_SCHEDULED, FLASH_SALE_ENDED, FLASH_SALE_ITEM_REVIEWED,
    // ===== Đối soát COD (UC-LOG-03 — plan C4 D16, V31) =====
    COD_RECONCILED,
    // ===== Trả hàng & phân xử (UC-SUP-03 — plan C8 D13, D14, V32) =====
    ESCROW_FROZEN, ESCROW_UNFROZEN, DISPUTE_RESOLVED,
    // ===== Kiểm duyệt đánh giá (UC-SOC-05 — plan 2026-11-28 C7 D14, V33) =====
    REVIEW_RESTORED,
    // ===== VNPay từ chối hoàn → chuyển khoản tay (UC-SUP-04 — plan 2026-12-22 P07.07, V41) =====
    REFUND_SWITCHED_TO_TRANSFER,
    // ===== Tiền hoàn ra lúc ký quỹ đang phong tỏa — vẫn ghi sổ (policy 9.3 — plan sửa sổ cái L01.05, V42) =====
    ESCROW_REFUNDED_WHILE_FROZEN,
    // ===== Hàng thất lạc — nhân viên xác nhận / bỏ qua (policy 10.6 — plan sửa sổ cái L03, V43) =====
    PARCEL_LOST_CONFIRMED, PARCEL_LOST_DISMISSED,
    // ===== Tất toán sổ cái (policy 9.4 — plan sửa sổ cái L06, V45) =====
    SETTLEMENT_POSTED, SETTLEMENT_CANCELLED, CARRIER_CLAIM_WRITTEN_OFF,
    // ===== Cây danh mục (UC-CAT-14, 15, 17) và shop gửi lệnh rút (UC-ADM-04) — plan 2026-12-23 rà soát F04, V46 =====
    CATEGORY_CREATED, CATEGORY_UPDATED, CATEGORY_ACTIVATED, CATEGORY_DEACTIVATED, CATEGORY_DELETED,
    CATEGORY_ATTRIBUTE_CHANGED, CATEGORY_PROPOSAL_REVIEWED, WITHDRAWAL_REQUESTED;

    /**
     * Nhóm hiển thị trên màn Nhật ký hệ thống (API_SPEC 16; plan nhật ký kiểm toán D2). {@code switch} không có
     * {@code default}: thêm giá trị mới mà quên phân nhóm thì trình biên dịch báo lỗi.
     */
    public AuditCategory category() {
        return switch (this) {
            case LOGIN_SUCCESS, LOGIN_FAILED, PASSWORD_CHANGED, PASSWORD_RESET, EMAIL_CHANGED, OAUTH_LINKED,
                 OAUTH_UNLINKED, SESSION_REVOKED, ACCOUNT_DELETION_REQUESTED, ACCOUNT_DELETION_CANCELLED -> AuditCategory.AUTH;
            case KYC_SUBMITTED, KYC_APPROVED, KYC_REJECTED, KYC_SUPPLEMENT_REQUESTED, KYC_REQUEUED,
                 KYC_DOCUMENT_VIEWED -> AuditCategory.KYC;
            case COD_RECONCILED, REFUND_SWITCHED_TO_TRANSFER, ESCROW_REFUNDED_WHILE_FROZEN,
                 PARCEL_LOST_CONFIRMED, PARCEL_LOST_DISMISSED, SETTLEMENT_POSTED, SETTLEMENT_CANCELLED,
                 CARRIER_CLAIM_WRITTEN_OFF, WITHDRAWAL_REQUESTED,
                 ESCROW_FROZEN, ESCROW_UNFROZEN, DISPUTE_RESOLVED, ESCROW_RELEASED, PAYOUT_APPROVED, PAYOUT_REJECTED, REFUND_PROCESSED, ORDER_STATUS_CHANGED,
                 PAYOUT_ACCOUNT_CHANGED ->
                    AuditCategory.FINANCE;
            case REVIEW_HIDDEN, REVIEW_RESTORED, PRODUCT_MODERATED -> AuditCategory.MODERATION;
            case ACCOUNT_LOCKED, ACCOUNT_SUSPENDED, ACCOUNT_REACTIVATED, ACCESS_DENIED, PII_ANONYMIZED ->
                    AuditCategory.SECURITY;
            case COMMISSION_UPDATED, PERMISSION_GRANTED, PERMISSION_REVOKED, RBAC_ROLE_CHANGED, STAFF_INVITED,
                 BANNER_CHANGED, BANNER_CREATED, BANNER_UPDATED, BANNER_ACTIVATED, BANNER_DEACTIVATED, BANNER_DELETED,
                 PLATFORM_NOTIFICATION_PUBLISHED, PLATFORM_NOTIFICATION_UPDATED, PLATFORM_NOTIFICATION_DELETED,
                 VOUCHER_CREATED, VOUCHER_UPDATED, VOUCHER_DISABLED, VOUCHER_DELETED, FLASH_SALE_CREATED,
                 FLASH_SALE_SCHEDULED, FLASH_SALE_ENDED, FLASH_SALE_ITEM_REVIEWED, CATEGORY_CREATED, CATEGORY_UPDATED,
                 CATEGORY_ACTIVATED, CATEGORY_DEACTIVATED, CATEGORY_DELETED, CATEGORY_ATTRIBUTE_CHANGED,
                 CATEGORY_PROPOSAL_REVIEWED ->
                    AuditCategory.CONFIG;
        };
    }
}
