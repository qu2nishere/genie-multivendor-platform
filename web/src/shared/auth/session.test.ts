import { afterEach, describe, expect, it, vi } from 'vitest';
import { PERMISSIONS } from './permissions';
import {
  clearSession,
  expireSession,
  FORCED_LOGOUT_KEY,
  isAuthPath,
  isProtectedPath,
  MOCK_USER,
  parseJwtExpMs,
  sessionUserFromMe,
  setSession,
  type MeDto,
} from './session';

const base: MeDto = {
  id: 20411,
  role: 'CUSTOMER',
  full_name: 'Trần Thị Mai',
  avatar_url: null,
  email: 'mai.tran@gmail.com',
  login_methods: { password: true, google: false, zalo: false },
  shop: null,
  counters: {
    cart_items: 0,
    unread_notifications: 0,
    unread_chats: 0,
    available_vouchers: 0,
    following_shops: 0,
  },
};

describe('sessionUserFromMe (GET /me → SessionUser)', () => {
  it('người mua: email, có mật khẩu, không shop', () => {
    const u = sessionUserFromMe(base);
    expect(u).toMatchObject({ id: 20411, name: 'Trần Thị Mai', email: 'mai.tran@gmail.com' });
    expect(u.roles).toEqual(['CUSTOMER']);
    expect(u.has_password).toBe(true);
    expect(u.shop_id).toBeUndefined();
    expect(u.permissions).toEqual([]);
  });

  it('chủ shop vừa là người bán vừa là người mua, lấy shop + KYC', () => {
    const u = sessionUserFromMe({
      ...base,
      role: 'VENDOR',
      login_methods: { password: false, google: true },
      shop: { id: 15, name: 'TechZone Official', logo_url: null, kyc_status: 'MANUAL_REVIEW' },
    });
    expect(u.roles).toEqual(['CUSTOMER', 'VENDOR']);
    expect(u).toMatchObject({ shop_id: 15, shop_name: 'TechZone Official', kyc_status: 'PENDING' });
    expect(u.has_password).toBe(false);
  });

  it('Admin có đủ quyền, nhân viên chờ module admin', () => {
    expect(sessionUserFromMe({ ...base, role: 'ADMIN' }).permissions).toEqual([...PERMISSIONS]);
    expect(sessionUserFromMe({ ...base, role: 'STAFF' }).permissions).toEqual([]);
  });
});

describe('session expiry redirect', () => {
  afterEach(() => {
    clearSession();
    vi.unstubAllGlobals();
  });

  function stubBrowser(pathname: string, search = '') {
    const assign = vi.fn();
    const store = new Map<string, string>();
    const doc = { cookie: 'genie_logged_in=1' };
    vi.stubGlobal('document', doc);
    vi.stubGlobal('window', { location: { pathname, search, assign } });
    vi.stubGlobal('sessionStorage', {
      setItem: (k: string, v: string) => store.set(k, v),
      getItem: (k: string) => store.get(k) ?? null,
      removeItem: (k: string) => store.delete(k),
    });
    return { assign, store, doc };
  }

  it('expireSession trên trang bất kỳ (/p/... hay /seller) → xóa cookie, lưu lý do và đẩy về /auth/login?next=', () => {
    const { assign, store, doc } = stubBrowser('/seller/orders', '?tab=pending');
    setSession('tok', MOCK_USER);
    expireSession();
    expect(doc.cookie).toContain('max-age=0');
    expect(store.get(FORCED_LOGOUT_KEY)).toBe('SESSION_EXPIRED');
    expect(assign).toHaveBeenCalledWith('/auth/login?next=%2Fseller%2Forders%3Ftab%3Dpending');
  });

  it('expireSession trên trang chủ (/) → chuyển tới /auth/login không cần ?next=/', () => {
    const { assign } = stubBrowser('/');
    setSession('tok', MOCK_USER);
    expireSession();
    expect(assign).toHaveBeenCalledWith('/auth/login');
  });

  it('expireSession khi đang ở /auth/* → không chuyển hướng vòng lặp', () => {
    const { assign, store } = stubBrowser('/auth/login', '?next=%2Fseller');
    setSession('tok', MOCK_USER);
    expireSession();
    expect(assign).not.toHaveBeenCalled();
    expect(store.has(FORCED_LOGOUT_KEY)).toBe(false);
  });

  it('isAuthPath & isProtectedPath phân loại đúng đường dẫn', () => {
    expect(isAuthPath('/auth/login')).toBe(true);
    expect(isAuthPath('/auth/register')).toBe(true);
    expect(isAuthPath('/seller')).toBe(false);
    expect(isProtectedPath('/seller/orders')).toBe(true);
    expect(isProtectedPath('/checkout')).toBe(true);
    expect(isProtectedPath('/checkout/result')).toBe(false);
    expect(isProtectedPath('/p/ao-1')).toBe(false);
  });

  it('parseJwtExpMs đọc đúng claim exp và trả null với token thường', () => {
    const header = btoa(JSON.stringify({ alg: 'HS256' }));
    const payload = btoa(JSON.stringify({ sub: '1', exp: 1_800_000_000 }));
    expect(parseJwtExpMs(`${header}.${payload}.sig`)).toBe(1_800_000_000_000);
    expect(parseJwtExpMs('mock-access-token')).toBeNull();
    expect(parseJwtExpMs(null)).toBeNull();
  });
});
