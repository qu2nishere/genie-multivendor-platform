// E2E policy giảm giá, phí ship và mức thanh toán tối thiểu với backend THẬT (plan 2026-12-22 P10.02).
// Chỉ chạy khi E2E_REAL_API=1: backend profile local đã nạp seed (PAYMENT_MODE=stub, GHN_MODE=stub), Mailpit, web nối API
// thật ở auth, cart, checkout, seller. Cổng khác mặc định thì đặt E2E_API_URL, E2E_MAILPIT_URL.
import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

const REAL = process.env.E2E_REAL_API === '1';
const API = process.env.E2E_API_URL ?? 'http://localhost:8080/api/v1';
const MAILPIT = process.env.E2E_MAILPIT_URL ?? 'http://localhost:8025';
const PASSWORD = 'Genie@123';

test.skip(!REAL, 'Chỉ chạy khi E2E_REAL_API=1 (cần backend + Mailpit)');
test.describe.configure({ timeout: 120_000 });

interface Region {
  id: number;
  name: string;
}
interface Variant {
  id: number;
  price: number;
}

const bearer = (token: string) => ({ Authorization: `Bearer ${token}` });

async function data<T>(
  request: APIRequestContext,
  method: 'GET' | 'POST',
  path: string,
  options: { token?: string; body?: unknown } = {},
): Promise<T> {
  const res = await request.fetch(`${API}${path}`, {
    method,
    headers: options.token ? bearer(options.token) : {},
    ...(options.body ? { data: options.body } : {}),
  });
  expect(res.ok(), `${method} ${path}: ${res.status()}`).toBe(true);
  return ((await res.json()) as { data: T }).data;
}

/** Mã OTP mới nhất gửi tới `to` (Mailpit API). */
async function otpFor(request: APIRequestContext, to: string): Promise<string> {
  let code = '';
  await expect
    .poll(async () => {
      const res = await request.get(`${MAILPIT}/api/v1/search`, {
        params: { query: `to:"${to}"`, limit: '1' },
      });
      const id = ((await res.json()) as { messages?: { ID: string }[] }).messages?.[0]?.ID;
      if (!id) return '';
      const mail = (await (await request.get(`${MAILPIT}/api/v1/message/${id}`)).json()) as {
        Text: string;
      };
      code = /\b(\d{6})\b/.exec(mail.Text)?.[1] ?? '';
      return code;
    })
    .toMatch(/^\d{6}$/);
  return code;
}

const signIn = async (request: APIRequestContext, email: string) =>
  (
    await data<{ access_token: string }>(request, 'POST', '/auth/sessions', {
      body: { email, password: PASSWORD },
    })
  ).access_token;

/** Khách mới (chưa có voucher, Điểm) có địa chỉ ở TP. Hồ Chí Minh và một sản phẩm trong giỏ. */
async function buyerWith(request: APIRequestContext, keyword: string): Promise<string> {
  const email = `policy-${Date.now().toString(36)}-${test.info().workerIndex}@genie.test`;
  const { challenge_id } = await data<{ challenge_id: string }>(
    request,
    'POST',
    '/auth/registrations',
    {
      body: {
        full_name: 'Lê Thu Hà',
        email,
        phone_number: `09${String(Date.now()).slice(-8)}`,
        password: PASSWORD,
        accept_terms: true,
      },
    },
  );
  // Xác minh xong là có phiên luôn — không đăng nhập thêm (giới hạn số lần đăng nhập / phút / IP)
  const { access_token: token } = await data<{ access_token: string }>(
    request,
    'POST',
    `/auth/otp-challenges/${challenge_id}/verify`,
    { body: { otp: await otpFor(request, email) } },
  );
  const provinces = await data<Region[]>(request, 'GET', '/public/regions/provinces');
  const province = provinces.find((p) => p.name.includes('Hồ Chí Minh'));
  const wards = await data<{ code: string }[]>(
    request,
    'GET',
    `/public/regions/provinces/${province?.id}/wards`,
  );
  await data(request, 'POST', '/me/addresses', {
    token,
    body: {
      recipient_name: 'Lê Thu Hà',
      phone_number: '0901234567',
      province_id: province?.id,
      ward_code: wards[0].code,
      address_line: '25 Nguyễn Huệ',
      label: 'HOME',
      is_default: true,
    },
  });
  const found = await data<{ id: number }[]>(
    request,
    'GET',
    `/public/products?q=${encodeURIComponent(keyword)}`,
  );
  const { variants } = await data<{ variants: Variant[] }>(
    request,
    'GET',
    `/public/products/${found[0].id}/variants`,
  );
  await data(request, 'POST', '/me/cart/items', {
    token,
    body: { variant_id: variants[0].id, quantity: 1 },
  });
  return email;
}

