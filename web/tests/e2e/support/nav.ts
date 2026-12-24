import type { Page } from '@playwright/test';

/** Màn hẹp: thanh bên của Seller Center / Admin Console là ngăn kéo, phải mở bằng nút "Mở menu". Màn rộng: không làm gì. */
export async function openSideNav(page: Page) {
  if (page.viewportSize()!.width <= 768)
    await page.getByRole('button', { name: 'Mở menu' }).click();
}
