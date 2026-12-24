import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { usePagedQuery } from '@/shared/hooks/usePagedQuery';
import { TX_TYPES } from '../domain/wallet.rules';
import {
  createWithdrawal,
  exportTransactions,
  getWallet,
  initialLedgerMonth,
  listTransactions,
} from '../infrastructure/wallet.api';

export { exportTransactions, initialLedgerMonth };

const KEY = ['seller', 'wallet'] as const;

export const useWallet = () => useQuery({ queryKey: KEY, queryFn: getWallet });

export const useLedger = () => {
  const month = initialLedgerMonth();
  return usePagedQuery({
    queryKey: [...KEY, 'tx', month],
    queryFn: ({ page, size, filters }) =>
      listTransactions(
        { month: filters.month || month, type: filters.type || null, q: filters.q },
        { page, size },
      ),
    filters: { month: null, type: ['', ...TX_TYPES], q: null },
  });
};

/** Rút tiền xong làm mới ví + Tổng quan (Tiền của shop). */
export function useWithdraw() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { amount: number; proof: { challengeId: string; code: string } }) =>
      createWithdrawal(v.amount, v.proof),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['seller'] }),
  });
}
