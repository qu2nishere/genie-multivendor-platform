// Xác thực (API_SPEC §2). Mock khi USE_MOCK. Mọi lỗi là ApiError mã GNE-AUTH-* / GNE-RAT-4290,
// UI dịch qua shared/api/errors.ts (G09.13).
import { api, request } from '@/shared/api/http';
import { mockDelay, mockFail } from '@/shared/api/mock';
import { isMocked } from '@/shared/config/env';
import type { OtpPurpose } from '../domain/auth.rules';
import { MOCK_STAFF, type SessionUser } from '@/shared/auth/session';
import type {
  AuthSession,
  OtpChallenge,
  SocialProvider,
  SocialSignup,
  VerifyResult,
} from '../domain/auth.types';
import type { AuthTokensDto, OAuthResultDto, OtpChallengeDto, ResetTokenDto } from './auth.dto';
import { toChallenge, toSession } from './auth.mapper';
import {
  EXISTING_EMAILS,
  mockChallenge,
  mockActivateStaff,
  mockLogin,
  mockReset,
  mockStaffActivationOtp,
  mockResend,
  mockTokens,
  mockVerify,
} from './auth.mock';

const noAuth = { auth: false } as const;
/** Phân hệ AUTH nối API thật khi `PUBLIC_REAL_API` có `auth`. */
const USE_MOCK = isMocked('auth');

/** POST /auth/sessions — đăng nhập bằng mật khẩu. */
export async function login(email: string, password: string): Promise<AuthSession<SessionUser>> {
  if (USE_MOCK) {
    await mockDelay(350);
    return toSession(mockLogin(email, password), email);
  }
  return toSession(
    await api.post<AuthTokensDto>('/auth/sessions', { email, password }, noAuth),
    email,
  );
}

/** POST /auth/otp-challenges — OTP đăng nhập / quên mật khẩu / mở khóa tài khoản. */
export async function requestOtp(
  email: string,
  purpose: Exclude<OtpPurpose, 'REGISTER' | 'OAUTH_SIGNUP' | 'STAFF_ACTIVATION'>,
): Promise<OtpChallenge> {
  if (USE_MOCK) {
    await mockDelay(300);
    return toChallenge(mockChallenge(email, purpose));
  }
  return toChallenge(
    await api.post<OtpChallengeDto>('/auth/otp-challenges', { purpose, email }, noAuth),
  );
}

/** POST /auth/otp-challenges/{id}/resend — 429 GNE-RAT-4290 nếu chưa đủ 60 giây. */
export async function resendOtp(challengeId: string): Promise<OtpChallenge> {
  if (USE_MOCK) {
    await mockDelay(250);
    return toChallenge(mockResend(challengeId));
  }
  return toChallenge(
    await api.post<OtpChallengeDto>(
      `/auth/otp-challenges/${encodeURIComponent(challengeId)}/resend`,
      undefined,
      noAuth,
    ),
  );
}

/** POST /auth/otp-challenges/{id}/verify — phiên (đăng nhập / đăng ký / mở khóa) hoặc reset_token. */
export async function verifyOtp(
  challengeId: string,
  otp: string,
  email = '',
): Promise<VerifyResult<SessionUser>> {
  if (USE_MOCK) {
    await mockDelay(350);
    const r = mockVerify(challengeId, otp);
    return r.kind === 'reset'
      ? { kind: 'reset', resetToken: r.reset_token }
      : { kind: 'session', session: toSession(r.tokens, email) };
  }
  const data = await api.post<AuthTokensDto | ResetTokenDto>(
    `/auth/otp-challenges/${encodeURIComponent(challengeId)}/verify`,
    { otp },
    noAuth,
  );
  return 'reset_token' in data
    ? { kind: 'reset', resetToken: data.reset_token }
    : { kind: 'session', session: toSession(data, email) };
}

export interface RegisterPayload {
  name: string;
  email: string;
  phone: string;
  password: string;
}

/** POST /auth/registrations — 202 + OTP REGISTER; 409 GNE-AUTH-4091 khi email đã có tài khoản. */
export async function register(p: RegisterPayload): Promise<OtpChallenge> {
  if (USE_MOCK) {
    await mockDelay(400);
    if (EXISTING_EMAILS.includes(p.email.trim().toLowerCase())) {
      mockFail('GNE-AUTH-4091', { status: 409 });
    }
    return toChallenge(mockChallenge(p.email, 'REGISTER'));
  }
  return toChallenge(
    await api.post<OtpChallengeDto>(
      '/auth/registrations',
      {
        full_name: p.name.trim(),
        email: p.email.trim(),
        phone_number: p.phone.replace(/\s/g, ''),
        password: p.password,
        accept_terms: true,
      },
      noAuth,
    ),
  );
}

/** POST /auth/password-resets — đặt mật khẩu mới bằng reset_token. */
export async function resetPassword(resetToken: string, newPassword: string): Promise<void> {
  if (USE_MOCK) {
    await mockDelay(350);
    mockReset(newPassword);
    return;
  }
  await request('/auth/password-resets', {
    method: 'POST',
    body: { reset_token: resetToken, new_password: newPassword },
    auth: false,
  });
}

/**
 * POST /auth/staff-activations/otp-challenges (API_SPEC 2.11 bước 1) — nhân viên mở liên kết mời → OTP
 * `STAFF_ACTIVATION` gửi tới email được mời. 410 GNE-AUTH-4103: lời mời sai / hết hạn / đã dùng.
 */
