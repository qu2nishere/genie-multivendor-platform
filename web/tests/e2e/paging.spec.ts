// E2E phân trang (plan 2026-12-23 U04.08): danh sách hơn 120 dòng phải mở được dòng cuối, số trên tab đếm mọi trang, trang và
// bộ lọc nằm trên URL, xử lý xong dòng cuối của trang cuối thì lùi về trang còn dữ liệu.
import { expect, test, type Page } from '@playwright/test';

test.describe.configure({ timeout: 60_000 });
test.use({ actionTimeout: 8_000 });

/** Nạp kho dữ liệu giả một lần (tải lại trang vẫn giữ thay đổi của người dùng). */
async function seed(page: Page, baseURL: string, state: Record<string, unknown>) {
  await page.context().addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL }]);
  await page.addInitScript((s) => {
    sessionStorage.setItem('genie.popup.seen', '1');
    if (sessionStorage.getItem('e2e.seeded')) return;
    sessionStorage.setItem('e2e.seeded', '1');
    for (const [k, v] of Object.entries(s))
      sessionStorage.setItem(`genie.mock.${k}`, JSON.stringify(v));
  }, state);
}

const times = <T>(n: number, fn: (i: number) => T): T[] =>
  Array.from({ length: n }, (_, i) => fn(i + 1));

/** Mã giảm dần như server: dòng số 1 là dòng CŨ nhất, nằm cuối trang cuối. */
const withdrawals = (n: number) =>
  times(n, (i) => ({
    id: n + 1 - i,
    code: `PAYOUT-${String(n + 1 - i).padStart(4, '0')}`,
    shop: { id: 1, name: `Shop số ${n + 1 - i}`, logo_url: null },
    bank_account_masked: 'VCB •••• 6789',
    is_account_verified: true,
    amount: 100_000,
    shop_kyc_status: 'VERIFIED',
    requested_at: '2026-06-08T08:00:00+07:00',
    status: 'PENDING',
    transfer: { bank_name: 'VCB', account_number: '0011', account_holder: 'NGUYEN VAN A' },
    reject_reason: null,
  }));

/** 125 người dùng: 90 khách, 35 chủ shop; 25 khách cuối đang bị khóa. */
const users = times(125, (i) => ({
  id: 5000 + i,
  code: `U-${5000 + i}`,
  full_name: `Người dùng ${i}`,
  shop_name: i > 90 ? `Cửa hàng ${i}` : null,
  email: `nguoi${i}@genie.example`,
  phone_number: `09${String(i).padStart(8, '0')}`,
  role: i > 90 ? 'VENDOR' : 'CUSTOMER',
  order_count: 1,
  warning_count: 0,
  status: i > 65 && i <= 90 ? 'LOCKED' : 'ACTIVE',
  suspension: null,
}));

const main = (page: Page) => page.locator('main');
const next = (page: Page) => main(page).getByRole('button', { name: 'Sau', exact: true });

test('rút tiền: 125 lệnh, mở tới lệnh cuối cùng', async ({ page, baseURL }) => {
  await seed(page, baseURL!, { 'admin.withdrawals': withdrawals(125) });
  await page.goto('/admin/withdrawals', { waitUntil: 'networkidle' });
  await expect(main(page)).toContainText('Hiển thị 1 - 20 trong tổng số 125 yêu cầu');
  for (let p = 2; p <= 7; p += 1) {
    await next(page).click();
    await expect(main(page)).toContainText(`Trang ${p} / 7`);
  }
  await expect(next(page)).toBeDisabled();
  await expect(main(page)).toContainText('Hiển thị 121 - 125 trong tổng số 125 yêu cầu');
  await expect(main(page).getByText('PAYOUT-0001', { exact: false }).first()).toBeVisible();
  expect(new URL(page.url()).searchParams.get('page')).toBe('7');

  await page.reload({ waitUntil: 'networkidle' });
  await expect(main(page)).toContainText('Trang 7 / 7');
  await expect(main(page).getByText('PAYOUT-0001', { exact: false }).first()).toBeVisible();
});

