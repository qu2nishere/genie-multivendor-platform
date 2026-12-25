import { describe, expect, it } from 'vitest';
import { parseShopRate, shopQuery } from './shop-commission.rules';

describe('hoa hồng riêng của shop', () => {
  it('nhận 0–8 %, dấu phẩy hoặc chấm, tối đa 2 số lẻ', () => {
    expect(parseShopRate('0')).toBe(0);
    expect(parseShopRate(' 4,5 ')).toBe(4.5);
    expect(parseShopRate('8')).toBe(8);
    for (const bad of ['', '8,01', '-1', '3.123', 'abc', '3.'])
      expect(parseShopRate(bad)).toBeNull();
  });
  it('từ khóa dưới 2 ký tự coi như chưa tìm', () => {
    expect(shopQuery(' a ')).toBe('');
    expect(shopQuery(' Te ')).toBe('Te');
  });
});
