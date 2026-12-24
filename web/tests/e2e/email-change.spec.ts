// E2E đổi email đăng nhập (UC-AUTH-08, plan 2026-12-23 N02.06), dữ liệu giả: mã luôn là 123456.
import { expect, test } from '@playwright/test';

test.use({ actionTimeout: 8_000 });

test.beforeEach(async ({ context, page, baseURL }) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  // Tài khoản giả mặc định chỉ có Google; đổi email cần có mật khẩu
  await context.addInitScript(() => {
    const key = 'genie.mock.account';
    if (sessionStorage.getItem(key)) return;
    const profile = {
      full_name: 'Trần Thị Mai',
      email: 'mai.tran@example.com',
      email_verified: true,
      phone_number: null,
      gender: null,
      date_of_birth: null,
      bio: null,
      preferred_language: 'vi',
      avatar_url: null,
      deletion_request: null,
    };
    const state = {
      profile,
      password: true,
      google: true,
      zalo: false,
      sessions: [],
      challenges: {},
    };
    sessionStorage.setItem(key, JSON.stringify(state));
  });
  await page.goto('/account/profile', { waitUntil: 'networkidle' });
  await page.locator('main').getByRole('button', { name: 'Thay đổi', exact: true }).first().click();
});

const NEXT = 'mai.moi@example.com';

test('email của người khác và email đang dùng bị từ chối ngay dưới ô nhập', async ({ page }) => {
  const box = page.getByRole('dialog', { name: 'Đổi email đăng nhập' });
  const current = await box.locator('b').first().innerText();
  await box.getByLabel('Email mới').fill('an.nguyen@gmail.com');
  await box.getByRole('button', { name: 'Gửi mã xác nhận' }).click();
  await expect(box.getByText('Email mới đã thuộc về tài khoản khác.')).toBeVisible();
  await box.getByLabel('Email mới').fill(current);
  await box.getByRole('button', { name: 'Gửi mã xác nhận' }).click();
  await expect(box.getByText('Email mới phải khác email hiện tại')).toBeVisible();
});

test('đổi thành công: nhập mã gửi tới email mới, hồ sơ hiện email mới', async ({ page }) => {
  const box = page.getByRole('dialog', { name: 'Đổi email đăng nhập' });
  await box.getByLabel('Email mới').fill(NEXT);
  await box.getByRole('button', { name: 'Gửi mã xác nhận' }).click();
  await expect(box.getByRole('button', { name: 'Xác nhận' })).toBeDisabled();
  await box.getByRole('textbox', { name: 'Chữ số thứ 1' }).fill('123456');
  await box.getByRole('button', { name: 'Xác nhận' }).click();
  await expect(box).toBeHidden();
  await expect(page.locator('main').getByText(NEXT).first()).toBeVisible();
});
