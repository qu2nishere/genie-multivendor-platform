// Giao dịch ngân hàng chưa khớp (TanStack Query) — khớp lại xong làm mới mọi truy vấn ['admin', …].
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { newIdempotencyKey } from '@/shared/api/idempotency';
import { listUnmatched, rematch, type BankQuery } from '../infrastructure/bank.api';

export const useUnmatchedBankTransactions = (q: BankQuery) =>
  useQuery({
    queryKey: ['admin', 'finance', 'bank-transactions', q],
    queryFn: () => listUnmatched(q),
  });

export function useRematch() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => rematch(id, newIdempotencyKey()),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }),
  });
}
