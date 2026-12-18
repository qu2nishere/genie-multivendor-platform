-- Plan 2026-11-28 C9 Ví & rút tiền (UC-VND-20, UC-ADM-04, UC-ADM-05 — plan_vi_rut_tien_c9.md D2, D4, D8, D9).
-- Số tạm V33 → V35 (V33 / V34 đã do C7 / C11 chiếm). KHÔNG sửa sau khi merge — thay đổi = V<n+1>.
-- Mã lệnh rút không lưu cột riêng: suy ra từ id — mã hiển thị PAYOUT-0012, nội dung chuyển khoản TRWD0012 (API 10.10, 11.6).

-- ===== (a) Bước duyệt / hoàn tất / từ chối (UC-ADM-05 b2–b5) =====
ALTER TABLE withdrawal_requests
    ADD COLUMN approved_at          TIMESTAMPTZ,       -- Finance Officer bấm "Duyệt chi"
    ADD COLUMN approved_by_admin_id BIGINT,            -- người duyệt chi
    ADD COLUMN bank_reference       VARCHAR(100),      -- mã giao dịch ngân hàng (SePay referenceCode hoặc nhập tay)
    ADD COLUMN rejection_code       VARCHAR(30);       -- ACCOUNT_MISMATCH / OPEN_DISPUTE / SUSPICIOUS / OTHER (API 16.4)

ALTER TABLE withdrawal_requests ADD CONSTRAINT ck_withdrawal_requests_rejection_code
    CHECK (rejection_code IS NULL OR rejection_code IN ('ACCOUNT_MISMATCH', 'OPEN_DISPUTE', 'SUSPICIOUS', 'OTHER'));
ALTER TABLE withdrawal_requests ADD CONSTRAINT fk_withdrawal_requests_vendor_wallets
    FOREIGN KEY (wallet_id) REFERENCES vendor_wallets(id);
ALTER TABLE withdrawal_requests ADD CONSTRAINT fk_withdrawal_requests_approved_by
    FOREIGN KEY (approved_by_admin_id) REFERENCES users(id);
ALTER TABLE withdrawal_requests ADD CONSTRAINT fk_withdrawal_requests_processed_by
    FOREIGN KEY (processed_by_admin_id) REFERENCES users(id);

-- ===== (b) Một lệnh đang mở mỗi ví (D4 — 409 GNE-WAL-4093; chặn cả hai request song song) =====
CREATE UNIQUE INDEX uk_withdrawal_requests_open_wallet ON withdrawal_requests (wallet_id)
    WHERE status IN ('PENDING', 'APPROVED', 'PROCESSING');

-- ===== (c) Hàng chờ Admin (lọc trạng thái, mới nhất trước) + hàng "chưa xác nhận > 24 giờ" =====
CREATE INDEX idx_withdrawal_requests_status_requested ON withdrawal_requests (status, requested_at DESC);
CREATE INDEX idx_withdrawal_requests_wallet ON withdrawal_requests (wallet_id, requested_at DESC);
CREATE INDEX idx_withdrawal_requests_approved ON withdrawal_requests (approved_at) WHERE status = 'APPROVED';

-- ===== (d) Sổ giao dịch ví của shop theo tháng (UC-VND-20 — read-model 10.10) =====
CREATE INDEX idx_wallet_transactions_wallet_created ON wallet_transactions (wallet_id, created_at DESC);
CREATE INDEX idx_escrow_ledgers_vendor_created ON escrow_ledgers (vendor_id, created_at DESC);
