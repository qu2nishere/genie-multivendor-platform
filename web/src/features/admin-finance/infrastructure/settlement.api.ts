// Tất toán (API_SPEC 11.21). Cờ thật: PUBLIC_REAL_API=…,settlements. Mock: số dư cố định + lịch sử trong phiên.
import { api, getPage } from '@/shared/api/http';
import { mockDelay, mockFail, mockState, paginatePage } from '@/shared/api/mock';
import type { Page, PageRequest } from '@/shared/api/types';
import { isMocked } from '@/shared/config/env';
import type {
  CarrierPayable,
  Settlement,
  SettlementBalances,
  SettlementInput,
  SettlementKind,
  SettlementStatus,
} from '../domain/settlement.types';

const MOCK = isMocked('settlements');

interface SettlementDto {
  id: number;
  code: string;
  kind: Settlement['kind'];
  counterparty: string;
  settled_amount: number;
  bank_amount: number;
  difference_amount: number;
  difference_reason: string | null;
  status: Settlement['status'];
  created_at: string;
  posted_at: string | null;
  transfer: { content: string; amount: number } | null;
  items: { order_id: number | null; carrier_claim_id: number | null; amount: number }[];
  entries: { account: string; debit: number; credit: number }[];
}

const toSettlement = (d: SettlementDto): Settlement => ({
  id: d.id,
  code: d.code,
  kind: d.kind,
  counterparty: d.counterparty,
  settledAmount: d.settled_amount,
  bankAmount: d.bank_amount,
  differenceAmount: d.difference_amount,
  differenceReason: d.difference_reason,
  status: d.status,
  createdAt: d.created_at,
  postedAt: d.posted_at,
  transfer: d.transfer,
  items: (d.items ?? []).map((i) => ({
    orderId: i.order_id,
    carrierClaimId: i.carrier_claim_id,
    amount: i.amount,
  })),
  entries: d.entries ?? [],
});

const balancesStore = mockState<SettlementBalances>('admin.settlement-balances', () => ({
  gatewayClearing: 1_590_000,
  shippingPayable: 125_000,
  carrierClaimReceivable: 748_700,
  customerRefundPayable: 0,
}));
const historyStore = mockState<SettlementDto[]>('admin.settlements', () => []);

export async function getBalances(): Promise<SettlementBalances> {
  if (MOCK) {
    await mockDelay(80);
    return balancesStore.get();
  }
  const d = await api.get<{
    gateway_clearing: number;
    shipping_payable: number;
    carrier_claim_receivable: number;
    customer_refund_payable: number;
  }>('/admin/settlements/balances');
  return {
    gatewayClearing: d.gateway_clearing,
    shippingPayable: d.shipping_payable,
    carrierClaimReceivable: d.carrier_claim_receivable,
    customerRefundPayable: d.customer_refund_payable,
  };
}

export async function listSettlements({
  page,
  size,
  filters: f,
}: PageRequest & {
  filters: { kind: SettlementKind | ''; status: SettlementStatus | '' };
}): Promise<Page<Settlement>> {
  if (MOCK) {
    await mockDelay(100);
    const rows = historyStore
      .get()
      .filter((s) => (!f.kind || s.kind === f.kind) && (!f.status || s.status === f.status));
    return paginatePage(rows.map(toSettlement), { page, size });
  }
  return getPage<SettlementDto, Settlement>('/admin/settlements', toSettlement, {
    query: { kind: f.kind || undefined, status: f.status || undefined, page, size },
  });
}

export async function listCarrierPayables(carrier: string): Promise<CarrierPayable[]> {
  if (MOCK) {
    await mockDelay(100);
    return carrier === 'GHN'
      ? [
          { orderId: 9150, orderCode: 'TR-20260601-000150', owed: 30_000 },
          { orderId: 9161, orderCode: 'TR-20260602-000161', owed: 15_000 },
        ]
      : [];
  }
  const rows = await api.get<{ order_id: number; order_code: string; owed: number }[]>(
    '/admin/settlements/carrier-payables',
    { query: { carrier } },
  );
  return rows.map((r) => ({ orderId: r.order_id, orderCode: r.order_code, owed: r.owed }));
}

export async function createSettlement(
  input: SettlementInput,
  idempotencyKey: string,
): Promise<Settlement> {
  if (MOCK) {
    await mockDelay(250);
    const b = balancesStore.get();
    const amount =
      input.kind === 'GATEWAY_PAYOUT'
        ? input.grossAmount
        : input.kind === 'CARRIER_PAYMENT'
          ? input.invoiceAmount
          : input.allocations.reduce((n, a) => n + a.amount, 0);
    const limit =
      input.kind === 'GATEWAY_PAYOUT'
        ? b.gatewayClearing
        : input.kind === 'CARRIER_PAYMENT'
          ? b.shippingPayable
          : b.carrierClaimReceivable;
    if (amount > limit) mockFail('GNE-PAY-4222');
    const id = historyStore.get().length + 1;
    const pending = input.kind === 'CARRIER_PAYMENT';
    const dto: SettlementDto = {
      id,
      code: `STL-20260612-${id}`,
      kind: input.kind,
      counterparty: input.kind === 'GATEWAY_PAYOUT' ? 'VNPAY' : 'GHN',
      settled_amount: amount,
      bank_amount: amount,
      difference_amount: 0,
      difference_reason: input.reason ?? null,
      status: pending ? 'PENDING' : 'POSTED',
      created_at: new Date().toISOString(),
      posted_at: pending ? null : new Date().toISOString(),
      transfer: pending ? { content: `TRST${id}`, amount } : null,
      items: [],
      entries: [],
    };
    historyStore.set([dto, ...historyStore.get()]);
    return toSettlement(dto);
  }
  const body =
    input.kind === 'GATEWAY_PAYOUT'
      ? {
          kind: input.kind,
          bank_transaction_id: input.bankTransactionId,
          gross_amount: input.grossAmount,
          reason: input.reason,
        }
      : input.kind === 'CARRIER_PAYMENT'
        ? {
            kind: input.kind,
            carrier: input.carrier,
            order_ids: input.orderIds,
            invoice_amount: input.invoiceAmount,
            reason: input.reason,
          }
        : {
            kind: input.kind,
            bank_transaction_id: input.bankTransactionId,
            allocations: input.allocations.map((a) => ({ claim_id: a.claimId, amount: a.amount })),
            accept_shortfall: input.acceptShortfall,
            reason: input.reason,
          };
  return toSettlement(
    await api.post<SettlementDto>('/admin/settlements', body, { idempotencyKey }),
  );
}

export async function cancelSettlement(id: number): Promise<void> {
  if (MOCK) {
    await mockDelay(150);
    historyStore.set(
      historyStore
        .get()
        .map((s) => (s.id === id ? { ...s, status: 'CANCELLED', transfer: null } : s)),
    );
    return;
  }
  await api.post(`/admin/settlements/${id}/cancel`);
}
