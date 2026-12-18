// Flash Sale đang chạy cho trang chủ / trang Flash Sale (API 5.16; UC-PRO-06; plan C6 D18, X09.01). Nối thật theo cờ
// `flash-sales`; mock trả `null` để trang dùng lưới sản phẩm Flash của dữ liệu mẫu như trước.
// Thẻ sản phẩm là DTO của feature `product` — tầng này không import feature khác (TS 5.2), nên trả thô;
// `ui/currentFlashSale.ts` (qua `application/currentFlashSale.ts`) map sang `ProductSummary` qua `fromCardDto`.
import { request } from '@/shared/api/http';
import { env, isMocked } from '@/shared/config/env';

export const FLASH_SALES_MOCKED = isMocked('flash-sales');

export interface CurrentFlashSaleDto {
  id: number;
  name: string;
  starts_at: string;
  ends_at: string;
  upcoming: boolean;
  /** `ProductCardDto` của feature `product` (giữ thô ở tầng này). */
  items: unknown[];
}

/** GET /public/flash-sales/current — `null` khi không có chiến dịch (ẩn khối) hoặc còn mock. Gọi được từ SSR. */
export async function fetchCurrentFlashSale(limit = 6): Promise<CurrentFlashSaleDto | null> {
  if (FLASH_SALES_MOCKED) return null;
  const baseUrl =
    typeof window === 'undefined'
      ? (env.INTERNAL_API_URL ?? env.PUBLIC_API_URL)
      : env.PUBLIC_API_URL;
  try {
    const d = (
      await request<CurrentFlashSaleDto | null>('/public/flash-sales/current', {
        auth: false,
        baseUrl,
        query: { limit },
      })
    ).data;
    return d ?? null;
  } catch {
    return null; // trang chủ không được hỏng vì khối Flash Sale
  }
}