async function login(page: Page, email: string, next: string) {
  await page.goto(`/auth/login?next=${encodeURIComponent(next)}`, { waitUntil: 'networkidle' });
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Mật khẩu', { exact: true }).fill(PASSWORD);
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
  await page.waitForURL((u) => !u.pathname.startsWith('/auth'));
}

/** Giỏ → chọn tất cả → trang Thanh toán đã tính xong tiền. */
async function toCheckout(page: Page, email: string) {
  await login(page, email, '/cart');
  const all = page.getByRole('checkbox', { name: /tất cả/i }).first();
  await expect(all).toBeAttached();
  if (!(await all.isChecked())) await all.check({ force: true });
  await page
    .getByRole('button', { name: /Mua hàng|Thanh toán/ })
    .filter({ visible: true })
    .first()
    .click();
  await page.waitForURL(/\/checkout/);
  await expect(page.getByRole('heading', { name: 'Phương thức thanh toán' })).toBeVisible();
}

const pay = (page: Page, name: RegExp) => page.getByRole('radio', { name });

test('shop đặt mức miễn ship → khách đạt mức không trả phí ship, đặt COD được', async ({
  page,
  request,
  browser,
}) => {
  const sellerContext = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  const seller = await sellerContext.newPage();
  await login(seller, 'owner.shoe@genie.example', '/seller/settings');
  const toggle = seller.getByRole('switch', { name: /Miễn phí vận chuyển/ });
  await expect(toggle).toBeAttached();
  if (!(await toggle.isChecked())) {
    await toggle.focus();
    await seller.keyboard.press('Space');
  }
  const threshold = seller.getByLabel(/Miễn phí vận chuyển cho đơn từ/);
  await threshold.fill('250000');
  const saved = seller.waitForResponse(
    (r) => r.url().includes('/seller/settings') && r.request().method() !== 'GET',
  );
  await seller.getByRole('button', { name: 'Lưu cài đặt' }).click();
  expect((await saved).ok()).toBe(true);
  await sellerContext.close();

  await toCheckout(page, await buyerWith(request, 'Giày sneaker thể thao Air Run'));
  await expect(page.getByText('Shop miễn phí vận chuyển').first()).toBeVisible();
  // Tổng tiền đủ mức thì phương thức mặc định giữ nguyên, không bắt khách chọn lại
  await expect(pay(page, /VNPAY/)).toBeChecked();
  await expect(page.getByText('không nhận số tiền này')).toHaveCount(0);

  await pay(page, /COD/).check({ force: true });
  await page
    .getByRole('button', { name: /^Đặt hàng/ })
    .filter({ visible: true })
    .first()
    .click();
  await page.waitForURL(/\/checkout\/result/);
});

test('tổng tiền dưới 5.000đ khóa VNPay, khách tự chọn phương thức khác', async ({
  page,
  request,
}) => {
  await toCheckout(page, await buyerWith(request, 'Lót ly giấy thấm nước'));
  await expect(pay(page, /VNPAY/)).toBeDisabled();
  await expect(page.getByText(/chỉ nhận thanh toán từ 5\.000/)).toBeVisible();
  await expect(page.getByRole('alert').filter({ hasText: 'chọn lại' })).toBeVisible();
  await expect(pay(page, /COD/)).not.toBeChecked();
  await pay(page, /VietQR/).check({ force: true });
  await expect(page.getByRole('alert').filter({ hasText: 'chọn lại' })).toHaveCount(0);
});

test('shop không tạo được mã freeship, form chỉ sang Cài đặt', async ({ page, request }) => {
  await login(page, 'owner.shoe@genie.example', '/seller/promotions');
  await page.getByRole('button', { name: 'Tạo voucher' }).first().click();
  const form = page.getByRole('dialog', { name: 'Tạo Voucher Shop' });
  await expect(form.getByText('Giảm tiền', { exact: true })).toBeVisible();
  await expect(form.getByText('Freeship', { exact: true })).toHaveCount(0);
  await expect(form.getByRole('link', { name: 'Mở Cài đặt' })).toBeVisible();

  // Gọi thẳng API cũng bị từ chối
  const token = await signIn(request, 'owner.shoe@genie.example');
  const day = (offset: number) => new Date(Date.now() + offset * 86_400_000).toISOString();
  const res = await request.post(`${API}/seller/vouchers`, {
    headers: bearer(token),
    data: {
      code: `FS${Date.now().toString(36).toUpperCase().slice(-8)}`,
      discount_type: 'FREESHIP',
      discount_value: 0,
      max_discount: 30000,
      min_order_value: 0,
      usage_limit: 10,
      usage_per_user: 1,
      valid_from: day(1),
      valid_to: day(7),
      scope: 'ALL',
    },
  });
  expect(res.status()).toBe(422);
  const { errors } = (await res.json()) as { errors: { field: string; code: string }[] };
  expect(errors.map((e) => `${e.field}:${e.code}`)).toEqual(['discount_type:NOT_ALLOWED']);
});
