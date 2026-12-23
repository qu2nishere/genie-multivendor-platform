// Phản hồi POST /me/checkout/preview (API 6.8) — snake_case. Phần phí ship (plan C2 O06.06) + phần giảm giá voucher / Điểm /
// Flash Sale (plan C6 D2–D9, D16). Mock đọc ship_fee / free_ship_from của shop mẫu.
export interface ShipPolicyDto {
  shop_id: number;
  shipping_fee: number;
  free_ship_from: number | null;
}

export interface PreviewVoucherRefDto {
  id: number;
  code: string;
  discount: number;
}

export interface PreviewItemDto {
  cart_item_id: number;
  variant_id: number;
  unit_price: number;
  quantity: number;
  /** Thành tiền dòng (đã tính 1 đơn vị giá Flash Sale nếu có). */
  line_total?: number;
  shop_discount?: number;
  platform_discount: number;
  coin_discount?: number;
  flash_sale?: { flash_price: number; quantity: number; remaining: number; ends_at: string } | null;
  is_available: boolean;
  unavailable_reason: string | null;
}

export interface PreviewCarrierOptionDto {
  carrier: string;
  fee: number;
  base_fee: number;
  estimated_days: number;
  is_estimated: boolean;
  is_selected: boolean;
}

/** Phương thức thanh toán ở mức tiền hiện tại (6.8, 6.10–6.12). */
export interface PaymentOptionDto {
  method: 'VNPAY' | 'VIETQR' | 'COD';
  is_available: boolean;
  reason: string | null;
  min_amount: number | null;
  coin_reduction_needed: number | null;
}

/** Khối shop của phản hồi 6.8. */
export interface PreviewShopDto {
  shop: { id: number; name: string };
  items?: PreviewItemDto[];
  subtotal: number;
  shipping_fee: number | null;
  base_shipping_fee: number | null;
  free_ship_threshold: number | null;
  is_free_shipping_by_shop: boolean;
  is_estimated_fee: boolean;
  selected_carrier?: string | null;
  carriers?: PreviewCarrierOptionDto[];
  shop_voucher?: PreviewVoucherRefDto | null;
  shop_discount?: number;
  freeship_discount?: number;
  platform_discount?: number;
  coin_discount?: number;
  total?: number;
}

export interface PreviewSelectionDto {
  platform_voucher_id: number | null;
  freeship_voucher_id: number | null;
  shop_vouchers: { shop_id: number; voucher_id: number }[];
}

export interface PreviewDto {
  shops: PreviewShopDto[];
  vouchers_applied?: {
    platform: PreviewVoucherRefDto | null;
    freeship: PreviewVoucherRefDto | null;
  } | null;
  best_selection?: {
    is_current_best: boolean;
    extra_saving: number;
    vouchers: PreviewSelectionDto | null;
  } | null;
  coins?: { balance: number; max_usable: number; applied: number } | null;
  warnings?: { voucher_id: number; code: string | null; reason: string; message: string }[];
  capped?: boolean;
  payment_methods?: PaymentOptionDto[];
  summary?: {
    subtotal: number;
    shipping_total: number;
    platform_discount: number;
    freeship_discount: number;
    shop_discount: number;
    coin_discount: number;
    grand_total: number;
    order_count: number;
    item_count: number;
  };
}

/** Thân 6.8 khi tính giảm giá ở server: `vouchers` bỏ trống = server tự chọn bộ tốt nhất. */
export interface PreviewRequestDto {
  cart_item_ids: number[];
  address_id: number | null;
  vouchers?: PreviewSelectionDto;
  use_coins?: boolean;
  /** Dùng tối đa chừng này Điểm. */
  coin_limit?: number;
  carriers?: { shop_id: number; carrier: string }[];
}
