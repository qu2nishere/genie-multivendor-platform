// Hoa hồng riêng của shop (API 11.8; plan 2026-12-23 rà soát F05) — hàm thuần.

/** Khoảng thỏa thuận riêng 0–8 % (backend `ShopCommissionService`); mức ngành là 3,5–8 %. */
export const MAX_SHOP_RATE = 8;
export const MAX_REASON = 300;

export interface ShopCommission {
  shopId: number;
  shopName: string;
  /** Phần trăm; null = theo tỷ lệ ngành. */
  rate: number | null;
}

/** 0–8, tối đa 2 chữ số thập phân (dấu phẩy hoặc chấm); rỗng / sai → null. */
export function parseShopRate(raw: string): number | null {
  const s = raw.trim().replace(',', '.');
  if (!/^\d+(\.\d{1,2})?$/.test(s)) return null;
  const n = Number(s);
  return n <= MAX_SHOP_RATE ? n : null;
}

/** Từ khóa gửi server: dưới 2 ký tự thì xem danh sách shop đang có mức riêng. */
export const shopQuery = (raw: string): string => {
  const q = raw.trim();
  return q.length >= 2 ? q : '';
};
