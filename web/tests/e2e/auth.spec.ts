// E2E tài khoản: nút Zalo tạm khóa ở đăng nhập / đăng ký, ẩn ở Liên kết đăng nhập; dòng nhắc đồng ý điều khoản.
import { expect, test } from '@playwright/test';

for (const url of ['/auth/login', '/auth/register']) {
  test(`${url}: nút Zalo bị khóa và nói rõ lý do khi rê chuột`, async ({ page }) => {
    await page.goto(url, { waitUntil: 'networkidle' });
    const zalo = page.getByRole('button', { name: 'Zalo' });
    const tip = page.getByText('Tính năng đang được phát triển');
    await expect(zalo).toHaveAttribute('aria-disabled', 'true');
    await expect(tip).toBeHidden();

    await zalo.hover({ force: true });
    await expect(tip).toBeVisible();
    const box = (await tip.boundingBox())!;
    expect(box.x).toBeGreaterThanOrEqual(0);
    expect(box.x + box.width).toBeLessThanOrEqual(page.viewportSize()!.width);

    await zalo.click({ force: true });
    await expect(page.getByRole('dialog')).toHaveCount(0);
    await expect(page).toHaveURL(new RegExp(`${url}$`));

    // Google vẫn dùng được
    await page.getByRole('button', { name: 'Google' }).click();
    await expect(page.getByRole('dialog')).toBeVisible();
  });
}

test('đăng ký: bấm Đăng ký khi chưa tích điều khoản mới hiện dòng nhắc, tích vào thì ẩn', async ({
  page,
}) => {
  await page.goto('/auth/register', { waitUntil: 'networkidle' });
  const notice = page.getByText(/^Vui lòng đồng ý với Điều khoản dịch vụ/);
  const agree = page.getByRole('checkbox', { name: /Tôi đồng ý với/ });
  const submit = page.getByRole('button', { name: 'Đăng ký', exact: true });
  await expect(notice).toHaveCount(0);

  await submit.click();
  await expect(notice).toBeVisible();
  expect((await notice.boundingBox())!.y).toBeLessThan((await submit.boundingBox())!.y);

  await agree.check({ force: true });
  await expect(notice).toHaveCount(0);
  await agree.uncheck({ force: true });
  await expect(notice).toHaveCount(0);
  await submit.click();
  await expect(notice).toBeVisible();
});

for (const linked of [false, true]) {
  test(`liên kết đăng nhập: ${linked ? 'đã gắn Zalo thì còn dòng để gỡ' : 'chưa gắn thì không có dòng Zalo'}`, async ({
    context,
    page,
    baseURL,
  }) => {
    await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
    await context.addInitScript((zalo) => {
      const state = {
        profile: { full_name: 'Trần Thị Mai', email: 'mai.tran@example.com', email_verified: true },
        password: true,
        google: false,
        zalo,
        sessions: [],
        challenges: {},
      };
      sessionStorage.setItem('genie.mock.account', JSON.stringify(state));
    }, linked);
    await page.goto('/account/logins', { waitUntil: 'networkidle' });
    const panel = page.getByRole('region', { name: 'Liên kết đăng nhập' });
    await expect(panel.getByText('Google', { exact: true })).toBeVisible();
    await expect(panel.getByText('Zalo', { exact: true })).toHaveCount(linked ? 1 : 0);
    await expect(panel.getByRole('button', { name: 'Gỡ liên kết' })).toHaveCount(linked ? 1 : 0);
  });
}
