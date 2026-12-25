import { describe, expect, it } from 'vitest';
import { variantOf } from './order.mapper';

describe('variantOf', () => {
  it('giữ tên biến thể và SKU', () => {
    expect(variantOf({ variant_name: 'Đen / 42', sku: 'GIAY-42' })).toEqual({
      variant: 'Đen / 42',
      sku: 'GIAY-42',
    });
  });
  it('server trả SKU thay tên: không hiện hai lần', () => {
    expect(variantOf({ variant_name: 'GIAY-42', sku: 'GIAY-42' })).toEqual({
      variant: '',
      sku: 'GIAY-42',
    });
  });
  it('thiếu cả hai', () => {
    expect(variantOf({ variant_name: null })).toEqual({ variant: '', sku: '' });
  });
});
