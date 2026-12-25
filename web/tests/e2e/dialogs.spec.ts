// E2E hộp thoại (plan 2026-12-23 U02, U08.02): bấm nhầm Esc, X, Hủy hay nền không được làm mất chữ đang gõ.
// Mỗi dòng ở bảng 3.2 của plan có một test; danh sách FORMS là mọi hộp thoại có ô nhập tìm được khi mở hết các trang.
import { expect, test, type Page } from '@playwright/test';

test.describe.configure({ timeout: 60_000 });
test.use({ actionTimeout: 8_000 });

test.beforeEach(async ({ context, baseURL }) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  await context.addInitScript(() => sessionStorage.setItem('genie.popup.seen', '1'));
});

const ASK = 'Bỏ các thay đổi?';
const ask = (page: Page) => page.getByRole('dialog', { name: ASK });

/** Trang → nút mở → tên hộp thoại. */
const FORMS: [url: string, button: RegExp, title: RegExp][] = [
  ['/orders/41', /^Yêu cầu Trả hàng/, /^Yêu cầu Trả hàng/],
  ['/orders/33', /^Đánh giá sản phẩm/, /^Đánh giá sản phẩm/],
  ['/seller/returns', /^Từ chối/, /^Từ chối yêu cầu/],
  ['/seller/returns', /^Yêu cầu bổ sung/, /^Yêu cầu bổ sung/],
  ['/seller/promotions', /^Tạo voucher/, /^Tạo Voucher/],
  ['/seller/catalog', /^Đề xuất danh mục/, /^Đề xuất danh mục/],
  ['/seller/reviews', /^Báo cáo/, /^Báo cáo đánh giá/],
  ['/seller/wallet', /^Yêu cầu rút tiền/, /^Yêu cầu rút tiền/],
  ['/seller/settings', /^Thay đổi/, /^Cập nhật tài khoản/],
  ['/admin/banners', /^Thêm banner/, /^Thêm banner/],
  ['/admin/catalog', /^Thêm$/, /^Thêm danh mục/],
  ['/admin/catalog/1/attributes', /^Thêm thuộc tính/, /^Thêm thuộc tính/],
  ['/admin/commission', /^Đặt mức riêng/, /^Phí hoa hồng riêng/],
  ['/admin/flash-sales', /^Tạo chiến dịch/, /^Tạo chiến dịch/],
  ['/admin/notifications', /^Tạo thông báo/, /^Tạo thông báo/],
  ['/admin/refunds', /^Phân xử/, /^Phân xử/],
  ['/admin/refunds', /^Phong tỏa/, /^Phong tỏa/],
  ['/admin/settlements', /^Lập phiếu/, /^Lập phiếu/],
  ['/admin/staff', /^Mời nhân viên/, /^Mời nhân viên/],
  ['/admin/users', /^Mở khóa/, /^Mở khóa/],
  ['/admin/vouchers', /^Tạo voucher/, /^Tạo Voucher/],
];

async function open(page: Page, url: string, button: RegExp, title: RegExp) {
  await page.goto(url, { waitUntil: 'networkidle' });
  await page.locator('main').getByRole('button', { name: button }).first().click();
  const box = page.getByRole('dialog', { name: title });
  await expect(box).toBeVisible();
  return box;
}

for (const [url, button, title] of FORMS) {
  test(`gõ dở rồi bấm Esc không mất chữ: ${url} ${title.source}`, async ({ page }) => {
    const box = await open(page, url, button, title);
    const field = box
      .locator(
        'input:not([type=hidden], [type=checkbox], [type=radio], [type=file], [type=search], [type=date], [type=datetime-local], [readonly]):enabled, textarea:enabled',
      )
      .first();
    await field.fill('123');
    const typed = await field.inputValue();
    await page.keyboard.press('Escape');
    await expect(ask(page)).toBeVisible();
    // Nút mặc định là "Tiếp tục sửa": Enter theo quán tính không làm mất gì
    await page.keyboard.press('Enter');
    await expect(ask(page)).toBeHidden();
    await expect(field).toHaveValue(typed);
  });
}

