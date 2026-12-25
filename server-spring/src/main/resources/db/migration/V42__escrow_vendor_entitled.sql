-- Shop được quyền nhận phần ký quỹ còn lại dù đơn không COMPLETED (plan sửa sổ cái L01.01; policy 9.3; ENTITY 6.3).
-- Đơn hoàn hết do lỗi hãng chuyển REFUNDED nên không bao giờ COMPLETED. Nếu lúc hoàn ký quỹ đang phong tỏa, lần giải ngân
-- ngay bị bỏ qua và job giải ngân (chỉ nhận đơn COMPLETED) không bao giờ chọn lại — shop kẹt tiền vĩnh viễn.
ALTER TABLE escrow_ledgers ADD COLUMN vendor_entitled_at TIMESTAMPTZ NULL;

COMMENT ON COLUMN escrow_ledgers.vendor_entitled_at IS
    'Thời điểm shop được quyền nhận phần còn lại dù đơn không COMPLETED (lỗi hãng, thất lạc) — job giải ngân nhận ký quỹ HELD có cột này';

-- Cứu dữ liệu đã kẹt: ký quỹ còn mở của đơn REFUNDED có yêu cầu lỗi hãng đã hoàn. Chỉ đánh dấu — job giải ngân (khóa
-- FOR UPDATE SKIP LOCKED, chỉ nhận HELD) tự trả shop đúng một lần, không sửa ví bằng tay.
UPDATE escrow_ledgers e
SET vendor_entitled_at = now(),
    release_eligible_at = LEAST(coalesce(e.release_eligible_at, now()), now())
FROM orders o
WHERE o.id = e.order_id
  AND o.status = 'REFUNDED'
  AND e.status IN ('HELD', 'FROZEN', 'DISPUTED')
  AND e.vendor_entitled_at IS NULL
  AND EXISTS (SELECT 1 FROM refund_requests r
              WHERE r.order_id = e.order_id AND r.status = 'REFUNDED' AND r.at_fault_party = 'CARRIER');

-- Job giải ngân chọn thêm ký quỹ có quyền nhận tiền (đơn không COMPLETED).
CREATE INDEX idx_escrow_ledgers_entitled_release ON escrow_ledgers (release_eligible_at)
    WHERE status = 'HELD' AND vendor_entitled_at IS NOT NULL;

-- Nhật ký khi tiền hoàn vẫn ra lúc ký quỹ đang phong tỏa (lưới an toàn L01.05).
ALTER TABLE system_logs DROP CONSTRAINT ck_system_logs_action_type;
ALTER TABLE system_logs ADD CONSTRAINT ck_system_logs_action_type CHECK (action_type IN (
    'LOGIN_SUCCESS', 'LOGIN_FAILED', 'ACCOUNT_LOCKED', 'ACCOUNT_SUSPENDED', 'ACCOUNT_REACTIVATED',
    'KYC_SUBMITTED', 'KYC_APPROVED', 'KYC_REJECTED', 'ORDER_STATUS_CHANGED', 'ESCROW_RELEASED',
    'PAYOUT_APPROVED', 'PAYOUT_REJECTED', 'REFUND_PROCESSED', 'REVIEW_HIDDEN', 'COMMISSION_UPDATED',
    'PERMISSION_GRANTED', 'PERMISSION_REVOKED', 'RBAC_ROLE_CHANGED', 'STAFF_INVITED', 'PII_ANONYMIZED',
    'ACCESS_DENIED', 'PRODUCT_MODERATED',
    'PASSWORD_CHANGED', 'PASSWORD_RESET', 'EMAIL_CHANGED', 'OAUTH_LINKED', 'OAUTH_UNLINKED', 'SESSION_REVOKED',
    'ACCOUNT_DELETION_REQUESTED', 'ACCOUNT_DELETION_CANCELLED',
    'BANNER_CHANGED',
    'KYC_SUPPLEMENT_REQUESTED', 'KYC_REQUEUED', 'KYC_DOCUMENT_VIEWED', 'PAYOUT_ACCOUNT_CHANGED',
    'BANNER_CREATED', 'BANNER_UPDATED', 'BANNER_ACTIVATED', 'BANNER_DEACTIVATED', 'BANNER_DELETED',
    'PLATFORM_NOTIFICATION_PUBLISHED', 'PLATFORM_NOTIFICATION_UPDATED', 'PLATFORM_NOTIFICATION_DELETED',
    'VOUCHER_CREATED', 'VOUCHER_UPDATED', 'VOUCHER_DISABLED', 'VOUCHER_DELETED',
    'FLASH_SALE_CREATED', 'FLASH_SALE_SCHEDULED', 'FLASH_SALE_ENDED', 'FLASH_SALE_ITEM_REVIEWED',
    'COD_RECONCILED',
    'ESCROW_FROZEN', 'ESCROW_UNFROZEN', 'DISPUTE_RESOLVED',
    'REVIEW_RESTORED', 'REFUND_SWITCHED_TO_TRANSFER',
    'ESCROW_REFUNDED_WHILE_FROZEN'
));
