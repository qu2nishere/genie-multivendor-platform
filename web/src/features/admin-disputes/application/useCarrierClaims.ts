// Hàng thất lạc & đòi hãng (TanStack Query) — thao tác xong làm mới mọi truy vấn ['admin', …] (huy hiệu thanh bên).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { newIdempotencyKey } from '@/shared/api/idempotency';
import { usePagedQuery } from '@/shared/hooks/usePagedQuery';
import { CLAIM_CARRIERS, CLAIM_KINDS, CLAIM_STATUSES } from '../domain/claim.rules';
import {
  confirmClaim,
  dismissClaim,
  getClaim,
  listClaims,
  listOpenClaims,
  writeOffClaim,
} from '../infrastructure/claim.api';

const KEY = ['admin', 'carrier-claims'] as const;

export const useCarrierClaims = () =>
  usePagedQuery({
    queryKey: [...KEY, 'list'],
    queryFn: ({ page, size, filters }) => listClaims(filters, { page, size }),
    filters: {
      tab: CLAIM_STATUSES,
      kind: ['', ...CLAIM_KINDS],
      carrier: ['', ...Object.keys(CLAIM_CARRIERS)],
    },
  });

/** Mọi khoản đòi còn mở — phân bổ tiền đền ở màn Tất toán. */
export const useOpenCarrierClaims = (enabled: boolean) =>
  useQuery({ queryKey: [...KEY, 'open'], queryFn: listOpenClaims, enabled });

export const useCarrierClaim = (id: number | null) =>
  useQuery({
    queryKey: [...KEY, 'detail', id],
    queryFn: () => getClaim(id ?? 0),
    enabled: id != null,
  });

export type ClaimCommand =
  | { kind: 'confirm'; id: number }
  | { kind: 'dismiss'; id: number; note: string }
  | { kind: 'write_off'; id: number; reason: string };

export function useClaimCommand() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (c: ClaimCommand) =>
      c.kind === 'confirm'
        ? confirmClaim(c.id, newIdempotencyKey())
        : c.kind === 'dismiss'
          ? dismissClaim(c.id, c.note, newIdempotencyKey())
          : writeOffClaim(c.id, c.reason, newIdempotencyKey()),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }),
  });
}
