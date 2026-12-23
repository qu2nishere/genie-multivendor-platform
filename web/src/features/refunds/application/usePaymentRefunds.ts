// Khoản trả trùng / trả trễ của tôi (TanStack Query).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { RefundBankValues } from '../domain/refund.schema';
import { listMyPaymentRefunds, savePayoutAccount } from '../infrastructure/paymentRefund.api';

const KEY = ['me', 'payment-refunds'] as const;

export const useMyPaymentRefunds = () =>
  useQuery({ queryKey: KEY, queryFn: listMyPaymentRefunds, staleTime: 60_000 });

export function useSavePayoutAccount() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, values }: { id: number; values: RefundBankValues }) =>
      savePayoutAccount(id, values),
    onSuccess: () => qc.invalidateQueries({ queryKey: KEY }),
  });
}
