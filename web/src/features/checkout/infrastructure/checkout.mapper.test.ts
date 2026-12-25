import { describe, expect, it } from 'vitest';
import type { CheckoutSessionDto } from './checkout.dto';
import { toCheckoutSession, toPayment } from './checkout.mapper';

// Khối payment của 6.10 / 6.11 sau C3: status + ảnh QR thật (plan C3 E08.05).
const base: CheckoutSessionDto = {
  id: 42,
  code: 'CS-1',
  status: 'PAYMENT_PENDING',
  payment_method: 'VIETQR',
  created_at: '2026-06-08T07:00:00Z',
  reservation_expires_at: '2026-06-08T07:15:00Z',
  orders: [],
  summary: { subtotal: 0, shipping_total: 0, discount_total: 0, coin_discount: 0, grand_total: 0 },
} as unknown as CheckoutSessionDto;

describe('checkout.mapper payment', () => {
  it('VietQR mang ảnh QR SePay và trạng thái giao dịch', () => {
    const s = toCheckoutSession({
      ...base,
      payment: {
        method: 'VIETQR',
        status: 'PENDING',
        vietqr: {
          bank_name: 'MB Bank',
          account_number: '0001234567890',
          account_name: 'GENIE',
          amount: 1_190_750,
          transfer_content: 'TR42',
          qr_payload: '000201…',
          qr_image_url: 'https://qr.sepay.vn/img?acc=0001234567890&bank=MB&amount=1190750&des=TR42',
          expires_at: '2026-06-08T07:15:00Z',
        },
      },
    });
    expect(s.paymentStatus).toBe('PENDING');
    expect(s.payment).toMatchObject({
      method: 'VIETQR',
      vietqr: { transferContent: 'TR42', qrImageUrl: expect.stringContaining('qr.sepay.vn') },
    });
  });

  it('VNPay thất bại giữ liên kết, trạng thái FAILED; thiếu status (mock) → null', () => {
    const failed = toCheckoutSession({
      ...base,
      payment_method: 'VNPAY',
      payment: { method: 'VNPAY', payment_url: 'https://sandbox.vnpayment.vn/x', status: 'FAILED' },
    });
    expect(failed.paymentStatus).toBe('FAILED');
    expect(toCheckoutSession({ ...base, payment: { method: 'COD' } }).paymentStatus).toBeNull();
    expect(toCheckoutSession(base).paymentStatus).toBeNull();
  });

  it('SePay giả lập → đánh dấu simulated để không hiện mã ngân hàng', () => {
    const p = toPayment({
      method: 'VIETQR',
      vietqr: {
        bank_name: 'MB',
        account_number: '1',
        account_name: 'A',
        amount: 1,
        transfer_content: 'TR1',
        qr_payload: 'GENIE-DEMO-TR1',
        qr_image_url: null,
        simulated: true,
        expires_at: '2026-06-08T14:37:00+07:00',
      },
    });
    expect(p).toMatchObject({ method: 'VIETQR', vietqr: { simulated: true } });
  });

  it('không có ảnh QR → không đặt qrImageUrl (UI vẽ từ payload)', () => {
    const p = toPayment({
      method: 'VIETQR',
      vietqr: {
        bank_name: 'B',
        account_number: '1',
        account_name: 'A',
        amount: 1,
        transfer_content: 'TR1',
        qr_payload: 'x',
        expires_at: '2026-06-08T07:15:00Z',
      },
    });
    expect(p && p.method === 'VIETQR' && 'qrImageUrl' in p.vietqr).toBe(false);
  });
});
