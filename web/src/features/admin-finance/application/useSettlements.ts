// Tất toán (TanStack Query) — lập / hủy phiếu xong làm mới mọi truy vấn ['admin', …].
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { newIdempotencyKey } from '@/shared/api/idempotency';
import { usePagedQuery } from '@/shared/hooks/usePagedQuery';
import { SETTLEMENT_KINDS, SETTLEMENT_STATUSES } from '../domain/settlement.rules';
import type { SettlementInput } from '../domain/settlement.types';
import {
  cancelSettlement,
  createSettlement,
  getBalances,
  listCarrierPayables,
  listSettlements,
} from '../infrastructure/settlement.api';

const KEY = ['admin', 'finance', 'settlements'] as const;

export const useSettlementBalances = () =>
  useQuery({ queryKey: [...KEY, 'balances'], queryFn: getBalances });

export const useSettlements = () =>
  usePagedQuery({
    queryKey: [...KEY, 'list'],
    queryFn: listSettlements,
    filters: { kind: ['', ...SETTLEMENT_KINDS], status: ['', ...SETTLEMENT_STATUSES] },
  });

export const useCarrierPayables = (carrier: string | null) =>
  useQuery({
    queryKey: [...KEY, 'payables', carrier],
    queryFn: () => listCarrierPayables(carrier ?? ''),
    enabled: carrier != null,
  });

function useAdminMutation<A, R>(fn: (a: A) => Promise<R>) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }),
  });
}

export const useCreateSettlement = () =>
  useAdminMutation((input: SettlementInput) => createSettlement(input, newIdempotencyKey()));
export const useCancelSettlement = () => useAdminMutation((id: number) => cancelSettlement(id));
