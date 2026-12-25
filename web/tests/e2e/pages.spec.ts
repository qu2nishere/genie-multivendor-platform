// Mở lần lượt mọi trang của Genie ở 360 và 1280 px (plan 2026-12-23 U08.03): không tràn ngang, không lỗi JavaScript, không lộ
// khóa dịch, nút và liên kết nào cũng có tên. Thêm trang mới thì thêm đường dẫn vào đây.
import { expect, test } from '@playwright/test';

const STORE = [
  '/',
  '/discover',
  '/flash-sale',
  '/search?q=a',
  '/search?q=khong-co-hang-nay',
  '/c/dien-tu',
  '/p/tai-nghe-bluetooth-chong-on-anc-pro-5-pin-40-gio-1',
  '/shop/1',
  '/campaign/sieu-sale-12-12',
  '/cart',
  '/checkout',
  '/chat',
  '/become-seller',
  '/policies/help-center',
  '/policies/returns',
  '/policies/commission-rates',
  '/orders/41',
  '/orders/33',
];
const ACCOUNT = [
  'profile',
  'address',
  'password',
  'logins',
  'devices',
  'orders',
  'wishlist',
  'following',
  'vouchers',
  'points',
  'notifications',
].map((s) => `/account/${s}`);
const AUTH = ['/auth/login', '/auth/register', '/auth/forgot', '/auth/staff-activation'];
const SELLER = [
  '',
  '/orders',
  '/orders?tab=PREPARING',
  '/returns',
  '/products',
  '/products/new',
  '/products/1/edit',
  '/catalog',
  '/wallet',
  '/kyc',
  '/promotions',
  '/flash-sales',
  '/chat',
  '/reviews',
  '/analytics',
  '/settings',
].map((s) => `/seller${s}`);
const ADMIN = [
  '',
  '/kyc',
  '/refunds',
  '/carrier-claims',
  '/reviews',
  '/withdrawals',
  '/cod-reconciliation',
  '/commission',
  '/ledger',
  '/bank-transactions',
  '/settlements',
  '/audit-logs',
  '/catalog',
  '/catalog/1/attributes',
  '/catalog/sub/11/products',
  '/product-moderation',
  '/users',
  '/vouchers',
  '/flash-sales',
  '/banners',
  '/notifications',
  '/staff',
  '/account',
].map((s) => `/admin${s}`);

/** Chữ dạng MA_GACH_DUOI được phép hiện, mỗi mục kèm lý do. */
const ALLOWED_CODES = new Set<string>([]);

test.describe.configure({ timeout: 45_000 });

for (const url of [...STORE, ...ACCOUNT, ...AUTH, ...SELLER, ...ADMIN]) {
  test(`trang ${url}`, async ({ page, context, baseURL }) => {
    if (page.viewportSize()!.width > 768) await page.setViewportSize({ width: 1280, height: 900 });
    if (!url.startsWith('/auth/'))
      await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
    await page.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
    const errors: string[] = [];
    page.on('pageerror', (e) => errors.push(e.message));
    page.on('console', (m) => {
      if (m.type() === 'error') errors.push(m.text());
    });

    const res = await page.goto(url, { waitUntil: 'networkidle' });
    expect(res!.status(), 'trang phải mở được').toBeLessThan(400);
    // Danh sách sai đường dẫn thì trang vẫn trả 200 nhưng chỉ có câu "Không tìm thấy trang"
    await expect(page.getByText('Không tìm thấy trang')).toHaveCount(0);

    const found = await page.evaluate(() => {
      const shown = (e: Element) => e.checkVisibility({ visibilityProperty: true });
      const name = (e: Element) =>
        [
          e.getAttribute('aria-label'),
          e.getAttribute('title'),
          ...(e.getAttribute('aria-labelledby') ?? '')
            .split(' ')
            .map((id) => id && document.getElementById(id)?.textContent),
          e.textContent,
          ...[...e.querySelectorAll('img[alt], [aria-label]')].map(
            (i) => i.getAttribute('alt') || i.getAttribute('aria-label'),
          ),
        ].some((x) => x?.trim());
      return {
        overflow: document.documentElement.scrollWidth - window.innerWidth,
        keys: document.body.innerText.match(/\b[a-z][a-z-]+(\.[a-z_0-9]+){2,}\b/g) ?? [],
        codes: document.body.innerText.match(/\b[A-Z][A-Z0-9]*(_[A-Z0-9]+)+\b/g) ?? [],
        unnamed: [...document.querySelectorAll('button, a[href]')]
          .filter((e) => shown(e) && !e.closest('[aria-hidden="true"]') && !name(e))
          .map((e) => e.outerHTML.slice(0, 160)),
      };
    });
    expect(found.overflow, 'tràn ngang').toBeLessThanOrEqual(0);
    expect(found.keys, 'lộ khóa dịch').toEqual([]);
    expect(
      found.codes.filter((c) => !ALLOWED_CODES.has(c)),
      'lộ mã kỹ thuật thay vì nhãn',
    ).toEqual([]);
    expect(found.unnamed, 'nút hoặc liên kết không có tên').toEqual([]);
    expect(errors, 'lỗi JavaScript').toEqual([]);
  });
}