test('trang trên URL lớn hơn số trang thật: tự lùi về trang cuối còn dữ liệu', async ({
  page,
  baseURL,
}) => {
  await seed(page, baseURL!, { 'admin.withdrawals': withdrawals(21) });
  await page.goto('/admin/withdrawals?page=99', { waitUntil: 'networkidle' });
  await expect(main(page)).toContainText('Trang 2 / 2');
  await expect(main(page).getByText('PAYOUT-0001', { exact: false }).first()).toBeVisible();
  expect(new URL(page.url()).searchParams.get('page')).toBe('2');
});

test('trang trên URL không hợp lệ: coi như trang 1', async ({ page, baseURL }) => {
  await seed(page, baseURL!, { 'admin.withdrawals': withdrawals(45) });
  for (const bad of ['0', '-3', 'abc', '1.5']) {
    await page.goto(`/admin/withdrawals?page=${bad}`, { waitUntil: 'networkidle' });
    await expect(main(page)).toContainText('Trang 1 / 3');
  }
});

test('người dùng: số trên tab đếm mọi trang, đổi tab về trang 1, tìm được người ở trang cuối', async ({
  page,
  baseURL,
}) => {
  await seed(page, baseURL!, { 'admin.users': users });
  await page.goto('/admin/users?page=6', { waitUntil: 'networkidle' });
  await expect(main(page)).toContainText('Trang 6 / 7');
  const tabs = main(page).getByRole('tab');
  await expect(tabs.nth(0)).toContainText('125');
  await expect(tabs.nth(1)).toContainText('90');
  await expect(tabs.nth(2)).toContainText('35');

  await tabs.nth(2).click();
  await expect(main(page)).toContainText('Hiển thị 1 - 20 trong tổng số 35 người dùng');
  const url = new URL(page.url());
  expect(url.searchParams.get('page')).toBeNull();
  expect(url.searchParams.get('tab')).toBe('VENDOR');

  await tabs.nth(0).click();
  await main(page)
    .getByRole('searchbox')
    .or(main(page).getByRole('textbox'))
    .first()
    .fill('nguoi125@');
  await expect(main(page)).toContainText('trong tổng số 1 người dùng');
  await expect(main(page).getByText('Cửa hàng 125').first()).toBeVisible();
  await page.reload({ waitUntil: 'networkidle' });
  await expect(main(page)).toContainText('trong tổng số 1 người dùng');
});

test('Điểm Genie: bấm "Xem thêm" tới giao dịch cũ nhất rồi nút biến mất', async ({
  page,
  baseURL,
}) => {
  await seed(page, baseURL!, {
    activity: {
      refunds: [],
      reviews: [],
      redeemed: [],
      checkedInAt: null,
      coinTxns: times(125, (i) => ({
        id: 9000 - i,
        type: 'CHECK_IN',
        description: `Giao dịch thử ${i}`,
        amount: 100,
        created_at: new Date(Date.parse('2026-06-08T09:00:00+07:00') - i * 60_000).toISOString(),
      })),
    },
  });
  await page.goto('/account/points', { waitUntil: 'networkidle' });
  const log = page.locator('section[aria-labelledby="coin-log"]');
  const more = log.getByRole('button', { name: 'Xem thêm' });
  const rows = log.locator('li');
  await expect(rows).toHaveCount(20);
  for (let i = 0; i < 10 && (await more.count()) > 0; i += 1) {
    const before = await rows.count();
    await more.click();
    await expect.poll(() => rows.count()).toBeGreaterThan(before);
  }
  await expect(more).toHaveCount(0);
  await expect(log.getByText('Giao dịch thử 125', { exact: true })).toBeVisible();
  const texts = await rows.locator('.text-body').allTextContents();
  expect(texts.filter((x) => x.startsWith('Giao dịch thử'))).toHaveLength(125);
  expect(new Set(texts.filter((x) => x.startsWith('Giao dịch thử'))).size).toBe(125);
});
