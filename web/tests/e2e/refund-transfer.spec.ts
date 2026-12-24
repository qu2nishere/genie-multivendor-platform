// E2E chuyển khoản tay khi VNPay từ chối hoàn (UC-SUP-04 1a): hệ thống hỏi VNPay không ra thì nhân viên phải tự kiểm trên cổng,
// ghi lại kết quả và xác nhận thì mới tạo được lệnh chuyển khoản.
import { expect, test } from '@playwright/test';

const FAILED = {
  id: 910,
  code: 'RFN-0910',
  order: { id: 9100, code: 'TR-20261224-000910', payment_method: 'VNPAY' },
  customer: { id: 7, name: 'Trần Thị Mai' },
  shop: { id: 15, name: 'TechZone Official' },
  reason_code: 'DEFECTIVE',
  amount: 389000,
  status: 'REFUNDED',
  opened_at: '2026-12-20T10:00:00+07:00',
  customer_evidence: [],
  shop_evidence: [],
  refund_account: null,
  escrow: { id: 5910, status: 'DISPUTED' },
  refund: {
    id: 810,
    gateway: 'VNPAY',
    original_transaction_id: '14712345',
    gateway_refund_id: null,
    amount: 389000,
    status: 'FAILED',
    created_at: '2026-12-21T09:00:00+07:00',
    manual_transfer: null,
    failure_reason: '99',
  },
  verdict: null,
};

test('VNPay không trả lời → bắt buộc ghi kết quả tự kiểm rồi mới chuyển khoản tay', async ({
  page,
  context,
  baseURL,
}) => {
  await context.addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL! }]);
  await context.addInitScript((row) => {
    sessionStorage.setItem('genie.popup.seen', '1');
    if (!sessionStorage.getItem('genie.mock.admin.disputes')) {
      sessionStorage.setItem('genie.mock.admin.disputes', JSON.stringify([row]));
    }
  }, FAILED);
  await page.goto('/admin/refunds', { waitUntil: 'networkidle' });
  await page.getByRole('button', { name: 'Chuyển khoản tay' }).click();

  const box = page.getByRole('dialog', { name: 'Hoàn tiền bằng chuyển khoản' });
  await box.getByLabel(/^Số tài khoản/).fill('0071000006712');
  await box.getByLabel(/chủ tài khoản/i).fill('TRAN THI MAI');
  await expect(box.getByRole('alert')).toHaveCount(0);
  await box.getByRole('button', { name: 'Tạo lệnh chuyển khoản' }).click();

  const check = box.getByRole('alert').filter({ hasText: 'cổng VNPay' });
  await expect(check).toContainText('14712345');
  const submit = box.getByRole('button', { name: 'Đã kiểm, tạo lệnh chuyển khoản' });
  await submit.click();
  await expect(box.getByText('Ghi kết quả kiểm, 10–500 ký tự')).toBeVisible();
  await expect(box.getByText('Cần xác nhận đã kiểm trên trang quản lý của VNPay')).toBeVisible();

  await check.getByRole('textbox').fill('Cổng VNPay ghi chưa hoàn, xem lúc 10:30');
  await check.getByText('Tôi đã kiểm trên trang quản lý của VNPay').click();
  await submit.click();
  await expect(box).toBeHidden();
  await expect(page.getByText(/^TRRF/)).toBeVisible();
});
