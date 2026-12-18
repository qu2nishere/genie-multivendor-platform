// Giảm giá do server tính ở Giỏ / Thanh toán (API 6.8 — plan C6 X08.01). Giữ kết quả trước trong lúc tính lại để số tiền
// không nhấp nháy khi khách đổi mã / bật Điểm.
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import type { ServerPricing } from '../domain/discount.types';
import { previewPricing, type PricingRequest } from '../infrastructure/shipping.api';

export const serverPricingKey = (r: PricingRequest | null) => ['checkout', 'pricing', r] as const;

export function useServerPricing(r: PricingRequest | null) {
  return useQuery<ServerPricing>({
    queryKey: serverPricingKey(r),
    queryFn: () => previewPricing(r as PricingRequest),
    enabled: !!r && r.cartItemIds.length > 0,
    placeholderData: keepPreviousData,
    staleTime: 15_000,
  });
}
