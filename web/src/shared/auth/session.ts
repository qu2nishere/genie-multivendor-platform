// Phiên đăng nhập (plan G05.07; TS 5.3, 9; LUU_TRU_DU_LIEU 6.4).
// - Access token CHỈ nằm trong biến bộ nhớ; tải lại trang → POST /auth/sessions/refresh
//   (trình duyệt tự gửi cookie HttpOnly genie_rt).
// - Cookie thường `genie_logged_in=1` chỉ là gợi ý cho middleware chuyển hướng (UX), không phải bằng chứng.
// - Chế độ mock (D3): refresh trả người dùng mẫu khi cờ cookie đang bật.
// - API thật: sau đăng nhập / làm mới, gọi GET /me để dựng SessionUser đầy đủ — email, vai trò theo cấp bậc, shop,
//   có mật khẩu chưa (plan AUTH D18, A15.01–A15.02). /me lỗi → giữ thông tin tối thiểu của $AuthTokens.
import { atom } from 'nanostores';
import { env, isMocked } from '@/shared/config/env';
import { clearUserData } from '@/shared/lib/storage';
import { PERMISSIONS, TITLE_PRESETS, type PermissionCode, type Role } from './permissions';

export const LOGGED_IN_COOKIE = 'genie_logged_in';
/** Khóa sessionStorage lưu lý do bị đăng xuất để /auth/login hiện thông báo. */
export const FORCED_LOGOUT_KEY = 'genie.forced_logout';

/** Đường dẫn thuộc luồng xác thực — không chuyển hướng vòng lặp sang /auth/login. */
export function isAuthPath(pathname: string): boolean {
  return pathname === '/auth' || pathname.startsWith('/auth/');
}

/** Trang bắt buộc phải có phiên đăng nhập (đồng bộ với middleware.ts). */
export const PROTECTED_PATHS = [
  '/seller',
  '/admin',
  '/checkout',
  '/orders',
  '/account',
  '/chat',
] as const;

export function isProtectedPath(pathname: string): boolean {
  return (
    PROTECTED_PATHS.some((p) => pathname === p || pathname.startsWith(`${p}/`)) &&
    // Trang kết quả thanh toán chỉ hiển thị theo status, cổng trả về có thể chưa còn phiên
    !pathname.startsWith('/checkout/result')
  );
}

export type KycStatus =
  'NOT_SUBMITTED' | 'PENDING' | 'SUPPLEMENT_REQUESTED' | 'REJECTED' | 'VERIFIED';

export interface SessionUser {
  id: number;
  name: string;
  email: string;
  phone?: string;
  avatar_url?: string | null;
  roles: Role[];
  /** Mã quyền của STAFF / ADMIN (trống với người mua / người bán). */
  permissions: PermissionCode[];
  shop_id?: number;
  shop_name?: string;
  kyc_status?: KycStatus;
  has_password?: boolean;
}

export type Session =
  { status: 'unknown' } | { status: 'guest' } | { status: 'authenticated'; user: SessionUser };

export const $session = atom<Session>({ status: 'unknown' });

let accessToken: string | null = null;
let accessTokenExpMs: number | null = null;
let expiryTimer: ReturnType<typeof setTimeout> | null = null;
let redirectingToLogin = false;
let monitorStarted = false;

export const getAccessToken = (): string | null => accessToken;
export const isRedirectingToLogin = (): boolean => redirectingToLogin;

const MAX_TIMEOUT_MS = 2_147_483_647;

/** Đọc thời điểm hết hạn (ms) từ claim `exp` của JWT; trả `null` nếu không phải JWT hợp lệ. */
export function parseJwtExpMs(token: string | null): number | null {
  if (!token) return null;
  const parts = token.split('.');
  if (parts.length !== 3 || !parts[1]) return null;
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const payload = JSON.parse(atob(padded)) as { exp?: unknown };
    return typeof payload.exp === 'number' && Number.isFinite(payload.exp)
      ? payload.exp * 1000
      : null;
  } catch {
    return null;
  }
}

function currentPathname(): string {
  return typeof window === 'undefined' ? '/' : window.location.pathname;
}

function clearExpiryTimer(): void {
  if (expiryTimer !== null) {
    clearTimeout(expiryTimer);
    expiryTimer = null;
  }
}

function scheduleExpiryCheck(): void {
  clearExpiryTimer();
  if (typeof window === 'undefined' || isMocked('auth') || accessTokenExpMs === null) return;
  const delay = Math.min(MAX_TIMEOUT_MS, Math.max(1_000, accessTokenExpMs - Date.now() + 2_000));
  expiryTimer = setTimeout(() => {
    expiryTimer = null;
    if ($session.get().status !== 'authenticated') return;
    if (typeof document !== 'undefined' && document.visibilityState === 'hidden') return;
    if (!hasLoggedInHint()) {
      expireSession();
      return;
    }
    void refreshAccessToken();
  }, delay);
}