test('chưa sửa gì thì đóng ngay, không hỏi', async ({ page }) => {
  const box = await open(page, '/admin/settlements', /^Lập phiếu/, /^Lập phiếu/);
  await page.keyboard.press('Escape');
  await expect(box).toBeHidden();
  await expect(ask(page)).toBeHidden();
});

test('X, Hủy và nền đều hỏi lại; chọn bỏ thì mới đóng', async ({ page }) => {
  const box = await open(page, '/admin/commission', /^Đặt mức riêng/, /^Phí hoa hồng riêng/);
  await box.getByRole('textbox').first().fill('12');
  const ways = [
    () => box.getByRole('button', { name: 'Đóng', exact: true }).click(),
    () => box.getByRole('button', { name: 'Hủy', exact: true }).click(),
    () => page.mouse.click(3, 3),
  ];
  for (const way of ways) {
    await way();
    await expect(ask(page)).toBeVisible();
    await ask(page).getByRole('button', { name: 'Tiếp tục sửa' }).click();
    await expect(ask(page)).toBeHidden();
    await expect(box).toBeVisible();
  }
  await page.keyboard.press('Escape');
  await ask(page).getByRole('button', { name: 'Bỏ thay đổi' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
});

test('xóa chữ về như lúc mở thì không hỏi', async ({ page }) => {
  const box = await open(page, '/admin/refunds', /^Phân xử/, /^Phân xử/);
  await box.locator('textarea').fill('abc');
  await box.locator('textarea').fill('');
  await page.keyboard.press('Escape');
  await expect(box).toBeHidden();
});

test('Esc khi danh sách đang mở chỉ đóng danh sách; đã chọn mục khác thì tính là đã sửa', async ({
  page,
}) => {
  const box = await open(page, '/admin/settlements', /^Lập phiếu/, /^Lập phiếu/);
  const select = box.getByRole('combobox').first();
  await select.click();
  await expect(page.getByRole('listbox')).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('listbox')).toHaveCount(0);
  await expect(box).toBeVisible();

  await select.click();
  await page.getByRole('listbox').getByRole('option', { selected: false }).first().click();
  await page.keyboard.press('Escape');
  await expect(ask(page)).toBeVisible();
});

test('hai hộp thoại chồng nhau: Esc chỉ đóng hộp trên cùng', async ({ page }) => {
  const box = await open(page, '/admin/refunds', /^Phân xử/, /^Phân xử/);
  await box.locator('textarea').fill('abc');
  await page.keyboard.press('Escape');
  await expect(ask(page)).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(ask(page)).toBeHidden();
  await expect(box).toBeVisible();
  await expect(box.locator('textarea')).toHaveValue('abc');
  await expect(box.locator('textarea')).toBeFocused();
});

test('Tab ở hộp hỏi lại không lọt xuống hộp bên dưới', async ({ page }) => {
  const box = await open(page, '/admin/refunds', /^Phân xử/, /^Phân xử/);
  await box.locator('textarea').fill('abc');
  await page.keyboard.press('Escape');
  for (let i = 0; i < 5; i++) {
    await page.keyboard.press('Tab');
    expect(await ask(page).evaluate((el) => el.contains(document.activeElement))).toBe(true);
  }
});

test('đang gửi thì Esc và X không đóng được', async ({ page }) => {
  const box = await open(page, '/admin/refunds', /^Phân xử/, /^Phân xử/);
  await box.locator('textarea').fill('Đủ bằng chứng, hoàn tiền cho khách hàng.');
  // Dữ liệu giả trả lời sau vài trăm ms: giả lập nút đang quay để không phụ thuộc thời gian
  const submit = box
    .getByRole('button', { name: 'Ghi phán quyết' })
    .or(box.locator('button').last());
  await submit.first().evaluate((el) => el.setAttribute('aria-busy', 'true'));
  await page.keyboard.press('Escape');
  await box.getByRole('button', { name: 'Đóng', exact: true }).click();
  await expect(ask(page)).toHaveCount(0);
  await expect(box).toBeVisible();
});
