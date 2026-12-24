// Lệnh hoàn trả trùng / trả trễ còn chờ (TanStack Query) — thao tác xong làm mới mọi truy vấn ['admin', …].
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { usePagedQuery } from '@/shared/hooks/usePagedQuery';
import {
  executePaymentRefund,
  listPendingPaymentRefunds,
  markPaymentRefundTransferred,
} from '../infrastructure/paymentRefund.api';

export const usePendingPaymentRefunds = () =>
  usePagedQuery({
    queryKey: ['admin', 'payment-refunds'],
    queryFn: listPendingPaymentRefunds,
    pageKey: 'rpage',
  });

export function usePaymentRefundAction() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (a: { kind: 'execute' | 'transferred'; id: number }) =>
      a.kind === 'execute' ? executePaymentRefund(a.id) : markPaymentRefundTransferred(a.id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }),
  });
}
