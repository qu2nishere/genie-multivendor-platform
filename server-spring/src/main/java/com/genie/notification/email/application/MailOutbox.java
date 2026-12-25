// Đọc / ghi outbox email trên bảng notifications (channel = EMAIL) bằng SQL (UC-NOT-03; plan 2026-12-06 C11 D1, D2, D5, D10)
package com.genie.notification.email.application;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Mọi câu lệnh của outbox ở một chỗ. "Claim" = đẩy {@code next_attempt_at} tới hạn thuê bằng một {@code UPDATE … RETURNING}
 * có điều kiện "đã đến hạn" — hai luồng (dispatcher sau commit, {@code EmailRetryJob}) không bao giờ cùng gửi một dòng
 * (N9): luồng thứ hai chờ khóa dòng rồi thấy {@code next_attempt_at} đã ở tương lai.
 */
@Component
class MailOutbox {

    /** Một dòng email đã được claim, sẵn sàng gửi. */
    record OutboxMail(long id, long userId, String templateKey, String recipientEmail, String locale,
                      String variablesJson, int retryCount) {
    }

    /** Người nhận đọc lúc xếp hàng. */
    record Recipient(String email, String name, String language) {
    }

    private static final String DUE = "channel = 'EMAIL' AND delivery_status IN ('PENDING', 'FAILED')"
            + " AND next_attempt_at IS NOT NULL AND next_attempt_at <= :now";

    private static final String RETURNING = " RETURNING id, user_id, template_key, recipient_email, locale,"
            + " CAST(metadata_json AS TEXT) AS variables, COALESCE(retry_count, 0) AS retry_count";

    private static final RowMapper<OutboxMail> MAIL = (rs, i) -> new OutboxMail(rs.getLong("id"), rs.getLong("user_id"),
            rs.getString("template_key"), rs.getString("recipient_email"), rs.getString("locale"),
            rs.getString("variables"), rs.getInt("retry_count"));

    private final NamedParameterJdbcTemplate jdbc;

