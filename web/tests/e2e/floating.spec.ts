// E2E lớp nổi (plan 2026-12-23 U01, U08.01; ADR 0012): mọi danh sách thả xuống phải nằm trọn trong màn hình, bấm được
// mục cuối, và mở trên hộp thoại. Lỗi cũ: danh sách bị khung bảng / hộp thoại cắt mất phần dưới.
import { expect, test, type Locator, type Page } from '@playwright/test';

test.describe.configure({ timeout: 60_000 });
test.use({ actionTimeout: 8_000 });

test.beforeEach(async ({ context, baseURL }) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  await context.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
});

/** Trang → nút mở hộp thoại (bỏ trống: kiểm danh sách ngay trên trang). */
const PLACES: [url: string, button?: RegExp][] = [
  ['/admin'],
  ['/admin/ledger'],
  ['/admin/bank-transactions'],
  ['/admin/settlements', /^Lập phiếu/],
  ['/admin/banners', /^Thêm banner/],
  ['/admin/vouchers', /^Tạo voucher/i],
  ['/admin/notifications', /^Soạn|^Tạo thông báo/],
  ['/admin/staff', /^Thêm nhân viên|^Mời nhân viên/],
  ['/admin/audit-logs'],
  ['/seller/orders'],
  ['/seller/products/new'],
  ['/seller/flash-sales', /./], // trang tự mở hộp thoại đăng ký
  ['/seller/promotions', /^Tạo voucher/i],
  ['/seller/catalog', /^Đề xuất/],
];

/** Danh sách đang mở nằm trọn trong màn hình và mục cuối nhận được cú bấm. */
async function expectReachable(page: Page, list: Locator) {
  const problem = await list.evaluate((el) => {
    const box = el.getBoundingClientRect();
    if (box.top < 0 || box.left < 0 || box.bottom > innerHeight || box.right > innerWidth)
      return `tràn màn hình: ${JSON.stringify(box)}`;
    const items = el.querySelectorAll('[role=option]');
    const last = items[items.length - 1];
    if (!last) return 'không có mục nào';
    el.scrollTop = el.scrollHeight;
    const r = last.getBoundingClientRect();
    const hit = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2);
    return last.contains(hit) ? null : `mục cuối bị che bởi ${hit?.outerHTML.slice(0, 120)}`;
  });
  expect(problem).toBeNull();
  await expect(page.getByRole('listbox')).toHaveCount(1);
}

for (const [url, button] of PLACES) {
  test(`danh sách ở ${url}${button ? ' (hộp thoại)' : ''}`, async ({ page }) => {
    await page.goto(url, { waitUntil: 'networkidle' });
    let root = page.locator('main');
    if (button) {
      root = page.getByRole('dialog');
      if (!(await root.isVisible()))
        await page.getByRole('button', { name: button }).first().click();
      await expect(root).toBeVisible();
    }
    const boxes = root.locator('button[role=combobox]:enabled');
    const total = await boxes.count();
    let opened = 0;
    for (let i = 0; i < total; i++) {
      const box = boxes.nth(i);
      if (!(await box.isVisible())) continue;
      await box.click();
      const list = page.getByRole('listbox');
      // Danh sách rỗng (chưa có dữ liệu) thì không có gì để kiểm
      if ((await list.getByRole('option').count()) > 0) {
        await expectReachable(page, list);
        opened++;
      }
      // Không dùng Esc ở đây: đóng bằng cách bấm lại nút. Trang còn đang tải có thể đẩy nút ra khỏi màn hình, lúc đó danh
      // sách đã tự đóng và bấm nữa sẽ mở lại.
      await expect(async () => {
        if ((await list.count()) > 0) await box.click();
        await expect(list).toHaveCount(0, { timeout: 1000 });
      }).toPass({ timeout: 8000 });
    }
    test.skip(opened === 0, 'trang không có danh sách nào ở khổ này');
  });
}

test('sát đáy màn hình thì mở lên trên, đi theo nút khi cuộn, cuộn khuất thì tự đóng', async ({
  page,
}) => {
  await page.setViewportSize({ width: 1280, height: 420 });
  await page.goto('/seller/products/new', { waitUntil: 'networkidle' });
  const box = page.locator('main button[role=combobox]:enabled').first();
  // Đặt nút sát đáy
  await box.evaluate((el) =>
    window.scrollBy(0, el.getBoundingClientRect().bottom - window.innerHeight + 10),
  );
  // Mở bằng phím: bấm chuột thì Playwright tự cuộn nút ra khỏi thanh dính ở đáy, mất vị trí cần kiểm
  await box.evaluate((el: HTMLElement) => el.focus({ preventScroll: true }));
  await page.keyboard.press('Enter');
  const list = page.getByRole('listbox');
  const gap = async () => {
    const [b, l] = [await box.boundingBox(), await list.boundingBox()];
    return Math.round(b!.y - (l!.y + l!.height));
  };
  expect(await gap()).toBe(4);
  await page.evaluate(() => window.scrollBy(0, 40));
  await expect.poll(gap).toBe(4);
  await page.evaluate(() => window.scrollBy(0, 2000));
  await expect(list).toHaveCount(0);
});

test('bàn phím: mục đang chọn luôn nhìn thấy, chọn xong con trỏ ở lại nút', async ({ page }) => {
  await page.goto('/admin/ledger', { waitUntil: 'networkidle' });
  const box = page.getByRole('combobox', { name: 'Lọc tài khoản' });
  await box.focus();
  await page.keyboard.press('Enter');
  await page.keyboard.press('End');
  const list = page.getByRole('listbox');
  const last = list.getByRole('option').last();
  await expect(box).toHaveAttribute('aria-activedescendant', (await last.getAttribute('id'))!);
  await expect(last).toBeInViewport({ ratio: 1 });
  const picked = (await last.textContent())!;
  await page.keyboard.press('Enter');
  await expect(list).toHaveCount(0);
  await expect(box).toBeFocused();
  await expect(box).toHaveText(picked);
});

test('chọn địa giới trong hộp thoại địa chỉ: hiện đủ, gõ tìm được, chọn xong về nút', async ({
  page,
}) => {
  await page.goto('/account/address', { waitUntil: 'networkidle' });
  await page.getByRole('button', { name: 'Thêm địa chỉ mới' }).first().click();
  const form = page.getByRole('dialog', { name: /địa chỉ/i });
  const region = form.locator('button[aria-haspopup=dialog]');
  await region.click();
  const panel = page.getByRole('dialog', { name: 'Tỉnh / Thành phố, Phường / Xã' }).last();
  await expect(panel).toBeInViewport({ ratio: 1 });
  await panel.getByRole('textbox').fill('da nang');
  await panel.getByRole('button', { name: /Đà Nẵng/ }).click();
  await panel.getByRole('list').getByRole('button').first().click();
  await expect(panel).toHaveCount(0);
  await expect(region).toBeFocused();
  await expect(region).toContainText('Đà Nẵng');
  await expect(form).toBeVisible();
});
