-- Plan 2026-12-06 C11 email giao dịch (UC-NOT-03 — plan_email_giao_dich_c11.md D1, D2, D5, D10).
-- Outbox email = chính bảng notifications với channel = 'EMAIL' (ENTITY 10.1); dòng IN_APP để NULL các cột mới.
-- KHÔNG sửa sau khi merge — thay đổi = V<n+1>.

ALTER TABLE notifications
    ADD COLUMN template_key    VARCHAR(50),    -- MailTemplate.name() — mẫu thật của email (type chỉ là loại gần nhất)
    ADD COLUMN recipient_email VARCHAR(255),   -- chụp lúc xếp hàng: người dùng đổi email sau không gửi nhầm
    ADD COLUMN locale          VARCHAR(5),     -- vi / en (customer_profiles.preferred_language lúc xếp hàng)
    ADD COLUMN next_attempt_at TIMESTAMPTZ,    -- lần gửi kế tiếp (cũng là hạn "thuê" khi đang gửi); NULL = không gửi nữa
    ADD COLUMN last_error      VARCHAR(500),   -- lỗi SMTP gần nhất
    ADD COLUMN dedupe_key      VARCHAR(200);   -- mẫu "một lần": TEMPLATE:REF_TYPE:REF_ID — chống gửi trùng (D10)

-- Dòng EMAIL phải đủ thông tin để gửi
ALTER TABLE notifications ADD CONSTRAINT ck_notifications_email_fields
    CHECK (channel <> 'EMAIL' OR (template_key IS NOT NULL AND recipient_email IS NOT NULL));

-- EmailRetryJob / MailDispatcher: dòng đến hạn gửi (D5)
CREATE INDEX idx_notifications_email_due ON notifications (next_attempt_at)
    WHERE channel = 'EMAIL' AND delivery_status IN ('PENDING', 'FAILED') AND next_attempt_at IS NOT NULL;

-- Chống gửi trùng mẫu "một lần" cho cùng người nhận (IPN / webhook / job chạy lại — D10)
CREATE UNIQUE INDEX uk_notifications_email_dedupe ON notifications (user_id, dedupe_key)
    WHERE channel = 'EMAIL' AND dedupe_key IS NOT NULL;
