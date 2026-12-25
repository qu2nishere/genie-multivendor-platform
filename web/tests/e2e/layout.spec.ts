// Bố cục ở màn hẹp và màn rộng (plan 2026-12-23 U06): ngăn kéo điều hướng, thẻ sản phẩm, bảng banner, nút loại voucher.
import { expect, test, type Page } from '@playwright/test';
import { openSideNav } from './support/nav';

test.beforeEach(async ({ page, context, baseURL }) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  await page.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
});

const isNarrow = (page: Page) => page.viewportSize()!.width <= 768;

for (const [url, label] of [
  ['/seller/orders', 'Danh mục chức năng của Kênh Người bán'],
  ['/admin/audit-logs', 'Danh mục chức năng quản trị'],
] as const) {
  test(`${url}: đầu trang một dòng, menu mở bằng nút và tự đóng khi đổi trang`, async ({
    page,
  }) => {
    await page.goto(url, { waitUntil: 'networkidle' });
    const header = page.locator('header').first();
    expect((await header.boundingBox())!.height).toBeLessThanOrEqual(64);
    // Nội dung bắt đầu ngay dưới đầu trang, không bị menu đẩy xuống
    expect((await page.getByRole('main').boundingBox())!.y).toBeLessThanOrEqual(120);
    if (!isNarrow(page)) {
      await expect(page.getByRole('button', { name: 'Mở menu' })).toHaveCount(0);
      await expect(page.getByRole('navigation', { name: label })).toBeVisible();
      return;
    }
    const nav = page.getByRole('navigation', { name: label });
    await expect(nav).toBeHidden();
    await openSideNav(page);
    await expect(nav).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(nav).toBeHidden();
    await expect(page.getByRole('button', { name: 'Mở menu' })).toBeFocused();
    await openSideNav(page);
    await nav.getByText('Tổng quan', { exact: true }).click();
    await expect(page).toHaveURL(/\/(seller|admin)\/?$/);
    await expect(nav).toBeHidden();
  });
}

test('trang tìm kiếm: thẻ cùng hàng cao bằng nhau; bấm thẻ vào sản phẩm, bấm tên shop vào shop', async ({
  page,
}) => {
  await page.goto('/search?q=a', { waitUntil: 'networkidle' });
  const cards = page.getByRole('main').locator('.tr-card');
  const boxes = await cards.evaluateAll((els) =>
    els.map((e) => e.getBoundingClientRect()).map((r) => ({ y: r.y, h: r.height })),
  );
  expect(boxes.length).toBeGreaterThan(1);
  for (const row of Map.groupBy(boxes, (b) => Math.round(b.y)).values())
    expect(Math.max(...row.map((b) => b.h)) - Math.min(...row.map((b) => b.h))).toBeLessThan(1);

  const first = cards.first();
  const shop = first.locator('a[href^="/shop/"]');
  await expect(shop).toBeVisible();
  // Bấm vào ảnh (không phải chữ) vẫn vào sản phẩm
  await first.click({ position: { x: 40, y: 60 } });
  await expect(page).toHaveURL(/\/p\//);
  await page.goBack({ waitUntil: 'networkidle' });
  await page.getByRole('main').locator('.tr-card a[href^="/shop/"]').first().click();
  await expect(page).toHaveURL(/\/shop\//);
});

test('banner: màn hẹp là thẻ, màn rộng thấy đủ cột thời gian và thao tác', async ({ page }) => {
  if (!isNarrow(page)) await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto('/admin/banners', { waitUntil: 'networkidle' });
  const main = page.getByRole('main');
  const edit = main.getByRole('button', { name: 'Sửa' }).first();
  await expect(edit).toBeVisible();
  const width = page.viewportSize()!.width;
  const box = (await edit.boundingBox())!;
  expect(box.x + box.width).toBeLessThanOrEqual(width);
  await expect(main.getByRole('button', { name: 'Tắt ngay' }).first()).toBeInViewport({ ratio: 1 });
  if (isNarrow(page)) await expect(main.getByRole('table')).toHaveCount(0);
  else await expect(main.getByRole('columnheader', { name: 'Thời gian' })).toBeInViewport();
});

test('tạo voucher: nút chọn loại không bị ép bẹp', async ({ page }) => {
  await page.goto('/seller/promotions', { waitUntil: 'networkidle' });
  await page
    .getByRole('main')
    .getByRole('button', { name: /Tạo voucher/ })
    .first()
    .click();
  const kinds = page.getByRole('dialog').locator('button[aria-pressed]');
  const heights = await kinds.evaluateAll((els) =>
    els.map((e) => e.getBoundingClientRect().height),
  );
  expect(heights.length).toBeGreaterThan(1);
  for (const h of heights) expect(h).toBeGreaterThanOrEqual(39);
});
