// Khuyến mãi của shop (API_SPEC 10.7; prototype VendorPages.jsx Promo, VoucherFormModal).
/** `FREESHIP` chỉ còn ở voucher sàn và mã cũ của shop (đọc được, không tạo mới). */
export type DiscountType = 'PERCENTAGE' | 'FIXED' | 'FREESHIP';
export type VoucherStatus = 'ACTIVE' | 'SCHEDULED' | 'ENDED' | 'DISABLED';
export type VoucherScope = 'ALL' | 'CATEGORY' | 'PRODUCT';

/** Phạm vi shop của voucher freeship sàn (API 11.14 `vendor_scope`). */
export type VendorScope = 'ALL' | 'SELECTED' | 'EXCLUDED';
export interface ShopRef {
  id: number;
  name: string;
}

export interface ShopVoucher {
  id: number;
  code: string;
  discountType: DiscountType;
  discountValue: number | null;
  maxDiscount: number | null;
  minOrderValue: number;
  usage: { used: number; limit: number };
  status: VoucherStatus;
  validTo: string;
}

export interface VoucherSummary {
  activeCount: number;
  usageThisMonth: number;
  revenueThisMonth: number;
}

/** `$ShopVoucherInput` — ngày dạng "YYYY-MM-DD" ở form, đổi sang ISO khi gửi. */
export interface VoucherInput {
  code: string;
  discountType: DiscountType;
  discountValue: number | null;
  maxDiscount: number | null;
  minOrderValue: number | null;
  usageLimit: number | null;
  usagePerUser: number | null;
  budget: number | null;
  validFrom: string;
  validTo: string;
  scope: VoucherScope;
  categoryIds: number[];
  productIds: number[];
  excludedCategoryIds: number[];
  /** Trường server đang khóa theo trạng thái (API 10.7 — `locked_fields`, snake_case); chỉ có khi đọc chi tiết. */
  lockedFields?: string[];
  /** Mốc ISO gốc của `valid_from` / `valid_to` (chỉ khi sửa) — giữ nguyên giờ nếu ngày không đổi. */
  validFromIso?: string;
  validToIso?: string;
}

export interface FlashCampaign {
  id: number;
  name: string;
  startsAt: string;
  endsAt: string;
  registrationDeadline: string;
  maxItemsPerShop: number;
  registeredCount: number;
}

export interface EligibleProduct {
  productId: number;
  name: string;
  referencePrice: number;
  maxFlashPrice: number;
  stock: number;
}

export interface FlashItem {
  id: number;
  productId: number;
  name: string;
  flashPrice: number;
  flashStock: number;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
}
