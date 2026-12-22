import { describe, expect, it } from 'vitest';
import { toPlaceOrderDto } from './checkout.mapper';
import { fromSelectionDto, toSelectionDto, toServerPricing } from './pricing.mapper';
import { toPreviewPolicy } from './shipping.api';
import type { PreviewDto } from './shipping.dto';

// Phản hồi 6.8 khi server tính voucher 3 tầng + Điểm + Flash Sale (plan C6 X08.03).
const dto: PreviewDto = {
  shops: [
    {
      shop: { id: 15, name: 'TechZone' },
      items: [
        {
          cart_item_id: 7001,
          variant_id: 101,
          unit_price: 200_000,
          quantity: 2,
          line_total: 380_000,
          shop_discount: 47_500,
          platform_discount: 20_000,
          coin_discount: 700,
          flash_sale: {
            flash_price: 180_000,
            quantity: 1,
            remaining: 4,
            ends_at: '2026-12-12T02:00:00+07:00',
          },
          is_available: true,
          unavailable_reason: null,
        },
      ],
      subtotal: 380_000,
      shipping_fee: 15_000,
      base_shipping_fee: 15_000,
      free_ship_threshold: null,
      is_free_shipping_by_shop: false,
      is_estimated_fee: false,
      selected_carrier: 'GHTK',
      carriers: [
        {
          carrier: 'GHTK',
          fee: 13_000,
          base_fee: 13_000,
          estimated_days: 3,
          is_estimated: false,
          is_selected: true,
        },
        {
          carrier: 'GHN',
          fee: 15_000,
          base_fee: 15_000,
          estimated_days: 2,
          is_estimated: false,
          is_selected: false,
        },
      ],
      shop_voucher: { id: 3, code: 'TECH50', discount: 47_500 },
      shop_discount: 47_500,
      freeship_discount: 10_000,
      platform_discount: 20_000,
      coin_discount: 700,
      total: 316_800,
    },
  ],
  vouchers_applied: { platform: { id: 1, code: 'GENIE30K', discount: 20_000 }, freeship: null },
  best_selection: {
    is_current_best: false,
    extra_saving: 5_000,
    vouchers: {
      platform_voucher_id: 5,
      freeship_voucher_id: 2,
      shop_vouchers: [{ shop_id: 15, voucher_id: 3 }],
    },
  },
  coins: { balance: 1_000, max_usable: 156_250, applied: 700 },
  warnings: [{ voucher_id: 9, code: 'OLD', reason: 'EXPIRED', message: 'Mã đã hết hạn.' }],
  capped: false,
  payment_methods: [
    {
      method: 'VNPAY',
      is_available: false,
      reason: 'BELOW_MIN_AMOUNT',
      min_amount: 400_000,
      coin_reduction_needed: 500,
    },
    {
      method: 'COD',
      is_available: true,
      reason: null,
      min_amount: null,
      coin_reduction_needed: null,
    },
  ],
  summary: {
    subtotal: 380_000,
    shipping_total: 15_000,
    platform_discount: 20_000,
    freeship_discount: 10_000,
    shop_discount: 47_500,
    coin_discount: 700,
    grand_total: 316_800,
    order_count: 1,
    item_count: 1,
  },
};

