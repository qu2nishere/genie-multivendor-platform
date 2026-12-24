// Mở mọi trang và nhắn tin với backend THẬT (plan 2026-12-23 quét toàn diện K07, K08). Khác pages.spec.ts (dữ liệu mock): bắt
// thêm lời gọi API lỗi, và hai trình duyệt nói chuyện với nhau qua WebSocket.
// Chỉ chạy khi E2E_REAL_API=1, môi trường dựng theo scripts/dev/e2e-stack.md:
//   E2E_REAL_API=1 E2E_PORT=4330 E2E_API_URL=http://localhost:18080/api/v1 npx playwright test screens-real
import { expect, test, type APIRequestContext, type Browser, type Page } from '@playwright/test';

const REAL = process.env.E2E_REAL_API === '1';
const API = process.env.E2E_API_URL ?? 'http://localhost:8080/api/v1';
const PASSWORD = 'Genie@123';
const OWNER = 'mai.tran@gmail.com';
const ADMIN = 'yen.dh@genie.example';

test.skip(!REAL, 'Chỉ chạy khi E2E_REAL_API=1 (cần backend)');
test.describe.configure({ timeout: 240_000 });

const post = async <T>(
  request: APIRequestContext,
  path: string,
  body: unknown,
  token?: string,
): Promise<T> => {
  const res = await request.post(`${API}${path}`, {
    data: body,
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  expect(res.ok(), `${path}: ${res.status()}`).toBe(true);
  return ((await res.json()) as { data: T }).data;
};
/** Đăng nhập trên giao diện: ngoài cookie làm mới phiên, web còn cần cờ đăng nhập do chính màn này đặt. */
const signIn = async (page: Page, email: string) => {
  await page.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
  await page.goto('/auth/login', { waitUntil: 'networkidle' });
  await page.getByLabel('Email').fill(email);
  // Mỗi địa chỉ được đăng nhập 10 lần một phút; cả bộ chạy song song nên có thể phải đợi lượt.
  await expect(async () => {
    await page.getByLabel('Mật khẩu', { exact: true }).fill(PASSWORD);
    await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click({ timeout: 1000 });
    await page.waitForURL((u) => !u.pathname.startsWith('/auth'), { timeout: 8000 });
  }).toPass({ timeout: 120_000, intervals: [15_000] });
};

interface Watch {
  errors: string[];
  failed: string[];
}
function watch(page: Page): Watch {
  const w: Watch = { errors: [], failed: [] };
  page.on('pageerror', (e) => w.errors.push(e.message));
  page.on('response', (r) => {
    // Vừa tải trang chưa có token trong bộ nhớ: lời gọi đầu nhận 401 rồi web làm mới phiên và gọi lại (http.ts) — không phải lỗi.
    const beforeRefresh = r.status() === 401 && !r.request().headers().authorization;
    if (r.url().startsWith(API) && r.status() >= 400 && !beforeRefresh)
      w.failed.push(`${r.status()} ${r.request().method()} ${r.url().slice(API.length)}`);
  });
  return w;
}

async function visit(page: Page, w: Watch, url: string): Promise<string[]> {
  w.errors.length = 0;
  w.failed.length = 0;
  const bad: string[] = [];
  const res = await page.goto(url, { waitUntil: 'networkidle' });
  if (!res || res.status() >= 400) bad.push(`mở trang ${res?.status()}`);
  if (!url.startsWith('/auth') && page.url().includes('/auth/'))
    bad.push('bị đẩy về trang đăng nhập');
  if (await page.getByText('Không tìm thấy trang').count()) bad.push('không tìm thấy trang');
  const found = await page.evaluate(() => ({
    overflow: document.documentElement.scrollWidth - window.innerWidth,
    keys: document.body.innerText.match(/\b[a-z][a-z-]+(\.[a-z_0-9]+){2,}\b/g) ?? [],
    empty: document.body.innerText.trim().length < 80,
    broken: [...document.images]
      .filter((i) => i.complete && i.naturalWidth === 0 && i.checkVisibility())
      .map((i) => i.currentSrc),
  }));
  if (found.overflow > 0) bad.push(`tràn ngang ${found.overflow}px`);
  if (found.keys.length) bad.push(`lộ khóa ${found.keys.join(', ')}`);
  if (found.empty) bad.push('trang trắng');
  if (found.broken.length) bad.push(`ảnh hỏng ${found.broken.slice(0, 2).join(', ')}`);
  return [...bad, ...w.errors, ...w.failed].map((x) => `${url} → ${x}`);
}

const AREAS: Record<string, { as: string | null; urls: string[] }> = {
  'khách vãng lai': {
    as: null,
    urls: [
      '/',
      '/discover',
      '/flash-sale',
      '/search?q=tai%20nghe',
      '/c/dien-tu',
      '/shop/1',
      '/cart',
      '/become-seller',
      '/policies/help-center',
      '/policies/returns',
      '/auth/login',
      '/auth/register',
      '/auth/forgot',
    ],
  },
  'người mua': {
    as: OWNER,
    urls: [
      '/cart',
      '/chat',
      ...[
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
      ].map((s) => `/account/${s}`),
    ],
  },
  shop: {
    as: OWNER,
    urls: [
      '',
      '/orders',
      '/orders?tab=PREPARING',
      '/returns',
      '/products',
      '/products/new',
      '/catalog',
      '/wallet',
      '/kyc',
      '/promotions',
      '/flash-sales',
      '/chat',
      '/reviews',
      '/analytics',
      '/settings',
    ].map((s) => `/seller${s}`),
  },
  sàn: {
    as: ADMIN,
    urls: [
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
      '/product-moderation',
      '/users',
      '/vouchers',
      '/flash-sales',
      '/banners',
      '/notifications',
      '/staff',
      '/account',
    ].map((s) => `/admin${s}`),
  },
};

for (const [area, { as, urls }] of Object.entries(AREAS)) {
  test(`mọi trang của ${area} chạy với backend thật`, async ({ page }) => {
    if (page.viewportSize()!.width > 768) await page.setViewportSize({ width: 1280, height: 900 });
    if (as) await signIn(page, as);
    const w = watch(page);
    const bad: string[] = [];
    for (const url of urls) bad.push(...(await visit(page, w, url)));
    expect(bad).toEqual([]);
  });
}

test('tải lại thật nhanh và mở nhiều tab cùng lúc vẫn giữ phiên đăng nhập', async ({
  page,
  context,
}) => {
  await signIn(page, 'owner.shoe@genie.example');
  // Mỗi lần tải lại cắt ngang lời gọi làm mới phiên của lần trước.
  for (let i = 0; i < 6; i++) {
    await page.goto('/account/profile', { waitUntil: 'commit' });
    await page.waitForTimeout(120 + i * 60);
  }
  const tabs = await Promise.all([1, 2, 3].map(() => context.newPage()));
  await Promise.all(
    [page, ...tabs].map((p) => p.goto('/account/orders', { waitUntil: 'networkidle' })),
  );
  for (const p of [page, ...tabs]) expect(p.url()).not.toContain('/auth/');
});

test('khách và shop nhắn tin trên hai trình duyệt; mất mạng rồi có lại không mất, không lặp tin', async ({
  browser,
  request,
}, info) => {
  test.skip(info.project.name !== 'desktop-1440', 'Một khổ màn là đủ');
  const open = async (b: Browser, email: string) => {
    const context = await b.newContext({ baseURL: info.project.use.baseURL });
    const page = await context.newPage();
    await signIn(page, email);
    return { context, page };
  };
  const buyer = await open(browser, 'owner.shoe@genie.example');
  const shop = await open(browser, OWNER);
  // Dùng luôn token trang đang giữ để đọc lại tin qua API, khỏi đăng nhập thêm.
  let token = '';
  buyer.page.on('request', (r) => {
    token = r.headers().authorization?.replace('Bearer ', '') ?? token;
  });
  const box = (p: Page) => p.getByPlaceholder(/tin nhắn/i).last();
  const say = async (p: Page, text: string) => {
    await box(p).fill(text);
    await box(p).press('Enter');
  };
  const stamp = Date.now().toString(36);
  await buyer.page.goto('/chat?shop=1', { waitUntil: 'networkidle' });
  await say(buyer.page, `Chào shop ${stamp}`);
  await shop.page.goto('/seller/chat', { waitUntil: 'networkidle' });
  await shop.page.getByText(`Chào shop ${stamp}`).first().click();
  await say(shop.page, `Shop nghe đây ${stamp}`);
  // Không tải lại trang: tin tới qua WebSocket.
  await expect(buyer.page.getByText(`Shop nghe đây ${stamp}`).first()).toBeVisible();

  await buyer.context.setOffline(true);
  await say(buyer.page, `Lúc mất mạng ${stamp}`);
  await say(shop.page, `Bạn còn đó không ${stamp}`);
  await buyer.page.waitForTimeout(3000);
  await buyer.context.setOffline(false);
  await expect(buyer.page.getByText(`Bạn còn đó không ${stamp}`).first()).toBeVisible({
    timeout: 45_000,
  });
  const retry = buyer.page.getByRole('button', { name: /gửi lại|thử lại/i }).first();
  if (await retry.isVisible()) await retry.click();
  await expect
    .poll(
      async () => {
        const { id } = await post<{ id: number }>(
          request,
          '/me/conversations',
          { shop_id: 1 },
          token,
        );
        const res = await request.get(`${API}/me/conversations/${id}/messages?limit=20`, {
          headers: { Authorization: `Bearer ${token}` },
        });
        return (await res.text()).split(`Lúc mất mạng ${stamp}`).length - 1;
      },
      { timeout: 45_000 },
    )
    .toBe(1);
  await buyer.context.close();
  await shop.context.close();
});
