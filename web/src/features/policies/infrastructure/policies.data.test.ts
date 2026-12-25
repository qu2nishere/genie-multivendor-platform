import { describe, expect, it } from 'vitest';
import { LOGGED_IN_COOKIE } from '@/shared/auth/session';
import { LANG_COOKIE } from '@/shared/lib/locale';
import { allPolicySlugs, getPolicy } from './policies.api';

// Trang chính sách phải khớp Policy_Voucher_Commission_Escrow_Refund.md và Policy_Thanh_Toan_Toi_Thieu.md.
const html = (slug: string) => getPolicy(slug)?.html ?? '';

describe('nội dung trang chính sách', () => {
  it('COD là phương thức được hỗ trợ', () => {
    expect(html('cod')).toContain('Genie hỗ trợ');
    expect(html('cod')).not.toContain('KHÔNG');
  });

  it('trả hàng: shop 48 giờ, khách không trả phí ship, VNPay 3 - 15 ngày', () => {
    const h = html('returns');
    expect(h).toContain('48 giờ');
    expect(h).not.toContain('24 giờ');
    expect(h).toContain('không phải trả phí gửi hàng trả lại');
    expect(h).toContain('3 - 15 ngày làm việc');
    expect(h).toContain('chưa hỗ trợ trả hàng vì đổi ý');
  });

  it('shop không bàn giao hàng: trễ 7 ngày thì đơn tự hủy (policy 10.7)', () => {
    expect(html('shipping')).toContain('trễ đủ <strong>7 ngày</strong> thì đơn tự hủy');
    expect(html('help-center')).toContain('trễ đủ 7 ngày');
  });

  it('hàng giả hoàn 100%, không hứa bồi thường gấp đôi', () => {
    expect(html('consumer-protection')).toContain('hoàn 100% tiền của phần hàng khiếu nại');
    expect(html('consumer-protection')).not.toContain('200%');
  });

  it('vận chuyển: đủ ba cách miễn ship, không còn giao hỏa tốc', () => {
    const h = html('shipping');
    for (const s of ['Shop miễn ship theo đơn', 'Sản phẩm shop trả ship', 'Mã giảm phí ship'])
      expect(h).toContain(s);
    expect(h).not.toContain('hỏa tốc');
    expect((h.match(/<th>/g) ?? []).length).toBe(5);
  });

  it('bỏ trang tuyển dụng, đường dẫn cũ trỏ về trang giới thiệu', () => {
    expect(allPolicySlugs()).not.toContain('careers');
    expect(getPolicy('careers')?.slug).toBe('about');
  });

  it('cookie: chỉ kể cookie website thật sự đặt', () => {
    const h = html('cookie-policy');
    for (const name of [LOGGED_IN_COOKIE, LANG_COOKIE]) expect(h).toContain(`<code>${name}</code>`);
    expect(h).not.toMatch(/Google Analytics|Facebook/);
  });

  it('mã freeship chỉ do Genie phát hành', () => {
    expect(html('buying-guide')).toContain('Chỉ do Genie phát hành');
  });

  it('VNPay từ 5.000₫', () => {
    expect(html('vnpay-vietqr')).toContain('5.000₫');
  });

  it('hoa hồng: ví dụ cộng trừ đúng', () => {
    const h = html('commission-rates');
    expect(390_000 - Math.round(390_000 * 0.035) - 30_000).toBe(346_350);
    expect(h).toContain('346.350₫');
    expect(h).not.toContain('Doanh thu tịnh');
    expect(h).not.toContain('Tối đa 3 lần rút');
  });

  it('điều khoản người bán: đúng các thời hạn đang chạy, không còn chỉ số phạt bịa', () => {
    const h = html('seller-terms');
    for (const s of ['24 giờ', '48 giờ', '7 ngày', '100.000₫']) expect(h).toContain(s);
    expect(h).not.toMatch(/điểm uy tín|97%|95%|Hộ chiếu/);
  });

  it('flash sale: giảm ít nhất 15%, không bán quảng cáo', () => {
    expect(html('advertising-policy')).toContain('ít nhất <strong>15%</strong>');
    expect(html('advertising-policy')).not.toMatch(/LazAds|CPC|30 ngày/);
  });

  it('ví shop: nêu thứ tự thu phí ship trả hàng và ghi nợ', () => {
    expect(html('thanh-toan-dam-bao-vendor-policy')).toContain('ghi nợ');
  });
});