/** Trình duyệt đang hoặc vừa có phiên đăng nhập (khác với khách vãng lai chưa từng đăng nhập). */
export function hasActiveSession(): boolean {
  return $session.get().status === 'authenticated' || accessToken !== null || hasLoggedInHint();
}

function setLoggedInCookie(on: boolean): void {
  if (typeof document === 'undefined') return;
  document.cookie = on
    ? `${LOGGED_IN_COOKIE}=1; path=/; max-age=${7 * 24 * 3600}; SameSite=Lax`
    : `${LOGGED_IN_COOKIE}=; path=/; max-age=0; SameSite=Lax`;
}

export function hasLoggedInHint(): boolean {
  return (
    typeof document !== 'undefined' &&
    document.cookie.split('; ').some((c) => c === `${LOGGED_IN_COOKIE}=1`)
  );
}

/** Gọi sau đăng nhập / làm mới thành công. */
export function setSession(token: string, user: SessionUser): void {
  accessToken = token;
  accessTokenExpMs = parseJwtExpMs(token);
  redirectingToLogin = false;
  setLoggedInCookie(true);
  $session.set({ status: 'authenticated', user });
  scheduleExpiryCheck();
}

/** Đăng xuất phía client: xóa token, cờ cookie, dữ liệu người dùng trong storage (6.6). */
export function clearSession(): void {
  clearExpiryTimer();
  accessToken = null;
  accessTokenExpMs = null;
  setLoggedInCookie(false);
  clearUserData();
  $session.set({ status: 'guest' });
}

/**
 * Hết phiên đăng nhập trên trình duyệt: xóa phiên (kể cả cookie `genie_logged_in` để tránh vòng lặp ở `/auth/login`),
 * lưu lý do để trang đăng nhập hiển thị thông báo, rồi chuyển về `/auth/login?next=<trang hiện tại>` trên mọi trang
 * ngoài `/auth/*`.
 */
export function expireSession(): void {
  clearSession();
  if (typeof window === 'undefined') return;
  if (redirectingToLogin) return;
  const { pathname, search } = window.location;
  if (isAuthPath(pathname)) return;
  redirectingToLogin = true;
  try {
    sessionStorage.setItem(FORCED_LOGOUT_KEY, 'SESSION_EXPIRED');
  } catch {
    // sessionStorage bị chặn — vẫn chuyển về trang đăng nhập
  }
  const next = pathname + search;
  const target =
    next && next !== '/' ? `/auth/login?next=${encodeURIComponent(next)}` : '/auth/login';
  window.location.assign(target);
}

/**
 * Theo dõi hết phiên trên trình duyệt (gọi một lần từ Providers):
 * - Khi quay lại tab (`visibilitychange`) hoặc khôi phục từ bfcache (`pageshow`): kiểm tra cookie phiên và hạn JWT.
 */
export function startSessionMonitor(): void {
  if (monitorStarted || typeof window === 'undefined' || typeof document === 'undefined') return;
  monitorStarted = true;
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState !== 'visible') return;
    if ($session.get().status !== 'authenticated' && accessToken === null) return;
    if (!hasLoggedInHint()) {
      expireSession();
      return;
    }
    if (!isMocked('auth') && accessTokenExpMs !== null && Date.now() >= accessTokenExpMs) {
      void refreshAccessToken();
    }
  });
  window.addEventListener('pageshow', (event) => {
    redirectingToLogin = false;
    if (!event.persisted) return;
    const path = currentPathname();
    if (
      ($session.get().status === 'authenticated' ||
        accessToken !== null ||
        isProtectedPath(path)) &&
      !hasLoggedInHint()
    ) {
      expireSession();
      return;
    }
    if (!isMocked('auth') && accessTokenExpMs !== null && Date.now() >= accessTokenExpMs) {
      void refreshAccessToken();
    }
  });
}

/** Người mua + chủ shop mẫu khi chạy mock (prototype storefront/data.jsx USER). */
export const MOCK_USER: SessionUser = {
  id: 20411,
  name: 'Trần Thị Mai',
  email: 'mai.tran@gmail.com',
  phone: '0901234567',
  avatar_url: null,
  roles: ['CUSTOMER', 'VENDOR'],
  permissions: [],
  shop_id: 1,
  shop_name: 'TechZone Official',
  kyc_status: 'VERIFIED',
  has_password: false,
};

