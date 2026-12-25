// Giảm giá do SERVER tính ở Giỏ / Thanh toán (API 6.8 — plan C6 X08.01): voucher 3 tầng + Điểm + giá Flash Sale.
// Cùng hình dạng lựa chọn với bộ tính phía client (promotions VoucherSelection: id voucher dạng chuỗi).

import type { PaymentOption } from './checkout.types';

export interface DiscountSelection {
  platform: string | null;
  freeship: string | null;
  /** shop_id → id voucher shop. */
  shop: Record<number, string>;
}

export interface AppliedVoucherRef {
  id: string;
  code: string;
  discount: number;
}

/** Lý do voucher đã chọn bị bỏ (6.8 `warnings`, 6.9 `ineligible_reason`). */
export interface DiscountWarning {
  voucherId: string;
  code: string | null;
  reason: string;
  message: string;
}

export interface CarrierOption {
  carrier: string;
  fee: number;
  baseFee: number;
  estimatedDays: number;
  estimated: boolean;
  selected: boolean;
}

export interface ServerPricing {
  subtotal: number;
  shipping: number;
  platformDiscount: number;
  freeshipDiscount: number;
  shopDiscount: number;
  coinDiscount: number;
  total: number;
  /** Giảm voucher shop theo shop_id. */
  shopByShop: Record<number, number>;
  /** Giảm phí ship (freeship sàn) theo shop_id. */
  shipCutByShop: Record<number, number>;
  /** Phí ship khách trả theo shop_id (từ API 6.8 `shipping_fee`). */
  shipByShop: Record<number, number>;
  /** Shop tự miễn phí vận chuyển theo shop_id (`is_free_shipping_by_shop`). */
  freeByShop: Record<number, boolean>;
  /** Số tiền hàng còn thiếu để shop miễn ship theo shop_id; không có khóa = shop không đặt ngưỡng hoặc đã đạt. */
  freeShipGapByShop: Record<number, number>;
  /** Phí ship tạm tính theo shop_id (`is_estimated_fee`). */
  estimatedShipByShop: Record<number, boolean>;
  /** Hãng vận chuyển đang được chọn theo shop_id (`selected_carrier`). */
  selectedCarrierByShop: Record<number, string>;
  /** Danh sách các hãng vận chuyển shop hỗ trợ theo shop_id (`carriers`). */
  carriersByShop: Record<number, CarrierOption[]>;
  /** Giảm voucher sàn theo cart_item_id. */
  platformByItem: Record<number, number>;
  /** Thành tiền dòng theo cart_item_id (đã tính giá Flash Sale). */
  lineTotalByItem: Record<number, number>;
  /** Giá Flash Sale của dòng (1 đơn vị) theo cart_item_id. */
  flashByItem: Record<number, { price: number; remaining: number; endsAt: string }>;
  applied: DiscountSelection;
  shopVoucherByShop: Record<number, AppliedVoucherRef>;
  platformVoucher: AppliedVoucherRef | null;
  freeshipVoucher: AppliedVoucherRef | null;
  best: { isCurrentBest: boolean; extraSaving: number; selection: DiscountSelection } | null;
  coins: { balance: number; maxUsable: number; applied: number };
  warnings: DiscountWarning[];
  /** Tổng giảm Shop + Sàn đã chạm trần 85% ở ít nhất một dòng. */
  capped: boolean;
  /** Phương thức thanh toán dùng được với tổng tiền này. */
  paymentMethods: PaymentOption[];
}