    MailOutbox(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Email + tên lời chào + ngôn ngữ; rỗng khi tài khoản đã xóa / ẩn danh hóa hoặc không có email (D9). Đọc thẳng bảng
     * như read-model hộp thư — không gọi proxy {@code @Transactional} của module khác giữa transaction nghiệp vụ.
     */
    Optional<Recipient> recipient(long userId) {
        List<Recipient> rows = jdbc.query("""
                SELECT u.email,
                       COALESCE(NULLIF(cp.full_name, ''), NULLIF(ap.full_name, ''), split_part(u.email, '@', 1)) AS name,
                       COALESCE(NULLIF(cp.preferred_language, ''), 'vi') AS lang
                FROM users u
                LEFT JOIN customer_profiles cp ON cp.user_id = u.id
                LEFT JOIN admin_profiles ap ON ap.user_id = u.id
                WHERE u.id = :uid AND u.status NOT IN ('DELETED', 'ANONYMIZED')
                  AND u.email IS NOT NULL AND u.email <> '' AND u.email NOT LIKE '%@anonymized.local'""",
                new MapSqlParameterSource("uid", userId),
                (rs, i) -> new Recipient(rs.getString("email"), rs.getString("name"), rs.getString("lang")));
        return rows.stream().findFirst();
    }

    /** Chuyển thư còn chờ gửi (kể cả chờ gửi lại) của một người sang địa chỉ mới. */
    int redirectWaiting(long userId, String newEmail) {
        return jdbc.update("UPDATE notifications SET recipient_email = :email WHERE user_id = :uid AND channel = 'EMAIL'"
                + " AND delivery_status IN ('PENDING', 'FAILED') AND next_attempt_at IS NOT NULL",
                new MapSqlParameterSource("uid", userId).addValue("email", newEmail));
    }

    /** Có email cùng mẫu + đối tượng cho người này xếp từ {@code since} trở đi (chặn lặp mẫu không "một lần" — D10). */
    boolean queuedSince(long userId, String templateKey, String referenceType, String referenceId, OffsetDateTime since) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM notifications WHERE channel = 'EMAIL' AND user_id = :uid
                  AND template_key = :tpl AND reference_type IS NOT DISTINCT FROM :rtype
                  AND reference_id IS NOT DISTINCT FROM :rid AND created_at >= :since)""",
                new MapSqlParameterSource("uid", userId).addValue("tpl", templateKey).addValue("rtype", referenceType)
                        .addValue("rid", referenceId).addValue("since", ts(since)), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    /**
     * Ghi một dòng outbox. {@code status = PENDING} + {@code nextAttemptAt} = chờ gửi; {@code SENT / FAILED} +
     * {@code nextAttemptAt = null} = nhật ký của đường gửi ngay. Trùng khóa chống gửi trùng → rỗng (không lỗi).
     */
    Optional<Long> insert(long userId, String type, String templateKey, String title, String recipientEmail,
                          String locale, String variablesJson, String referenceType, String referenceId,
                          String dedupeKey, String status, int retryCount, OffsetDateTime sentAt,
                          OffsetDateTime nextAttemptAt, String lastError, OffsetDateTime now) {
        List<Long> ids = jdbc.queryForList("""
                INSERT INTO notifications (user_id, type, title, body, reference_id, reference_type, metadata_json,
                                           channel, delivery_status, retry_count, is_read, sent_at, created_at,
                                           template_key, recipient_email, locale, next_attempt_at, last_error, dedupe_key)
                VALUES (:uid, :type, :title, NULL, :rid, :rtype, CAST(:vars AS JSONB), 'EMAIL', :status, :retry, FALSE,
                        :sentAt, :now, :tpl, :email, :locale, :next, :err, :dedupe)
                ON CONFLICT DO NOTHING
                RETURNING id""",
                new MapSqlParameterSource("uid", userId).addValue("type", type).addValue("title", truncate(title, 255))
                        .addValue("rid", referenceId).addValue("rtype", referenceType).addValue("vars", variablesJson)
                        .addValue("status", status).addValue("retry", retryCount).addValue("sentAt", ts(sentAt))
                        .addValue("now", ts(now)).addValue("tpl", templateKey).addValue("email", recipientEmail)
                        .addValue("locale", locale).addValue("next", ts(nextAttemptAt))
                        .addValue("err", truncate(lastError, 500)).addValue("dedupe", dedupeKey), Long.class);
        return ids.stream().findFirst();
    }

    /** Claim một dòng cụ thể nếu đã đến hạn (dispatcher ngay sau commit). */
    Optional<OutboxMail> claim(long id, OffsetDateTime now, OffsetDateTime leaseUntil) {
        return jdbc.query("UPDATE notifications SET next_attempt_at = :lease WHERE id = :id AND " + DUE + RETURNING,
                new MapSqlParameterSource("id", id).addValue("now", ts(now)).addValue("lease", ts(leaseUntil)), MAIL)
                .stream().findFirst();
    }

    /** Claim tối đa {@code limit} dòng đến hạn, bỏ qua dòng đang bị luồng khác khóa ({@code SKIP LOCKED}). */
    List<OutboxMail> claimDue(OffsetDateTime now, OffsetDateTime leaseUntil, int limit) {
        return jdbc.query("UPDATE notifications SET next_attempt_at = :lease WHERE id IN (SELECT id FROM notifications"
                        + " WHERE " + DUE + " ORDER BY next_attempt_at, id LIMIT :n FOR UPDATE SKIP LOCKED)" + RETURNING,
                new MapSqlParameterSource("now", ts(now)).addValue("lease", ts(leaseUntil)).addValue("n", limit), MAIL);
    }

    void markSent(long id, OffsetDateTime now) {
        jdbc.update("UPDATE notifications SET delivery_status = 'SENT', sent_at = :now, next_attempt_at = NULL,"
                + " last_error = NULL WHERE id = :id", new MapSqlParameterSource("id", id).addValue("now", ts(now)));
    }

    /** Gửi lỗi: {@code retryCount} = tổng số lần lỗi; {@code nextAttemptAt = null} = hết lượt. */
    void markFailed(long id, int retryCount, String error, OffsetDateTime nextAttemptAt) {
        jdbc.update("UPDATE notifications SET delivery_status = 'FAILED', retry_count = :retry, last_error = :err,"
                        + " next_attempt_at = :next WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("retry", retryCount)
                        .addValue("err", truncate(error, 500)).addValue("next", ts(nextAttemptAt)));
    }

    private static Timestamp ts(OffsetDateTime t) {
        return t == null ? null : Timestamp.from(t.toInstant());
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