/** Admin mẫu đủ 13 quyền cho /admin (prototype admin/data.jsx CURRENT_USER; plan G12.05). */
export const MOCK_STAFF: SessionUser = {
  id: 1,
  name: 'Đặng Hải Yến',
  email: 'yen.dh@genie.example',
  avatar_url: null,
  roles: ['ADMIN'],
  permissions: [...PERMISSIONS],
  has_password: true,
};

/** Nhân viên mẫu theo chức danh (trùng danh sách Phân quyền nhân viên của mock Admin). */
const MOCK_STAFF_BY_TITLE = {
  MODERATOR: { id: 7, name: 'Ngô Tấn Phát', email: 'phat.nt@genie.example' },
  FINANCE_OFFICER: { id: 8, name: 'Trịnh Mỹ Linh', email: 'linh.tm@genie.example' },
  CS_SPECIALIST: { id: 10, name: 'Hồ Thanh Trúc', email: 'truc.ht@genie.example' },
} as const;
type MockStaffTitle = keyof typeof MOCK_STAFF_BY_TITLE;

/**
 * Mock: đăng nhập /admin bằng nhân viên có chức danh (sessionStorage `genie.mock.staff_title`).
 * Chỉ dùng cho e2e kiểm phân quyền (G13.16) — không có nút đổi vai trên giao diện (D5).
 */
export const MOCK_STAFF_TITLE_KEY = 'genie.mock.staff_title';

function mockStaff(): SessionUser {
  let title: string | null = null;
  try {
    title = sessionStorage.getItem(MOCK_STAFF_TITLE_KEY);
  } catch {
    // trình duyệt chặn storage → dùng Admin mẫu
  }
  if (!title || !(title in MOCK_STAFF_BY_TITLE)) return MOCK_STAFF;
  const p = MOCK_STAFF_BY_TITLE[title as MockStaffTitle];
  return {
    ...p,
    avatar_url: null,
    roles: ['STAFF'],
    permissions: [...TITLE_PRESETS[title as MockStaffTitle]],
    has_password: true,
  };
}

/** Mock: tài khoản nhân viên tách khỏi tài khoản người mua, chọn theo bề mặt đang mở. */
export const mockUserFor = (pathname: string): SessionUser =>
  pathname.startsWith('/admin') ? mockStaff() : MOCK_USER;

let refreshing: Promise<boolean> | null = null;

/** $AuthTokens (API_SPEC 1) — backend trả kèm `user` tối thiểu cả khi làm mới. */
interface RefreshResponse {
  data: {
    access_token: string;
    user: { id: number; role: Role; full_name: string; avatar_url: string | null };
  };
}

/** `user` của $AuthTokens → SessionUser (email, quyền chi tiết nạp sau từ /me khi có). */
const fromAuthUser = (u: RefreshResponse['data']['user']): SessionUser => ({
  id: u.id,
  name: u.full_name,
  email: '',
  avatar_url: u.avatar_url,
  roles: [u.role],
  permissions: [],
});

/** `GET /me` (API_SPEC 3.1). */
export interface MeDto {
  id: number;
  role: Role;
  full_name: string;
  avatar_url: string | null;
  email: string;
  login_methods: { password: boolean; google: boolean; zalo?: boolean };
  shop: { id: number; name: string; logo_url: string | null; kyc_status: string } | null;
  counters: {
    cart_items: number;
    unread_notifications: number;
    unread_chats: number;
    available_vouchers: number;
    following_shops: number;
  };
}

/** Trạng thái KYC của backend → các trạng thái web hiển thị (AI_PROCESSING, MANUAL_REVIEW = đang xét). */
function toKycStatus(s: string | undefined): KycStatus | undefined {
  switch (s) {
    case 'NOT_SUBMITTED':
    case 'PENDING':
    case 'SUPPLEMENT_REQUESTED':
    case 'REJECTED':
    case 'VERIFIED':
      return s;
    case 'AI_PROCESSING':
    case 'MANUAL_REVIEW':
      return 'PENDING';
    default:
      return undefined;
  }
}

/**
 * `GET /me` → SessionUser. Vai trò theo cấp bậc (RoleHierarchy backend): VENDOR cũng là CUSTOMER (chủ shop vẫn mua
 * hàng). Quyền chi tiết của STAFF chờ `GET /admin/me/permissions` (module admin); tạm thời ADMIN = đủ 13 quyền.
 */
