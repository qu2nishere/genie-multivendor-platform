// E2E ô chọn ngành của voucher (plan 2026-12-23 rà soát F03): chọn ngành con không kéo theo ngành cha, giữ đủ nhiều ngành
// loại trừ, dùng được bằng bàn phím và không tràn ngang ở khổ 360 px.
import { expect, test, type Page } from '@playwright/test';

test.describe.configure({ timeout: 60_000 });

test.beforeEach(async ({ context, baseURL }) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  await context.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
});

const scopeOf = (page: Page) => page.getByRole('group', { name: 'Danh mục cụ thể' });
const excludeOf = (page: Page) => page.getByRole('group', { name: /^Ngoại trừ/ });

test('chọn Điện thoại thì Điện tử không được chọn theo, câu xác nhận nói rõ', async ({ page }) => {
  await page.goto('/seller/promotions', { waitUntil: 'networkidle' });
  await page
    .getByRole('button', { name: /Tạo voucher/ })
    .first()
    .click();
  await page.getByRole('radio', { name: 'Danh mục cụ thể' }).check({ force: true });

  const scope = scopeOf(page);
  // tìm không dấu, bấm bằng bàn phím
  await scope.getByRole('searchbox').fill('dien thoai');
  const phone = scope.getByRole('checkbox', { name: 'Điện tử › Điện thoại & Phụ kiện' });
  await phone.focus();
  await page.keyboard.press('Space');
  await expect(phone).toBeChecked();
  await expect(scope.getByRole('checkbox', { name: 'Điện tử', exact: true })).not.toBeChecked();
  await expect(page.getByText('Sản phẩm xếp thẳng ở Điện tử không được áp dụng.')).toBeVisible();

  // ngành con của ngành đã chọn: đã gồm, khóa lại; và là ngành duy nhất loại trừ được
  await scope.getByRole('searchbox').fill('');
  await expect(scope.getByRole('checkbox', { name: /Ốp lưng$/ })).toBeDisabled();
  await expect(excludeOf(page).getByRole('checkbox')).toHaveCount(1);

  const overflow = await page.getByRole('dialog').evaluate((el) => el.scrollWidth - el.clientWidth);
  expect(overflow).toBeLessThanOrEqual(1);
});

test('voucher có hai ngành loại trừ: lưu lại vẫn còn đủ hai', async ({ page }) => {
  const open = async () => {
    await page
      .getByRole('row')
      .filter({ hasText: 'NEW30K' })
      .getByRole('button', { name: 'Chỉnh sửa' })
      .click();
    await expect(excludeOf(page).getByRole('checkbox', { checked: true })).toHaveCount(2);
  };
  await page.goto('/seller/promotions', { waitUntil: 'networkidle' });
  await open();
  await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
  await expect(page.getByText('Đã lưu voucher NEW30K')).toBeVisible();
  await open();
});

test('form voucher sàn: đủ ngành mọi cấp, Tab tới ngành khuất thì danh sách cuộn theo', async ({
  page,
}) => {
  await page.goto('/admin/vouchers', { waitUntil: 'networkidle' });
  await page
    .getByRole('button', { name: /voucher/i })
    .first()
    .click();
  await page.getByRole('radio', { name: 'Danh mục cụ thể' }).check({ force: true });
  const boxes = scopeOf(page).getByRole('checkbox');
  await expect(scopeOf(page).getByRole('checkbox', { name: / › / }).first()).toBeAttached();
  await boxes.first().focus();
  for (let i = 0; i < 12; i++) await page.keyboard.press('Tab');
  const focused = page.locator('label:has(input:focus)');
  await expect(focused).toBeInViewport({ ratio: 0.9 });
});
