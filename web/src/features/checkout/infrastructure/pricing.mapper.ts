// 6.8 (server tính giảm giá) → ServerPricing; lựa chọn của UI → `vouchers` của 6.8 / 6.10 (plan C6 X08.01).
import type { DiscountSelection, ServerPricing } from '../domain/discount.types';
import { paymentOptions } from '../domain/checkout.rules';
import type { PaymentOption } from '../domain/checkout.types';
import type {
  PaymentOptionDto,
  PreviewDto,
  PreviewSelectionDto,
  PreviewVoucherRefDto,
} from './shipping.dto';

const ref = (r: PreviewVoucherRefDto | null | undefined) =>
  r ? { id: String(r.id), code: r.code, discount: r.discount } : null;

/** id voucher của UI là chuỗi; id không phải số (mã của mock) bị bỏ. */
const num = (id: string | null | undefined): number | null => {
  if (id == null) return null;
  const n = Number(id);
  return Number.isFinite(n) && n > 0 ? n : null;
};

export const toSelectionDto = (s: DiscountSelection): PreviewSelectionDto => ({
  platform_voucher_id: num(s.platform),
  freeship_voucher_id: num(s.freeship),
  shop_vouchers: Object.entries(s.shop)
    .map(([shopId, v]) => ({ shop_id: Number(shopId), voucher_id: num(v) }))
    .filter((x): x is { shop_id: number; voucher_id: number } => x.voucher_id != null),
});

export const fromSelectionDto = (d: PreviewSelectionDto | null | undefined): DiscountSelection => ({
  platform: d?.platform_voucher_id != null ? String(d.platform_voucher_id) : null,
  freeship: d?.freeship_voucher_id != null ? String(d.freeship_voucher_id) : null,
  shop: Object.fromEntries((d?.shop_vouchers ?? []).map((v) => [v.shop_id, String(v.voucher_id)])),
});

export const toPaymentOptions = (list: PaymentOptionDto[]): PaymentOption[] =>
  list.map((m) => ({
    method: m.method,
    available: m.is_available,
    minAmount: m.min_amount ?? null,
    coinReduction: m.coin_reduction_needed ?? null,
  }));

export function toServerPricing(d: PreviewDto): ServerPricing {
  const shopByShop: Record<number, number> = {};
  const shipCutByShop: Record<number, number> = {};
  const shipByShop: Record<number, number> = {};
  const freeByShop: Record<number, boolean> = {};
  const freeShipGapByShop: Record<number, number> = {};
  const estimatedShipByShop: Record<number, boolean> = {};
  const selectedCarrierByShop: Record<number, string> = {};
  const carriersByShop: ServerPricing['carriersByShop'] = {};
  const platformByItem: Record<number, number> = {};
  const lineTotalByItem: Record<number, number> = {};
  const flashByItem: ServerPricing['flashByItem'] = {};
  const shopVoucherByShop: ServerPricing['shopVoucherByShop'] = {};
  const appliedShop: Record<number, string> = {};
  for (const s of d.shops) {
    shopByShop[s.shop.id] = s.shop_discount ?? 0;
    shipCutByShop[s.shop.id] = s.freeship_discount ?? 0;
    shipByShop[s.shop.id] = s.shipping_fee ?? 0;
    freeByShop[s.shop.id] = !!s.is_free_shipping_by_shop;
    const gap = (s.free_ship_threshold ?? 0) - (s.subtotal ?? 0);
    if (gap > 0 && !s.is_free_shipping_by_shop) freeShipGapByShop[s.shop.id] = gap;
    estimatedShipByShop[s.shop.id] = !!s.is_estimated_fee;
    if (s.selected_carrier) selectedCarrierByShop[s.shop.id] = s.selected_carrier;
    carriersByShop[s.shop.id] = (s.carriers ?? []).map((c) => ({
      carrier: c.carrier,
      fee: c.fee,
      baseFee: c.base_fee,
      estimatedDays: c.estimated_days,
      estimated: !!c.is_estimated,
      selected: !!c.is_selected,
    }));
    const sv = ref(s.shop_voucher);
    if (sv) {
      shopVoucherByShop[s.shop.id] = sv;
      appliedShop[s.shop.id] = sv.id;
    }
    for (const i of s.items ?? []) {
      platformByItem[i.cart_item_id] = i.platform_discount ?? 0;
      lineTotalByItem[i.cart_item_id] = i.line_total ?? i.unit_price * i.quantity;
      if (i.flash_sale)
        flashByItem[i.cart_item_id] = {
          price: i.flash_sale.flash_price,
          remaining: i.flash_sale.remaining,
          endsAt: i.flash_sale.ends_at,
        };
    }
  }
  const sum = d.summary;
  const platform = ref(d.vouchers_applied?.platform);
  const freeship = ref(d.vouchers_applied?.freeship);
  return {
    subtotal: sum?.subtotal ?? 0,
    shipping: sum?.shipping_total ?? 0,
    platformDiscount: sum?.platform_discount ?? 0,
    freeshipDiscount: sum?.freeship_discount ?? 0,
    shopDiscount: sum?.shop_discount ?? 0,
    coinDiscount: sum?.coin_discount ?? 0,
    total: sum?.grand_total ?? 0,
    shopByShop,
    shipCutByShop,
    shipByShop,
    freeByShop,
    freeShipGapByShop,
    estimatedShipByShop,
    selectedCarrierByShop,
    carriersByShop,
    platformByItem,
    lineTotalByItem,
    flashByItem,
    applied: { platform: platform?.id ?? null, freeship: freeship?.id ?? null, shop: appliedShop },
    shopVoucherByShop,
    platformVoucher: platform,
    freeshipVoucher: freeship,
    best: d.best_selection
      ? {
          isCurrentBest: d.best_selection.is_current_best,
          extraSaving: d.best_selection.extra_saving,
          selection: fromSelectionDto(d.best_selection.vouchers),
        }
      : null,
    coins: {
      balance: d.coins?.balance ?? 0,
      maxUsable: d.coins?.max_usable ?? 0,
      applied: d.coins?.applied ?? 0,
    },
    warnings: (d.warnings ?? []).map((w) => ({
      voucherId: String(w.voucher_id),
      code: w.code,
      reason: w.reason,
      message: w.message,
    })),
    capped: d.capped ?? false,
    paymentMethods: d.payment_methods
      ? toPaymentOptions(d.payment_methods)
      : paymentOptions(sum?.grand_total ?? 0, sum?.coin_discount ?? 0),
  };
}
