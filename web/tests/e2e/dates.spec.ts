// E2E ô ngày (plan 2026-12-23 U03): form tạo mới không lưu được ngày đã qua, lỗi nằm ngay dưới ô; bộ lọc báo cáo không
// nhận ngày sau hôm nay; khoảng ngày xếp dọc và không tràn ở khổ 360.
import { expect, test, type Page } from '@playwright/test';

test.describe.configure({ timeout: 60_000 });
test.use({ actionTimeout: 8_000 });
test.beforeEach(async ({ context, baseURL }) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  await context.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
});

const day = (offset: number) =>
  new Date(Date.now() + 7 * 3_600_000 + offset * 86_400_000).toISOString().slice(0, 10);

async function open(page: Page, url: string, button: RegExp, title: RegExp) {
  await page.goto(url, { waitUntil: 'networkidle' });
  await page.locator('main').getByRole('button', { name: button }).first().click();
  const box = page.getByRole('dialog', { name: title });
  await expect(box).toBeVisible();
  return box;
}

const CREATE: [string, RegExp, RegExp, RegExp, string, string][] = [
  [
    '/seller/promotions',
    /^Tạo voucher/,
    /^Tạo Voucher/,
    /Tạo voucher|Lưu/,
    '',
    'Ngày bắt đầu không được ở quá khứ',
  ],
  [
    '/admin/vouchers',
    /^Tạo voucher/,
    /^Tạo Voucher/,
    /Tạo voucher|Lưu/,
    '',
    'Ngày bắt đầu không được ở quá khứ',
  ],
  [
    '/admin/banners',
    /^Thêm banner/,
    /^Thêm banner/,
    /Lưu|Thêm/,
    '',
    'Chọn thời điểm từ hiện tại trở đi',
  ],
  [
    '/admin/flash-sales',
    /^Tạo chiến dịch/,
    /^Tạo chiến dịch/,
    /Tạo/,
    'T08:00',
    'Chọn thời điểm từ hiện tại trở đi',
  ],
];
for (const [url, button, title, save, time, message] of CREATE) {
  test(`không lưu ngày đã qua: ${url}`, async ({ page }) => {
    const box = await open(page, url, button, title);
    const range = box
      .getByRole('group')
      .filter({ has: page.getByLabel(/^(Ngày bắt đầu|Bắt đầu)$/) });
    const start = range.getByLabel(/^(Ngày bắt đầu|Bắt đầu)$/).first();
    const end = range.getByLabel(/^(Ngày kết thúc|Kết thúc)$/).first();
    await expect(start).toHaveAttribute('min', new RegExp(`^${day(0)}|^${day(1)}`));

    await start.fill(day(-1) + time);
    await end.fill(time ? `${day(-1)}T10:00` : day(3));
    await box.getByRole('button', { name: save }).last().click();
    await expect(box.getByText(message)).toBeVisible();
    await expect(start).toHaveAttribute('aria-invalid', 'true');
    await expect(end).not.toHaveAttribute('aria-invalid', 'true');
    await expect(box).toBeVisible();

    // hai ô nằm trong hộp thoại, không đè nhau; khổ hẹp thì xếp dọc
    const [a, b, d] = [await start.boundingBox(), await end.boundingBox(), await box.boundingBox()];
    if (page.viewportSize()!.width < 640) expect(b!.y).toBeGreaterThanOrEqual(a!.y + a!.height);
    else expect(b!.x).toBeGreaterThanOrEqual(a!.x + a!.width);
    for (const x of [a!, b!]) expect(x.x + x.width).toBeLessThanOrEqual(d!.x + d!.width);
  });
}

test('hẹn giờ gửi thông báo ở quá khứ bị chặn ngay dưới ô', async ({ page }) => {
  const box = await open(page, '/admin/notifications', /^Tạo thông báo/, /^Tạo thông báo/);
  const at = box.locator('input[type=datetime-local]');
  await at.fill(day(-1) + 'T08:00');
  await box
    .getByRole('button', { name: /^Lưu & hẹn giờ/ })
    .last()
    .click();
  await expect(box.getByText('Giờ gửi phải sau hiện tại ít nhất 1 phút')).toBeVisible();
  await expect(at).toHaveAttribute('aria-invalid', 'true');
});

test('thống kê của shop không nhận ngày sau hôm nay hay khoảng ngược', async ({ page }) => {
  await page.goto('/seller/analytics', { waitUntil: 'networkidle' });
  await page.locator('main').getByRole('combobox').first().click();
  await page.getByRole('option', { name: /Tùy chọn/ }).click();
  const from = page.getByLabel('Từ ngày');
  const to = page.getByLabel('Đến ngày');
  await expect(to).toHaveAttribute('max', day(0));
  await from.fill(day(-5));
  await to.fill(day(1));
  await expect(page.getByText('Không chọn ngày sau hôm nay')).toBeVisible();
  await to.fill(day(-6));
  await expect(page.getByText('“Đến ngày” không được trước “Từ ngày”')).toBeVisible();
  await to.fill(day(0));
  await expect(page.locator('main').getByRole('alert')).toHaveCount(0);
});

test('hồ sơ không nhận ngày sinh sau hôm nay', async ({ page }) => {
  await page.goto('/account', { waitUntil: 'networkidle' });
  const dob = page.getByLabel('Ngày sinh');
  await expect(dob).toHaveAttribute('max', day(0));
  await dob.fill(day(1));
  await page.getByRole('button', { name: /^Lưu/ }).first().click();
  await expect(page.getByText('Ngày sinh không hợp lệ')).toBeVisible();
});
