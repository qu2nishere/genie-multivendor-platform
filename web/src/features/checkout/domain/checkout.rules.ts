// Quy tắc trang thanh toán — TS thuần (plan G10.16, G10.19).
import {
  HOLD_MINUTES,
  PAYMENT_METHODS,
  type CheckoutSession,
  type PaymentMethod,
  type PaymentOption,
} from './checkout.types';
import type { DiscountSelection } from './discount.types';

/** Hạn giữ chỗ tính từ lúc bắt đầu (ms epoch). */
export const holdDeadline = (startedAt: number): number => startedAt + HOLD_MINUTES * 60_000;

/** Số giây còn lại tới hạn (không âm). */
export const secondsLeft = (deadline: number, now: number = Date.now()): number =>
  Math.max(0, Math.ceil((deadline - now) / 1000));

/** Nhãn nút đặt hàng theo phương thức (prototype: "Đặt hàng & thanh toán VNPAY"…). */
export const placeLabelKey = (m: PaymentMethod): string =>
  m === 'COD'
    ? 'checkout.place.cod'
    : m === 'VIETQR'
      ? 'checkout.place.vietqr'
      : 'checkout.place.vnpay';

/** Mức tối thiểu khi giá do client tính (chế độ mock); API thật trả mức của server trong `payment_methods`. */
const CLIENT_MIN_AMOUNT: Record<PaymentMethod, number | null> = {
  VNPAY: 5_000,
  VIETQR: 1_000,
  COD: null,
};

/** Phương thức dùng được theo tổng tiền cả phiên; `coinsApplied` = số Điểm đang dùng (còn bớt được). */
export function paymentOptions(total: number, coinsApplied: number): PaymentOption[] {
  return PAYMENT_METHODS.map((method) => {
    const minAmount = CLIENT_MIN_AMOUNT[method];
    const missing = (minAmount ?? 0) - total;
    return {
      method,
      available: missing <= 0,
      minAmount,
      coinReduction: missing > 0 && coinsApplied >= missing ? missing : null,
    };
  });
}

/** Phương thức đang chọn còn dùng được không; không → bỏ chọn, khách tự chọn lại (không tự chuyển sang COD). */
export const keepMethod = (
  method: PaymentMethod | null,
  options: readonly PaymentOption[],
): PaymentMethod | null =>
  options.some((o) => o.method === method && !o.available) ? null : method;

/** Phương thức giữ tiền qua Genie (VNPay, VietQR) — COD trả tiền cho người giao. */
export const isEscrowed = (m: PaymentMethod): boolean => m !== 'COD';

/**
 * Dòng giỏ bị loại khi đặt hàng: vừa hết hàng (409 GNE-INV-4090) hoặc không còn bán (404 GNE-CAT-4042 — sản phẩm bị ẩn,
 * shop bị đình chỉ; plan 2026-12-24 SL01.04).
 */
export function rejectedIds(details: unknown): number[] {
  if (!details || typeof details !== 'object') return [];
  const d = details as {
    out_of_stock_cart_item_ids?: unknown;
    unavailable_cart_item_ids?: unknown;
  };
  const ids = d.unavailable_cart_item_ids ?? d.out_of_stock_cart_item_ids;
  return Array.isArray(ids) ? ids.filter((x): x is number => Number.isInteger(x)) : [];
}

/**
 * Lỗi 422 `cart_item_ids` (API 6.10): có dòng đã rời giỏ — thường vì đã đặt ở lần trước rồi quay lại trang Thanh toán
 * cũ (nút Back / thẻ khác). Khi đó tải lại giỏ để bỏ dòng cũ thay vì báo "Dữ liệu không hợp lệ".
 */
export const hasStaleCartItems = (fieldErrors: readonly { field: string }[]): boolean =>
  fieldErrors.some((f) => f.field === 'cart_item_ids');

/** Lỗi 422 GNE-VCH-4221 khi đặt hàng → id voucher vừa hết hiệu lực (`details.voucher_id`; plan C6 D11). */
export function droppedVoucherId(details: unknown): string | null {
  if (!details || typeof details !== 'object') return null;
  const id = (details as { voucher_id?: unknown }).voucher_id;
  return typeof id === 'number' || (typeof id === 'string' && id) ? String(id) : null;
}

/** Bỏ một voucher khỏi lựa chọn (mọi tầng). */
export function withoutVoucher(s: DiscountSelection, voucherId: string): DiscountSelection {
  const shop: Record<number, string> = {};
  for (const [k, v] of Object.entries(s.shop)) if (v !== voucherId) shop[Number(k)] = v;
  return {
    platform: s.platform === voucherId ? null : s.platform,
    freeship: s.freeship === voucherId ? null : s.freeship,
    shop,
  };
}

/** Kết quả hiển thị ở /checkout/result (chỉ đọc trạng thái, không đổi đơn — TS 10.3). */
export type ResultView = 'success' | 'pending' | 'failed';
export function resultView(
  s: Pick<CheckoutSession, 'status' | 'paymentMethod'> & {
    paymentStatus?: CheckoutSession['paymentStatus'];
  },
): ResultView {
  if (s.status === 'COMPLETED') return 'success';
  if (s.status === 'FAILED' || s.status === 'EXPIRED' || s.status === 'CANCELLED') return 'failed';
  // Cổng báo thất bại / khách hủy: phiên vẫn chờ (giữ hàng) nhưng lượt trả tiền này đã hỏng → màn "Thanh toán lại"
  if (s.paymentStatus === 'FAILED' || s.paymentStatus === 'EXPIRED') return 'failed';
  return 'pending';
}

/** Mã đơn TR-yyyyMMdd-NNNNNN theo ngày giờ Việt Nam (R11). */
export function orderCode(date: Date, seq: number): string {
  const vn = new Date(date.getTime() + 7 * 3_600_000);
  const ymd = vn.toISOString().slice(0, 10).replace(/-/g, '');
  return `TR-${ymd}-${String(seq).padStart(6, '0')}`;
}
