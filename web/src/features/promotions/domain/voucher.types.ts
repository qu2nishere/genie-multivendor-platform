// Voucher 3 tầng: sàn / shop / freeship (prototype data.jsx VOUCHERS). Quy tắc tính giảm ở G10.09.
export type VoucherKind = 'platform' | 'shop' | 'freeship';
export type VoucherType = 'FIXED' | 'PERCENT' | 'FREESHIP';
export type VoucherStatus = 'active' | 'upcoming' | 'used' | 'expired';

export interface Voucher {
  id: string;
  code: string;
  kind: VoucherKind;
  shopId: number | null;
  amountLabel: string;
  label: string;
  conditionLabel: string;
  type: VoucherType;
  value: number;
  cap: number | null;
  minOrder: number;
  categories: string[] | null;
  excluded: string[] | null;
  validFrom: string;
  expiresAt: string;
  scopeLabel: string;
  sponsorLabel: string;
  content: string;
  saved: boolean;
  status: VoucherStatus;
  usedCount: number;
  usageLimit: number;
  /** Mã đơn lần dùng gần nhất (Kho — "Đã sử dụng"). */
  usedOrderCode?: string | null;
}

/** Một voucher trong Voucher Picker khi server tính (API 6.9 — plan C6 D7). */
export interface ApplicableVoucher {
  voucher: Voucher;
  eligible: boolean;
  /** Mã lý do (`NO_MATCHING_ITEMS`, `MIN_ORDER_NOT_MET`, …) — dịch qua `checkout.voucher.reason.*`. */
  reason: string | null;
  /** Câu tiếng Việt server ghép sẵn (có số tiền còn thiếu). */
  message: string | null;
  /** Số giảm ước tính nếu chọn mã này thay vào bộ đang chọn. */
  estimated: number;
  best: boolean;
}

/** Phạm vi gọi Picker phía server: dòng giỏ + địa chỉ đang chọn. */
export interface PickerScope {
  cartItemIds: number[];
  addressId: number | null;
  /** Hãng vận chuyển khách đang chọn theo shop — để số giảm phí ship khớp trang thanh toán. */
  carriers?: Record<number, string>;
  /** Dấu vết số lượng / phân loại / đơn giá để làm mới danh sách mã khả dụng khi giỏ thay đổi. */
  revision?: string;
}