export function sessionUserFromMe(me: MeDto): SessionUser {
  const roles: Role[] = me.role === 'VENDOR' ? ['CUSTOMER', 'VENDOR'] : [me.role];
  const kyc = toKycStatus(me.shop?.kyc_status);
  return {
    id: me.id,
    name: me.full_name,
    email: me.email,
    avatar_url: me.avatar_url,
    roles,
    permissions: me.role === 'ADMIN' ? [...PERMISSIONS] : [],
    ...(me.shop ? { shop_id: me.shop.id, shop_name: me.shop.name } : {}),
    ...(kyc ? { kyc_status: kyc } : {}),
    has_password: me.login_methods.password,
  };
}

/** Gọi `GET /me` bằng access token vừa nhận; lỗi / không có mạng → null. */
async function fetchMe(token: string): Promise<MeDto | null> {
  try {
    const res = await fetch(`${env.PUBLIC_API_URL}/me`, {
      headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      credentials: 'include',
    });
    if (!res.ok) return null;
    const body = (await res.json()) as { data?: MeDto };
    return body.data ?? null;
  } catch {
    return null;
  }
}

/**
 * Bổ sung SessionUser tối thiểu (từ $AuthTokens) bằng `GET /me` — dùng ngay sau đăng nhập (plan AUTH A15.01).
 * Mock: giữ nguyên người dùng mẫu.
 */
export async function loadSessionUser(token: string, fallback: SessionUser): Promise<SessionUser> {
  if (isMocked('auth')) return fallback;
  const me = await fetchMe(token);
  return me ? sessionUserFromMe(me) : fallback;
}

export interface RefreshOptions {
  /** Mặc định true: nếu phiên đã hết hạn (401/403) thì chuyển hướng sang `/auth/login?next=...`. */
  redirectOnExpiry?: boolean;
}

/**
 * Làm mới access token MỘT lần (các lời gọi đồng thời dùng chung một promise).
 * Trả true nếu có phiên mới.
 */
export function refreshAccessToken(options: RefreshOptions = {}): Promise<boolean> {
  if (refreshing) return refreshing;
  const redirectOnExpiry = options.redirectOnExpiry ?? true;
  const hadSession = hasActiveSession();
  refreshing = (async () => {
    try {
      if (isMocked('auth')) {
        if (!hasLoggedInHint()) {
          if (redirectOnExpiry && (hadSession || isProtectedPath(currentPathname()))) {
            expireSession();
          } else {
            $session.set({ status: 'guest' });
          }
          return false;
        }
        setSession('mock-access-token', mockUserFor(window.location.pathname));
        return true;
      }
      const res = await fetch(`${env.PUBLIC_API_URL}/auth/sessions/refresh`, {
        method: 'POST',
        credentials: 'include',
        headers: { Accept: 'application/json' },
      });
      if (!res.ok) {
        const expired = res.status === 401 || res.status === 403;
        if (expired && redirectOnExpiry && (hadSession || isProtectedPath(currentPathname()))) {
          expireSession();
        } else {
          clearSession();
        }
        return false;
      }
      const body = (await res.json()) as RefreshResponse;
      const token = body.data.access_token;
      setSession(token, await loadSessionUser(token, fromAuthUser(body.data.user)));
      return true;
    } catch {
      $session.set({ status: 'guest' });
      return false;
    } finally {
      refreshing = null;
    }
  })();
  return refreshing;
}

/** Khởi động phiên khi island đầu tiên chạy: có cờ đăng nhập thì thử refresh, không thì là khách. */
export function bootstrapSession(): Promise<boolean> {
  const s = $session.get();
  if (s.status !== 'unknown') return Promise.resolve(s.status === 'authenticated');
  if (!hasLoggedInHint()) {
    $session.set({ status: 'guest' });
    return Promise.resolve(false);
  }
  return refreshAccessToken();
}

/**
 * Tài khoản nội bộ (STAFF / ADMIN) — chỉ xem storefront, không mua hàng (plan B1 D16 hướng B; server chặn giỏ hàng /
 * đặt hàng bằng 403 GNE-ORD-4031). Mua sắm bằng tài khoản khách hàng cá nhân.
 */
export function isInternalUser(user: Pick<SessionUser, 'roles'> | null | undefined): boolean {
  return !!user && (user.roles.includes('ADMIN') || user.roles.includes('STAFF'));
}

/** Trang chỉ dành cho người mua — tài khoản nội bộ mở sẽ được đưa về trang chủ. */
export const BUYER_ONLY_PATHS = ['/cart', '/checkout', '/orders', '/account'] as const;

export function isBuyerOnlyPath(path: string): boolean {
  return BUYER_ONLY_PATHS.some((p) => path === p || path.startsWith(`${p}/`));
}

export const currentUser = (): SessionUser | null => {
  const s = $session.get();
  return s.status === 'authenticated' ? s.user : null;
};
