import { api } from '@/shared/api/http';
import { mockDelay } from '@/shared/api/mock';
import { SEED_SHOPS } from '@/shared/api/mock/seed';
import { isMocked } from '@/shared/config/env';
import type { DiscountSelection, ServerPricing } from '../domain/discount.types';
import type { ShipPolicy } from '../domain/shipping.rules';
import { toSelectionDto, toServerPricing } from './pricing.mapper';
import type { PreviewDto, PreviewRequestDto, PreviewShopDto, ShipPolicyDto } from './shipping.dto';

/** Giỏ / thanh toán nối API thật khi `PUBLIC_REAL_API` có `checkout` (plan C2 O06.06). */
const CHECKOUT_MOCK = isMocked('checkout');

/**
 * Giảm giá do server tính (voucher 3 tầng + Điểm + Flash Sale — chuỗi C6): `checkout` thật + cờ `checkout-vouchers`
 * (plan C6 D20). Khi bật, Giỏ / Thanh toán lấy số từ 6.8 và Voucher Picker từ 6.9 thay cho bộ tính phía client.
 */
export const SERVER_DISCOUNTS = !CHECKOUT_MOCK && !isMocked('checkout-vouchers');

/**
 * Voucher / Điểm hiện được khi chạy mock hoàn toàn (bộ tính phía client) hoặc server tính giảm giá (C6). Nối `checkout`
 * thật mà chưa bật `checkout-vouchers` → server không nhận mã → giao diện ẩn ô Voucher / Điểm (API 6.8, plan C2 D2).
 */
export const DISCOUNTS_ENABLED = CHECKOUT_MOCK || SERVER_DISCOUNTS;

const toPolicy = (d: ShipPolicyDto): ShipPolicy => ({
  fee: d.shipping_fee,
  freeFrom: d.free_ship_from,
});

/** Khối shop 6.8 → chính sách phí: dùng phí khách trả thực tế khi không miễn phí toàn bộ (shop có thể bù phần món SELLER). */
export const toPreviewPolicy = (d: PreviewShopDto): ShipPolicy => ({
  fee: d.is_free_shipping_by_shop
    ? (d.base_shipping_fee ?? d.shipping_fee ?? 0)
    : (d.shipping_fee ?? d.base_shipping_fee ?? 0),
  freeFrom: d.free_ship_threshold,
  estimated: d.is_estimated_fee,
});

/** Dòng giỏ cần báo phí (thật) — mọi dòng còn mua được + địa chỉ đang chọn (null = địa chỉ mặc định). */
export interface ShipQuoteScope {
  cartItemIds: number[];
  addressId: number | null;
  /** Hãng vận chuyển khách chọn theo shop_id (chỉ dùng ở trang Thanh toán). */
  carriers?: Record<number, string>;
  /** Dấu vết số lượng / phân loại / đơn giá — đổi số lượng hoặc biến thể sẽ làm mới cache báo giá server. */
  revision?: string;
}

function toCarriersDto(
  carriers: Record<number, string> | undefined,
): { shop_id: number; carrier: string }[] | undefined {
  if (!carriers) return undefined;
  const list = Object.entries(carriers)
    .filter(([, c]) => !!c)
    .map(([shopId, carrier]) => ({ shop_id: Number(shopId), carrier }));
  return list.length > 0 ? list : undefined;
}

/**
 * Phí ship của các shop. Mock: phí cố định của shop mẫu. Thật: POST /me/checkout/preview (6.8) với các dòng giỏ —
 * thay cho GET /public/shops/shipping-policies (đã bỏ khỏi spec, handoff dòng 44).
 */
export async function getShipPolicies(
  shopIds: number[],
  scope?: ShipQuoteScope,
): Promise<Record<number, ShipPolicy>> {
  if (!shopIds.length) return {};
  if (CHECKOUT_MOCK) {
    await mockDelay(80);
    return Object.fromEntries(
      SEED_SHOPS.filter((s) => shopIds.includes(s.id)).map((s) => [
        s.id,
        toPolicy({ shop_id: s.id, shipping_fee: s.ship_fee, free_ship_from: s.free_ship_from }),
      ]),
    );
  }
  if (!scope || !scope.cartItemIds.length) return {};
  const carriersDto = toCarriersDto(scope.carriers);
  const r = await api.post<PreviewDto>('/me/checkout/preview', {
    cart_item_ids: scope.cartItemIds,
    address_id: scope.addressId,
    ...(carriersDto ? { carriers: carriersDto } : {}),
  });
  return Object.fromEntries(r.shops.map((d) => [d.shop.id, toPreviewPolicy(d)]));
}

/** Đầu vào tính giá ở server: dòng giỏ + địa chỉ + lựa chọn (`null` = để server chọn bộ tốt nhất) + có dùng Điểm. */
export interface PricingRequest extends ShipQuoteScope {
  selection: DiscountSelection | null;
  useCoins: boolean;
  coinLimit?: number | null;
}

/** POST /me/checkout/preview (6.8) — số tiền, phân bổ, bộ mã đã áp, bộ tốt nhất, Điểm (plan C6 X08.01). */
export async function previewPricing(r: PricingRequest): Promise<ServerPricing> {
  const carriersDto = toCarriersDto(r.carriers);
  const body: PreviewRequestDto = {
    cart_item_ids: r.cartItemIds,
    address_id: r.addressId,
    use_coins: r.useCoins,
    ...(r.useCoins && r.coinLimit != null ? { coin_limit: r.coinLimit } : {}),
    ...(r.selection ? { vouchers: toSelectionDto(r.selection) } : {}),
    ...(carriersDto ? { carriers: carriersDto } : {}),
  };
  return toServerPricing(await api.post<PreviewDto>('/me/checkout/preview', body));
}
