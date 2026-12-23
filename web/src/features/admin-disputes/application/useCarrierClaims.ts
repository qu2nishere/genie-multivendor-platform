// Hàng thất lạc & đòi hãng (TanStack Query) — thao tác xong làm mới mọi truy vấn ['admin', …] (huy hiệu thanh bên).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { newIdempotencyKey } from '@/shared/api/idempotency';
import type { ClaimStatus } from '../domain/claim.types';
import { confirmClaim, dismissClaim, getClaim, listClaims } from '../infrastructure/claim.api';

const KEY = ['admin', 'carrier-claims'] as const;

export const useCarrierClaims = (status?: ClaimStatus) =>
  useQuery({ queryKey: [...KEY, status ?? 'ALL'], queryFn: () => listClaims(status) });

export const useCarrierClaim = (id: number | null) =>
  useQuery({
    queryKey: [...KEY, 'detail', id],
    queryFn: () => getClaim(id ?? 0),
    enabled: id != null,
  });

export type ClaimCommand =
  { kind: 'confirm'; id: number } | { kind: 'dismiss'; id: number; note: string };

export function useClaimCommand() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (c: ClaimCommand) =>
      c.kind === 'confirm'
        ? confirmClaim(c.id, newIdempotencyKey())
        : dismissClaim(c.id, c.note, newIdempotencyKey()),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }),
  });
}
