// Flash Sale đang chạy cho trang chủ (API 5.16; UC-PRO-06; plan C6 D18, X09.01) — map DTO thẻ sản phẩm
// sang `ProductSummary` ở tầng ui vì chỉ tầng này được import feature `product` (TS 5.2).
import { fromCardDto, type ProductCardDto, type ProductSummary } from '@/features/product';
import { fetchCurrentFlashSale } from '../application/currentFlashSale';

export interface CurrentFlashSale {
  id: number;
  name: string;
  startsAt: string;
  endsAt: string;
  /** Chưa mở (mở trong 24 giờ tới) — đồng hồ đếm tới giờ mở. */
  upcoming: boolean;
  /** Thẻ sản phẩm: `price` = giá Flash, `originalPrice` = giá thường, `flash` = đã bán / tổng suất. */
  items: ProductSummary[];
}

/** `null` khi không có chiến dịch (ẩn khối), lỗi mạng hoặc còn mock. Gọi được từ SSR. */
export async function getCurrentFlashSale(limit = 6): Promise<CurrentFlashSale | null> {
  const d = await fetchCurrentFlashSale(limit);
  if (!d) return null;
  return {
    id: d.id,
    name: d.name,
    startsAt: d.starts_at,
    endsAt: d.ends_at,
    upcoming: d.upcoming,
    items: (d.items as ProductCardDto[]).map(fromCardDto),
  };
}
