package com.genie.auth.profile.application;

import com.genie.auth.otp.application.IssuedOtp;
import com.genie.auth.otp.application.OtpChallengeService;
import com.genie.auth.otp.application.OtpPurpose;
import com.genie.auth.profile.domain.User;
import com.genie.auth.profile.domain.UserRepository;
import com.genie.auth.profile.event.EmailChangedEvent;
import com.genie.auth.token.application.SessionService;
import com.genie.auth.token.domain.RevokeReason;
import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đổi email đăng nhập (UC-AUTH-08, API_SPEC 3.2): mã xác nhận gửi tới email MỚI để chắc người dùng sở hữu địa chỉ đó.
 * <ul>
 *   <li>Tài khoản chỉ có Google / Zalo phải đặt mật khẩu trước, vì đổi xong có thể không còn đường nào khác để vào;</li>
 *   <li>tài khoản nội bộ không tự đổi: email do quản trị viên cấp và bị giới hạn tên miền (UC-ADM-01);</li>
 *   <li>liên kết Google giữ nguyên vì nhận diện bằng {@code sub}, không bằng email.</li>
 * </ul>
 */
@Service
public class EmailChangeService {

    private final UserRepository users;
    private final OtpChallengeService otps;
    private final SessionService sessions;
    private final AuditLogger audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public EmailChangeService(UserRepository users, OtpChallengeService otps, SessionService sessions,
                              AuditLogger audit, ApplicationEventPublisher events, Clock clock) {
        this.users = users;
        this.otps = otps;
        this.sessions = sessions;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    /** Bước 1: kiểm email mới rồi gửi mã. */
    @Transactional(readOnly = true)
    public IssuedOtp request(long userId, String rawEmail) {
        User user = users.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        String email = User.normalizeEmail(rawEmail);
        requireChangeable(user, email);
        return otps.issue(OtpPurpose.EMAIL_CHANGE, email, userId, Map.of());
    }

    /** Bước 2: đúng mã thì đổi. Trả về email mới. */
    @Transactional
    public String confirm(AuthUser me, String challengeId, String code, ClientInfo client) {
        String email = otps.verifyForUser(challengeId, code, OtpPurpose.EMAIL_CHANGE, me.id()).email();
        User user = users.findByIdForUpdate(me.id()).filter(User::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        requireChangeable(user, email);
        String oldEmail = user.getEmail();
        OffsetDateTime now = OffsetDateTime.now(clock);
        user.changeEmail(email, now);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {   // người khác vừa xác nhận cùng email (uk_users_email_lower)
            throw new BusinessException(ErrorCode.NEW_EMAIL_TAKEN);
        }
        otps.discardAllOf(oldEmail);   // mã đăng nhập / đặt lại mật khẩu đã gửi tới hộp thư cũ hết tác dụng
        if (me.sessionId() != null) {
            sessions.revokeOtherSessions(user.getId(), me.sessionId(), RevokeReason.EMAIL_CHANGED, client);
        }
        audit.record(AuditAction.EMAIL_CHANGED, user.getId(), null,
                Map.of("from", OtpChallengeService.mask(oldEmail), "to", OtpChallengeService.mask(email)), client, true);
        events.publishEvent(EmailChangedEvent.of(user.getId(), oldEmail, email, now, client));
        return email;
    }

    private void requireChangeable(User user, String email) {
        if (user.isInternal()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Email của tài khoản nội bộ do quản trị viên quản lý.");
        }
        if (email.equals(user.getEmail())) {
            throw new BusinessException(ErrorCode.EMAIL_UNCHANGED);
        }
        if (!user.hasPassword()) {
            throw new BusinessException(ErrorCode.PASSWORD_SETUP_REQUIRED);
        }
        if (users.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.NEW_EMAIL_TAKEN);
        }
    }
}
