package com.genie.auth.profile.api;

import com.genie.auth.otp.api.OtpChallengeResponse;
import com.genie.auth.profile.application.EmailChangeService;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Đổi email đăng nhập (API_SPEC 3.2, UC-AUTH-08): gửi mã tới email mới rồi xác nhận. */
@RestController
@RequestMapping("/api/v1/me/email-change-requests")
public class MeEmailChangeController {

    private final EmailChangeService emails;
    private final ApiResponseFactory responses;

    public MeEmailChangeController(EmailChangeService emails, ApiResponseFactory responses) {
        this.emails = emails;
        this.responses = responses;
    }

    public record EmailChangeRequest(@NotBlank @Email @Size(max = 255) String newEmail) {
    }

    public record ConfirmRequest(@NotBlank @Size(max = 10) String otp) {
    }

    public record EmailChangedResponse(String email, boolean emailVerified) {
    }

    @Operation(summary = "UC-AUTH-08 — Xin đổi email đăng nhập: gửi mã tới email mới")
    @PostMapping
    public ResponseEntity<ApiResponse<OtpChallengeResponse>> request(@CurrentUser AuthUser me,
                                                                     @Valid @RequestBody EmailChangeRequest body) {
        return responses.accepted(OtpChallengeResponse.from(emails.request(me.id(), body.newEmail())));
    }

    @Operation(summary = "UC-AUTH-08 — Xác nhận mã và đổi email; các phiên khác bị đăng xuất")
    @PostMapping("/{challengeId}/confirm")
    public ResponseEntity<ApiResponse<EmailChangedResponse>> confirm(@CurrentUser AuthUser me,
                                                                     @PathVariable String challengeId,
                                                                     @Valid @RequestBody ConfirmRequest body,
                                                                     ClientInfo client) {
        return responses.ok(new EmailChangedResponse(emails.confirm(me, challengeId, body.otp(), client), true));
    }
}
