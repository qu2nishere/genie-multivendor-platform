// E2E quản trị (plan G13.16): nhân viên chỉ thấy mục đúng quyền; Admin duyệt KYC và duyệt rút tiền.
// Mock: sessionStorage `genie.mock.staff_title` đăng nhập /admin bằng nhân viên theo chức danh
// (shared/auth/session.ts) — không có nút đổi vai trên giao diện (D5).
import { expect, test, type BrowserContext } from '@playwright/test';
import { openSideNav } from './support/nav';

test.describe.configure({ timeout: 90_000 });

async function asStaff(context: BrowserContext, baseURL: string, title?: string) {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL }]);
  await context.addInitScript((t) => {
    try {
      if (t) sessionStorage.setItem('genie.mock.staff_title', t);
    } catch {
      // storage bị chặn
    }
  }, title);
}

const NAV = 'Danh mục chức năng quản trị';

test('Kiểm duyệt viên (MODERATOR) chỉ thấy 4 mục được cấp; mở màn khác → 403', async ({
  page,
  context,
  baseURL,
}) => {
  await asStaff(context, baseURL!, 'MODERATOR');
  await page.goto('/admin', { waitUntil: 'networkidle' });
  await openSideNav(page);
  const nav = page.getByRole('navigation', { name: NAV });
  for (const name of ['Tổng quan', 'Duyệt KYC', 'Kiểm duyệt đánh giá', 'Danh mục toàn sàn'])
    await expect(nav.getByRole('link', { name: new RegExp(`^${name}`) })).toBeVisible();
  for (const name of ['Xử lý rút tiền', 'Sổ cái tài chính', 'Phân quyền nhân viên', 'Voucher sàn'])
    await expect(nav.getByRole('link', { name: new RegExp(`^${name}`) })).toHaveCount(0);

  await page.goto('/admin/withdrawals', { waitUntil: 'networkidle' });
  await expect(page.getByRole('heading', { name: 'Bạn không có quyền truy cập' })).toBeVisible();
});

test('Chuyên viên tài chính (FINANCE_OFFICER) thấy mục tài chính, không thấy Duyệt KYC', async ({
  page,
  context,
  baseURL,
}) => {
  await asStaff(context, baseURL!, 'FINANCE_OFFICER');
  await page.goto('/admin', { waitUntil: 'networkidle' });
  await openSideNav(page);
  const nav = page.getByRole('navigation', { name: NAV });
  await expect(nav.getByRole('link', { name: /^Xử lý rút tiền/ })).toBeVisible();
  await expect(nav.getByRole('link', { name: /^Duyệt KYC/ })).toHaveCount(0);
});

test('Admin duyệt hồ sơ KYC đang chờ', async ({ page, context, baseURL }) => {
  await asStaff(context, baseURL!);
  await page.goto('/admin/kyc', { waitUntil: 'networkidle' });
  // Hồ sơ đầu hàng chờ mở sẵn; phê duyệt gọi API ngay (không có hộp xác nhận)
  await page.getByRole('button', { name: 'Phê duyệt KYC' }).click();
  await expect(page.getByText(/^Đã phê duyệt KYC cho /).first()).toBeVisible();
});

test('Admin duyệt chi lệnh rút tiền → chuyển khoản → hoàn tất', async ({
  page,
  context,
  baseURL,
}) => {
  await asStaff(context, baseURL!);
  await page.goto('/admin/withdrawals', { waitUntil: 'networkidle' });
  await page.getByRole('button', { name: 'Duyệt chi' }).first().click();
  await page.getByRole('button', { name: 'Duyệt và mở chuyển khoản' }).click();
  const transfer = page.getByRole('dialog').filter({ hasText: 'Chuyển khoản lệnh' });
  await expect(transfer).toBeVisible();
  await expect(transfer.getByText(/TRWD/).first()).toBeVisible();
  await transfer.getByRole('button', { name: 'Đã chuyển khoản' }).click();
  await expect(page.getByText(/^Đã hoàn tất chi lệnh /).first()).toBeVisible();
});

test('Chuyên viên tài chính tắt / bật lại / xóa banner trang chủ (UC-ADM-12)', async ({
  page,
  context,
  baseURL,
}) => {
  await asStaff(context, baseURL!, 'FINANCE_OFFICER');
  await page.goto('/admin/banners', { waitUntil: 'networkidle' });
  // Màn rộng là dòng bảng, màn hẹp là thẻ trong danh sách
  const rows = page.getByRole('main').locator('tbody tr, ul > li');
  const row = rows.filter({ has: page.getByRole('button', { name: 'Tắt ngay' }) }).first();
  const title = (await row.locator('.font-semibold').first().innerText()).trim();
  const target = rows.filter({ hasText: title }).first();

  await target.getByRole('button', { name: 'Tắt ngay' }).click();
  await expect(page.getByText('Đã tắt banner.')).toBeVisible();
  await expect(target.getByText('Đã tắt', { exact: true })).toBeVisible();

  await target.getByRole('button', { name: 'Bật lại' }).click();
  await expect(page.getByText('Đã bật lại banner.')).toBeVisible();

  await target.getByRole('button', { name: 'Tắt ngay' }).click();
  await target.getByRole('button', { name: 'Xóa', exact: true }).click();
  await page.getByRole('button', { name: 'Xóa banner' }).click();
  await expect(page.getByText('Đã xóa banner.')).toBeVisible();
  await expect(page.getByRole('row').filter({ hasText: title })).toHaveCount(0);
});

test('Admin soạn, phát rồi xóa thông báo toàn sàn (UC-NOT-05)', async ({
  page,
  context,
  baseURL,
}) => {
  await asStaff(context, baseURL!);
  await page.goto('/admin/notifications', { waitUntil: 'networkidle' });
  const title = `Bảo trì E2E ${Date.now()}`;

  await page.getByRole('button', { name: 'Tạo thông báo' }).click();
  await page.getByLabel('Tiêu đề (Title)').fill(title);
  await page
    .getByRole('textbox', { name: 'Nội dung chi tiết' })
    .fill('Hệ thống bảo trì 02:00 – 04:00.');
  await page.getByRole('button', { name: 'Phát thông báo' }).click();
  await page.getByRole('button', { name: 'Xác nhận phát' }).click();
  await expect(page.getByText('Đã phát thông báo.')).toBeVisible();
  const row = page.getByRole('row').filter({ hasText: title });
  await expect(row).toHaveCount(1);

  await row.getByRole('button', { name: new RegExp(title) }).click();
  await page.getByRole('button', { name: 'Xóa', exact: true }).click();
  await expect(page.getByText(/gỡ khỏi hộp thư của mọi người nhận/)).toBeVisible();
  await page.getByRole('button', { name: 'Xóa thông báo' }).click();
  await expect(page.getByText('Đã xóa thông báo.')).toBeVisible();
  await expect(page.getByRole('row').filter({ hasText: title })).toHaveCount(0);
});
