import { describe, expect, it } from 'vitest';
import {
  droppedVoucherId,
  hasStaleCartItems,
  holdDeadline,
  isEscrowed,
  keepMethod,
  orderCode,
  rejectedIds,
  paymentOptions,
  placeLabelKey,
  resultView,
  secondsLeft,
  withoutVoucher,
} from './checkout.rules';

describe('checkout.rules', () => {
  it('giữ chỗ 15 phút, đếm ngược không âm', () => {
    const start = Date.parse('2026-11-13T08:00:00Z');
    const end = holdDeadline(start);
    expect(secondsLeft(end, start)).toBe(900);
    expect(secondsLeft(end, start + 62_500)).toBe(838);
    expect(secondsLeft(end, end + 5000)).toBe(0);
  });

  it('nhãn nút đặt hàng và giữ tiền theo phương thức', () => {
    expect(placeLabelKey('VNPAY')).toBe('checkout.place.vnpay');
    expect(placeLabelKey('VIETQR')).toBe('checkout.place.vietqr');
    expect(placeLabelKey('COD')).toBe('checkout.place.cod');
    expect(isEscrowed('COD')).toBe(false);
    expect(isEscrowed('VIETQR')).toBe(true);
  });

  it('khóa phương thức dưới mức tối thiểu: VNPay từ 5.000, VietQR từ 1.000, COD không đặt mức', () => {
    const open = (total: number) =>
      paymentOptions(total, 0)
        .filter((o) => o.available)
        .map((o) => o.method);
    expect(open(5_000)).toEqual(['VNPAY', 'VIETQR', 'COD']);
    expect(open(4_999)).toEqual(['VIETQR', 'COD']);
    expect(open(1_000)).toEqual(['VIETQR', 'COD']);
    expect(open(999)).toEqual(['COD']);
  });

  it('gợi ý bớt đúng số Điểm còn thiếu, không đủ Điểm thì không gợi ý', () => {
    expect(paymentOptions(3_000, 3_000)[0].coinReduction).toBe(2_000);
    expect(paymentOptions(3_000, 1_999)[0].coinReduction).toBeNull();
    expect(paymentOptions(9_000, 3_000)[0].coinReduction).toBeNull();
  });

  it('phương thức vừa bị khóa → bỏ chọn, không tự đổi sang phương thức khác', () => {
    expect(keepMethod('VNPAY', paymentOptions(3_000, 0))).toBeNull();
    expect(keepMethod('VIETQR', paymentOptions(3_000, 0))).toBe('VIETQR');
    expect(keepMethod(null, paymentOptions(9_000, 0))).toBeNull();
  });

  it('đọc dòng bị loại từ lỗi GNE-INV-4090 và GNE-CAT-4042', () => {
    expect(rejectedIds({ out_of_stock_cart_item_ids: [7001, 'x', 7002] })).toEqual([7001, 7002]);
    expect(rejectedIds({ unavailable_cart_item_ids: [7003] })).toEqual([7003]);
    expect(rejectedIds(null)).toEqual([]);
    expect(rejectedIds({})).toEqual([]);
  });

  it('nhận ra lỗi dòng giỏ đã rời giỏ (422 cart_item_ids)', () => {
    expect(hasStaleCartItems([{ field: 'cart_item_ids' }])).toBe(true);
    expect(hasStaleCartItems([{ field: 'address_id' }])).toBe(false);
    expect(hasStaleCartItems([])).toBe(false);
  });

  it('trang kết quả chỉ đọc trạng thái phiên', () => {
    expect(resultView({ status: 'COMPLETED', paymentMethod: 'VNPAY' })).toBe('success');
    expect(resultView({ status: 'FAILED', paymentMethod: 'VNPAY' })).toBe('failed');
    expect(resultView({ status: 'EXPIRED', paymentMethod: 'VIETQR' })).toBe('failed');
    expect(resultView({ status: 'PAYMENT_PENDING', paymentMethod: 'VIETQR' })).toBe('pending');
    // C3: IPN báo thất bại → phiên còn giữ hàng nhưng màn kết quả là "thất bại — thanh toán lại"
    expect(
      resultView({ status: 'PAYMENT_PENDING', paymentMethod: 'VNPAY', paymentStatus: 'FAILED' }),
    ).toBe('failed');
    expect(
      resultView({ status: 'PAYMENT_PENDING', paymentMethod: 'VNPAY', paymentStatus: 'PENDING' }),
    ).toBe('pending');
    expect(
      resultView({ status: 'COMPLETED', paymentMethod: 'VIETQR', paymentStatus: 'SUCCESS' }),
    ).toBe('success');
  });

  it('mã đơn theo ngày Việt Nam', () => {
    expect(orderCode(new Date('2026-06-08T18:30:00Z'), 201)).toBe('TR-20260609-000201');
    expect(orderCode(new Date('2026-06-08T07:22:00Z'), 44)).toBe('TR-20260608-000044');
  });

  it('lỗi GNE-VCH-4221 → bỏ đúng voucher vừa hết hiệu lực (plan C6 D11)', () => {
    expect(droppedVoucherId({ voucher_id: 7, reason: 'OUT_OF_QUOTA' })).toBe('7');
    expect(droppedVoucherId(null)).toBeNull();
    const sel = { platform: '7', freeship: '2', shop: { 15: '7', 16: '3' } };
    expect(withoutVoucher(sel, '7')).toEqual({ platform: null, freeship: '2', shop: { 16: '3' } });
  });
});
