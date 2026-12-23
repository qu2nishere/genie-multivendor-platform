// E2E hoa hồng riêng của shop (plan 2026-12-23 rà soát F05): tìm shop → đặt mức riêng kèm lý do → bỏ mức riêng.
import { expect, test } from '@playwright/test';

test.beforeEach(async ({ context, baseURL }) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  await context.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
});

test('tìm shop, đặt mức riêng rồi bỏ', async ({ page }) => {
  await page.goto('/admin/commission', { waitUntil: 'networkidle' });
  const block = page.getByRole('region', { name: 'Shop có mức riêng' });
  await expect(block.getByText('TechZone Official')).toBeVisible();
  await expect(block.getByText('Bếp Nhà Mộc')).toHaveCount(0);

  await block.getByRole('searchbox').fill('bep nha');
  await block.getByRole('button', { name: 'Đặt mức riêng cho Bếp Nhà Mộc' }).click();
  const dialog = page.getByRole('dialog');
  const save = dialog.getByRole('button', { name: 'Lưu' });
  await dialog.getByLabel('Hoa hồng riêng (%)').fill('9');
  await dialog.getByLabel(/^Lý do/).fill('Ưu đãi mở shop');
  await expect(save).toBeDisabled();
  await dialog.getByLabel('Hoa hồng riêng (%)').fill('2,5');
  await save.click();
  await expect(block.getByText('2,5%')).toBeVisible();

  await block.getByRole('button', { name: 'Bỏ mức riêng của Bếp Nhà Mộc' }).click();
  await dialog.getByLabel(/^Lý do/).fill('Hết ưu đãi');
  await dialog.getByRole('button', { name: 'Bỏ mức riêng' }).click();
  await expect(block.getByText('Theo tỷ lệ ngành')).toBeVisible();
});