describe('pricing.mapper', () => {
  it('đọc tổng, phân bổ theo shop / dòng, giá Flash, mã đã áp và bộ tốt nhất', () => {
    const p = toServerPricing(dto);
    expect(p.total).toBe(316_800);
    expect(p.shopByShop[15]).toBe(47_500);
    expect(p.shipCutByShop[15]).toBe(10_000);
    expect(p.shipByShop[15]).toBe(15_000);
    expect(p.freeByShop[15]).toBe(false);
    expect(p.estimatedShipByShop[15]).toBe(false);
    expect(p.selectedCarrierByShop[15]).toBe('GHTK');
    expect(p.carriersByShop[15]).toHaveLength(2);
    expect(p.carriersByShop[15][0]).toMatchObject({ carrier: 'GHTK', fee: 13_000, selected: true });
    expect(p.platformByItem[7001]).toBe(20_000);
    expect(p.lineTotalByItem[7001]).toBe(380_000);
    expect(p.flashByItem[7001].price).toBe(180_000);
    expect(p.applied).toEqual({ platform: '1', freeship: null, shop: { 15: '3' } });
    expect(p.best).toEqual({
      isCurrentBest: false,
      extraSaving: 5_000,
      selection: { platform: '5', freeship: '2', shop: { 15: '3' } },
    });
    expect(p.coins).toEqual({ balance: 1_000, maxUsable: 156_250, applied: 700 });
    // mức tối thiểu lấy của server, không dùng số viết sẵn ở client
    expect(p.paymentMethods).toEqual([
      { method: 'VNPAY', available: false, minAmount: 400_000, coinReduction: 500 },
      { method: 'COD', available: true, minAmount: null, coinReduction: null },
    ]);
    expect(p.warnings[0]).toMatchObject({ voucherId: '9', reason: 'EXPIRED' });
  });

  it('lựa chọn ⇄ vouchers của API: id số, bỏ mã của mock', () => {
    expect(
      toSelectionDto({ platform: '1', freeship: 'FREESHIP30', shop: { 15: '3', 16: 'X' } }),
    ).toEqual({
      platform_voucher_id: 1,
      freeship_voucher_id: null,
      shop_vouchers: [{ shop_id: 15, voucher_id: 3 }],
    });
    expect(fromSelectionDto(null)).toEqual({ platform: null, freeship: null, shop: {} });
  });

  it('đặt hàng gửi id số khi server tính giảm giá', () => {
    const input = {
      cartItemIds: [7001],
      addressId: 1,
      vouchers: { platformId: '1', freeshipId: null, shop: [{ shopId: 15, voucherId: '3' }] },
      useCoins: true,
      notes: [],
      carriers: [{ shopId: 15, carrier: 'GHTK' }],
      paymentMethod: 'COD' as const,
      returnUrl: 'http://localhost/checkout/result',
    };
    const placedDto = toPlaceOrderDto(input, true, true);
    expect(placedDto.vouchers).toEqual({
      platform_voucher_id: 1,
      freeship_voucher_id: null,
      shop_vouchers: [{ shop_id: 15, voucher_id: 3 }],
    });
    expect(placedDto.carriers).toEqual([{ shop_id: 15, carrier: 'GHTK' }]);
    expect(toPlaceOrderDto(input, true, false).vouchers?.platform_voucher_id).toBe('1');
    expect(toPlaceOrderDto(input, false).vouchers).toBeNull();
  });

  it('báo số tiền còn thiếu để shop miễn ship', () => {
    const gapOf = (threshold: number | null, free = false) =>
      toServerPricing({
        ...dto,
        shops: [
          { ...dto.shops[0], free_ship_threshold: threshold, is_free_shipping_by_shop: free },
        ],
      }).freeShipGapByShop;
    expect(gapOf(400_000)).toEqual({ 15: 20_000 });
    expect(gapOf(380_000, true)).toEqual({});
    expect(gapOf(null)).toEqual({});
  });

  it('chính sách phí từ 6.8 ưu tiên shipping_fee thực khách trả khi shop bù một phần', () => {
    expect(
      toPreviewPolicy({
        ...dto.shops[0],
        shipping_fee: 22_001,
        base_shipping_fee: 33_590,
        free_ship_threshold: null,
        is_free_shipping_by_shop: false,
      }),
    ).toEqual({ fee: 22_001, freeFrom: null, estimated: false });
    expect(
      toPreviewPolicy({
        ...dto.shops[0],
        shipping_fee: 0,
        base_shipping_fee: 33_590,
        free_ship_threshold: 0,
        is_free_shipping_by_shop: true,
      }),
    ).toEqual({ fee: 33_590, freeFrom: 0, estimated: false });
  });
});
