// Hoa hồng riêng của shop (TanStack Query) — plan 2026-12-23 rà soát F05.
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { changeShopCommission, listShopCommissions } from '../infrastructure/shop-commission.api';

const KEY = ['admin', 'finance', 'shop-commission'] as const;

export const useShopCommissions = (q: string, page: number) =>
  useQuery({
    queryKey: [...KEY, q, page],
    queryFn: () => listShopCommissions(q, page),
    placeholderData: keepPreviousData,
  });

export function useChangeShopCommission() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (a: { shopId: number; rate: number | null; reason: string }) =>
      changeShopCommission(a.shopId, a.rate, a.reason),
    onSuccess: () => qc.invalidateQueries({ queryKey: KEY }),
  });
}
