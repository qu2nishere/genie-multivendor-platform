// Hàng thất lạc & đòi hãng (API_SPEC 11.19). Cờ thật: PUBLIC_REAL_API=…,carrier-claims.
import { api, getPage } from '@/shared/api/http';
import { mockDelay, mockFail } from '@/shared/api/mock';
import { adminCarrierClaimsStore, type MockCarrierClaim } from '@/shared/api/mock/admin';
import { isMocked } from '@/shared/config/env';
import { countClaims, emptyCounts } from '../domain/claim.rules';
import type {
  CarrierClaim,
  CarrierClaimDetail,
  ClaimCounts,
  ClaimStatus,
} from '../domain/claim.types';
import type { CarrierClaimDetailDto, CarrierClaimRowDto } from './claim.dto';
import { toCarrierClaim, toCarrierClaimDetail } from './claim.mapper';

const MOCK = isMocked('carrier-claims');

export interface ClaimList {
  items: CarrierClaim[];
  counts: ClaimCounts;
}

export async function listClaims(status?: ClaimStatus): Promise<ClaimList> {
  if (MOCK) {
    await mockDelay(150);
    const all = adminCarrierClaimsStore.get();
    return {
      items: all.filter((c) => !status || c.claim.status === status).map(toCarrierClaim),
      counts: countClaims(all.map((c) => ({ status: c.claim.status }))),
    };
  }
  const res = await getPage<CarrierClaimRowDto, CarrierClaim>(
    '/admin/carrier-claims',
    toCarrierClaim,
    { query: { status, size: 100 } },
  );
  const counts = (res.summary as { counts?: Partial<ClaimCounts> } | undefined)?.counts;
  return { items: res.items, counts: { ...emptyCounts(), ...counts } };
}

export async function getClaim(id: number): Promise<CarrierClaimDetail> {
  if (MOCK) {
    await mockDelay(120);
    const c = adminCarrierClaimsStore.get().find((x) => x.claim.id === id);
    if (!c) mockFail('GNE-SYS-4040', { status: 404 });
    return toCarrierClaimDetail(c);
  }
  return toCarrierClaimDetail(await api.get<CarrierClaimDetailDto>(`/admin/carrier-claims/${id}`));
}

function patchMock(id: number, fn: (c: MockCarrierClaim) => MockCarrierClaim): void {
  const rows = adminCarrierClaimsStore.get();
  const c = rows.find((x) => x.claim.id === id);
  if (!c) mockFail('GNE-SYS-4040', { status: 404 });
  if (c.claim.status !== 'PENDING_REVIEW') mockFail('GNE-LOG-4093');
  adminCarrierClaimsStore.set(rows.map((x) => (x.claim.id === id ? fn(x) : x)));
}

export async function confirmClaim(id: number, idempotencyKey: string): Promise<void> {
  if (MOCK) {
    await mockDelay(250);
    patchMock(id, (c) => ({
      ...c,
      claim: {
        ...c.claim,
        status: 'OPEN',
        advanced_amount: c.preview.platform_advance,
        outstanding_amount: c.preview.platform_advance,
      },
      order: {
        ...c.order,
        status: c.claim.kind === 'LOST_OUTBOUND' ? 'CANCELLED' : c.order.status,
      },
    }));
    return;
  }
  await api.post(`/admin/carrier-claims/${id}/confirm`, undefined, { idempotencyKey });
}

export async function dismissClaim(
  id: number,
  note: string,
  idempotencyKey: string,
): Promise<void> {
  if (MOCK) {
    await mockDelay(250);
    patchMock(id, (c) => ({ ...c, claim: { ...c.claim, status: 'DISMISSED', note } }));
    return;
  }
  await api.post(`/admin/carrier-claims/${id}/dismiss`, { note }, { idempotencyKey });
}

/** Hãng không đền: chấp nhận mất phần còn lại (API 11.19 write-off — PROCESS_PAYOUT). */
export async function writeOffClaim(
  id: number,
  reason: string,
  idempotencyKey: string,
): Promise<void> {
  if (MOCK) {
    await mockDelay(200);
    const rows = adminCarrierClaimsStore.get();
    const c = rows.find((x) => x.claim.id === id);
    if (!c || c.claim.status !== 'OPEN') mockFail('GNE-LOG-4093');
    adminCarrierClaimsStore.set(
      rows.map((x) =>
        x.claim.id === id
          ? {
              ...x,
              claim: { ...x.claim, status: 'WRITTEN_OFF', note: reason, outstanding_amount: 0 },
            }
          : x,
      ),
    );
    return;
  }
  await api.post(`/admin/carrier-claims/${id}/write-off`, { reason }, { idempotencyKey });
}