export async function requestStaffActivationOtp(invitationToken: string): Promise<OtpChallenge> {
  if (USE_MOCK) {
    await mockDelay(400);
    return toChallenge(mockStaffActivationOtp(invitationToken));
  }
  return toChallenge(
    await api.post<OtpChallengeDto>(
      '/auth/staff-activations/otp-challenges',
      { invitation_token: invitationToken },
      noAuth,
    ),
  );
}

export interface StaffActivationPayload {
  invitationToken: string;
  challengeId: string;
  otp: string;
  password: string;
}

/**
 * POST /auth/staff-activations (API_SPEC 2.11 bước 2) — xác minh OTP + đặt mật khẩu → 201 $AuthTokens (đã đăng nhập).
 * Lỗi OTP như màn OTP chung (4101 / 4221 / 4222); 410 GNE-AUTH-4103 lời mời hết hạn.
 */
export async function activateStaff(p: StaffActivationPayload): Promise<AuthSession<SessionUser>> {
  if (USE_MOCK) {
    await mockDelay(450);
    const dto = mockActivateStaff(p.invitationToken, p.challengeId, p.otp);
    return { accessToken: dto.access_token, user: MOCK_STAFF };
  }
  return toSession(
    await api.post<AuthTokensDto>(
      '/auth/staff-activations',
      {
        invitation_token: p.invitationToken,
        challenge_id: p.challengeId,
        otp: p.otp,
        password: p.password,
      },
      noAuth,
    ),
  );
}

/**
 * Hoàn tất LIÊN KẾT Google vào tài khoản đang đăng nhập (POST /me/identities/{provider}, plan A14.04) — trang callback gọi
 * khi lần chuyển sang Google bắt đầu từ Tài khoản › Liên kết đăng nhập. Cần đăng nhập (access token tự làm mới).
 */
export async function linkIdentity(
  provider: SocialProvider,
  code: string,
  state: string,
): Promise<void> {
  await api.post(`/me/identities/${provider}`, { code, state });
}

/** DELETE /auth/sessions/current. */
export async function logout(): Promise<void> {
  if (USE_MOCK) {
    await mockDelay(150);
    return;
  }
  await api.delete('/auth/sessions/current', { redirectOnExpiry: false });
}

/**
 * Bắt đầu đăng nhập Google: địa chỉ backend (302 sang Google). Callback cố định `/auth/oauth-callback`
 * (trùng URI khai báo ở Google Cloud); trang quay về `next` do backend giữ trong state.
 */
export function oauthAuthorizeUrl(
  provider: SocialProvider,
  apiBase: string,
  next: string | null,
): string {
  const query = next ? `?next=${encodeURIComponent(next)}` : '';
  return `${apiBase}/auth/oauth/${provider}/authorize${query}`;
}

export type OAuthOutcome =
  | {
      result: 'LOGGED_IN' | 'LINKED' | 'CREATED';
      session: AuthSession<SessionUser>;
      next: string | null;
    }
  | { result: 'SIGNUP_REQUIRED'; signup: SocialSignup; next: string | null };

/**
 * POST /auth/oauth/{provider}/token — hoàn tất ở trang callback. Zalo chưa có tài khoản → `SIGNUP_REQUIRED` (chưa đăng
 * nhập): trang callback hỏi email rồi gọi {@link socialSignup}.
 */
export async function completeOAuth(
  provider: SocialProvider,
  code: string,
  state: string,
): Promise<OAuthOutcome> {
  if (USE_MOCK) {
    await mockDelay(500);
    if (provider === 'zalo') {
      return {
        result: 'SIGNUP_REQUIRED',
        signup: { provider, token: 'mock-signup', name: 'Trần Thị Mai', expiresIn: 900 },
        next: null,
      };
    }
    return { result: 'LOGGED_IN', session: toSession(mockTokens()), next: null };
  }
  const r = await api.post<OAuthResultDto>(
    `/auth/oauth/${provider}/token`,
    { code, state },
    noAuth,
  );
  if (r.result === 'SIGNUP_REQUIRED' || !r.tokens) {
    const s = r.signup;
    return {
      result: 'SIGNUP_REQUIRED',
      signup: {
        provider,
        token: s?.token ?? '',
        name: s?.name ?? null,
        expiresIn: s?.expires_in ?? 0,
      },
      next: r.next ?? null,
    };
  }
  return { result: r.result, session: toSession(r.tokens), next: r.next ?? null };
}

/**
 * POST /auth/oauth/{provider}/signup — đăng ký bằng Zalo: nhập email → 202 + OTP `OAUTH_SIGNUP` (xác minh ở màn OTP
 * dùng chung → 201 phiên). Email đã có tài khoản → 409 GNE-AUTH-4091 (`details.next_step = LINK_FROM_ACCOUNT`);
 * phiên đăng ký hết hạn → 400 GNE-AUTH-4001.
 */
export async function socialSignup(
  provider: SocialProvider,
  token: string,
  email: string,
): Promise<OtpChallenge> {
  if (USE_MOCK) {
    await mockDelay(400);
    if (EXISTING_EMAILS.includes(email.trim().toLowerCase())) {
      mockFail('GNE-AUTH-4091', { status: 409, details: { next_step: 'LINK_FROM_ACCOUNT' } });
    }
    return toChallenge(mockChallenge(email, 'OAUTH_SIGNUP'));
  }
  return toChallenge(
    await api.post<OtpChallengeDto>(
      `/auth/oauth/${provider}/signup`,
      { signup_token: token, email: email.trim() },
      noAuth,
    ),
  );
}
