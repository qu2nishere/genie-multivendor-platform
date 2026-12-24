// Giao dịch ngân hàng chưa khớp (TanStack Query) — khớp lại xong làm mới mọi truy vấn ['admin', …].
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { newIdempotencyKey } from '@/shared/api/idempotency';
import { usePagedQuery } from '@/shared/hooks/usePagedQuery';
import { listAllUnmatched, listUnmatched, rematch } from '../infrastructure/bank.api';

export const useUnmatchedBankTransactions = () =>
  usePagedQuery({
    queryKey: ['admin', 'finance', 'bank-transactions'],
    queryFn: ({ page, size, filters }) =>
      listUnmatched({ page, size, type: filters.type || undefined }),
    filters: { type: ['', 'IN', 'OUT'] },
  });

/** Mọi giao dịch tiền vào chưa khớp — ô chọn khi lập phiếu tất toán. */
export const useIncomingBankTransactions = (enabled: boolean) =>
  useQuery({
    queryKey: ['admin', 'finance', 'bank-transactions', 'all-in'],
    queryFn: () => listAllUnmatched({ type: 'IN' }),
    enabled,
  });

export function useRematch() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => rematch(id, newIdempotencyKey()),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }),
  });
}
