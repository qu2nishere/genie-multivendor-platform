// Hàm thuần màn "Hàng thất lạc và đòi hãng" (API_SPEC 11.19).
import type { CarrierClaim, ClaimCounts, ClaimKind, ClaimStatus } from './claim.types';

export const CLAIM_STATUSES: ClaimStatus[] = [
  'PENDING_REVIEW',
  'OPEN',
  'SETTLED',
  'WRITTEN_OFF',
  'DISMISSED',
];

export const CLAIM_KINDS: ClaimKind[] = ['LOST_OUTBOUND', 'LOST_RETURN', 'DELIVERED_DAMAGED'];

/** Hãng vận chuyển và tên hiển thị. */
export const CLAIM_CARRIERS: Record<string, string> = {
  GHN: 'GHN',
  GHTK: 'GHTK',
  VIETTEL_POST: 'ViettelPost',
  JNT_EXPRESS: 'J&T Express',
  GENIE_EXPRESS: 'Genie Express',
};

/** Chỉ khoản còn chờ xác minh mới xác nhận / bỏ qua được (server: 409 GNE-LOG-4093). */
export const canReview = (c: Pick<CarrierClaim, 'status'>): boolean =>
  c.status === 'PENDING_REVIEW';

/** Màu nhãn trạng thái. */
export const CLAIM_TONE: Record<
  ClaimStatus,
  'warning' | 'primary' | 'success' | 'neutral' | 'danger'
> = {
  PENDING_REVIEW: 'warning',
  OPEN: 'primary',
  SETTLED: 'success',
  WRITTEN_OFF: 'danger',
  DISMISSED: 'neutral',
};

export const emptyCounts = (): ClaimCounts => ({
  PENDING_REVIEW: 0,
  OPEN: 0,
  SETTLED: 0,
  WRITTEN_OFF: 0,
  DISMISSED: 0,
});

export function countClaims(rows: Pick<CarrierClaim, 'status'>[]): ClaimCounts {
  const c = emptyCounts();
  for (const r of rows) c[r.status] += 1;
  return c;
}
