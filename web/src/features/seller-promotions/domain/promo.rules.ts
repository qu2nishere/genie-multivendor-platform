// Quy tắc khuyến mãi: sinh mã, giá Flash tối đa (thấp hơn ít nhất 15% giá 30 ngày), kiểm suất Flash,
// thao tác theo trạng thái voucher.
import type { EligibleProduct, ShopVoucher, VoucherStatus } from './promo.types';

const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
/** Mã 8 ký tự, bỏ ký tự dễ nhầm (O/0, I/1) — nút "Tự tạo" (prototype genCode). */
export function genCode(rand: () => number = Math.random): string {
  let s = '';
  for (let i = 0; i < 8; i += 1) s += CODE_CHARS[Math.floor(rand() * CODE_CHARS.length)];
  return s;
}

export const CODE_RE = /^[A-Z0-9]{6,12}$/;
export const normalizeCode = (v: string): string =>
  v
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
    .slice(0, 12);

/** Giá Flash tối đa = 85% giá tham chiếu (làm tròn xuống). */
export const maxFlashPrice = (referencePrice: number): number => Math.floor(referencePrice * 0.85);

export type FlashIssue = 'price' | 'stock';
export function flashIssues(
  p: Pick<EligibleProduct, 'maxFlashPrice' | 'stock'>,
  price: number | null,
  stock: number | null,
): FlashIssue[] {
  const out: FlashIssue[] = [];
  if (!price || price <= 0 || price > p.maxFlashPrice) out.push('price');
  if (!stock || stock <= 0 || stock > p.stock) out.push('stock');
  return out;
}

/** Trường form (camelCase) ← tên trường API (snake_case) cho lỗi 422 / `locked_fields`. */
const FIELD_MAP = {
  title: 'title',
  code: 'code',
  discount_type: 'discountType',
  discount_value: 'discountValue',
  max_discount: 'maxDiscount',
  min_order_value: 'minOrderValue',
  usage_limit: 'usageLimit',
  usage_per_user: 'usagePerUser',
  budget: 'budget',
  valid_from: 'validFrom',
  valid_to: 'validTo',
  scope: 'scope',
  category_ids: 'categoryIds',
  product_ids: 'productIds',
  excluded_category_ids: 'excludedCategoryIds',
  vendor_scope: 'vendorScope',
  vendor_ids: 'vendors',
  excluded_vendor_ids: 'excludedVendors',
} as const;
export type VoucherField = (typeof FIELD_MAP)[keyof typeof FIELD_MAP];

export const voucherFieldOf = (apiField: string): VoucherField | null =>
  (FIELD_MAP as Record<string, VoucherField>)[apiField] ?? null;

/** Tập trường form bị khóa từ `locked_fields` (phạm vi khóa thì khóa cả 3 tập ngành / sản phẩm). */
export function lockedKeys(apiFields: readonly string[]): Set<string> {
  const out = new Set<string>();
  for (const f of apiFields) {
    const k = voucherFieldOf(f);
    if (k) out.add(k);
  }
  return out;
}

/** Ngày "YYYY-MM-DD" của form → ISO giờ VN; bắt đầu HÔM NAY thì gửi thời điểm hiện tại (API không nhận quá khứ). */
export function voucherStartIso(day: string, today: string, now: Date = new Date()): string {
  if (!day) return '';
  return day === today ? now.toISOString() : `${day}T00:00:00+07:00`;
}

/**
 * Form chỉ giữ NGÀY; khi sửa mà ngày không đổi thì gửi lại đúng mốc ISO gốc — nếu không, giờ bị đổi (00:00 / bây giờ)
 * khiến server coi là đổi thời gian của voucher đang chạy (409 GNE-VCH-4094). Lỗi phát hiện khi chạy thật V09.04.
 */
export function keepOriginalIso(
  day: string,
  originalIso: string | null | undefined,
  dayOfIso: (iso: string) => string,
  fallback: string,
): string {
  return originalIso && day && dayOfIso(originalIso) === day ? originalIso : fallback;
}

export type VoucherAction = 'EDIT' | 'DUPLICATE' | 'DISABLE';
export function voucherActions(s: VoucherStatus): VoucherAction[] {
  if (s === 'ACTIVE') return ['EDIT', 'DUPLICATE', 'DISABLE'];
  if (s === 'SCHEDULED') return ['EDIT', 'DUPLICATE'];
  return ['DUPLICATE'];
}

export const usagePercent = (v: Pick<ShopVoucher, 'usage'>): number =>
  v.usage.limit > 0 ? Math.min(100, (v.usage.used / v.usage.limit) * 100) : 0;

export const V_TONE: Record<VoucherStatus, string> = {
  ACTIVE: 'text-mint-600 bg-mint-50',
  SCHEDULED: 'text-blue-600 bg-blue-50',
  ENDED: 'text-muted bg-surface-sunken',
  DISABLED: 'text-muted bg-surface-sunken',
};
