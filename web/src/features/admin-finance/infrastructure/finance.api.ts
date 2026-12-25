// Tài chính sàn (API_SPEC 11.6–11.9). Mock: lệnh rút / phiên COD ghi kho dùng chung (huy hiệu nav,
// Tổng quan đổi theo); duyệt chi xong ghi bút toán PAYOUT_SETTLE, đối soát xong ghi ESCROW_IN vào sổ cái.
import { ApiError } from '@/shared/api/errors';
import { api, getPage, request, requestBlob } from '@/shared/api/http';
import { mockDelay, mockFail, paginateCursor, paginatePage } from '@/shared/api/mock';
import { isMocked } from '@/shared/config/env';
import {
  adminCodStore,
  adminWithdrawalsStore,
  COD_SHIPMENTS,
  type MockAdminWithdrawal,
} from '@/shared/api/mock/admin';
import type { CursorPage, Page, PageRequest } from '@/shared/api/types';
import { dayOfIso, todayVN } from '@/shared/lib/vnDate';
import { canConfirm, reconcile } from '../domain/cod.rules';
import {
  payoutTransferContent,
  toLedgerChecks,
  withdrawalSummary,
  type WithdrawRejectReason,
} from '../domain/finance.rules';
import type {
  CodRemittance,
  CodRemittanceDetail,
  CommissionSettings,
  LedgerCheck,
  LedgerEntry,
  LedgerEvent,
  PayoutTransfer,
  Reconciliation,
  StatementLine,
  Withdrawal,
  WithdrawalSummary,
} from '../domain/finance.types';
import type {
  CodRemittanceDetailDto,
  CodRemittanceDto,
  CommissionSettingsDto,
  LedgerEntryDto,
  ReconciliationDto,
  TransferDto,
  WithdrawalDto,
} from './finance.dto';
import {
  toCodDetail,
  toCodRemittance,
  toCommission,
  toLedgerEntry,
  toLineDto,
  toReconciliation,
  toReconciliationDto,
  toTransfer,
  toWithdrawal,
} from './finance.mapper';
import { appendLedger, commissionStore, ledgerStore } from './finance.mock';

// ---------- 11.6 Rút tiền ----------
/** Xử lý rút tiền còn mock không (cờ `PUBLIC_REAL_API=…,admin-withdrawals` — plan C9 D14). */
const WITHDRAWALS_MOCK = isMocked('admin-withdrawals');

/**
 * API thật: lệnh tự hoàn tất khi SePay báo tiền ra đúng nội dung TRWD… — màn chỉ còn "Xác nhận tay" (kèm mã giao dịch ngân
 * hàng). Mock giữ nút "Đã chuyển khoản" để mô phỏng.
 */
export const withdrawalsAutoConfirm = (): boolean => !WITHDRAWALS_MOCK;

export interface WithdrawalList extends Page<Withdrawal> {
  summary: WithdrawalSummary;
}

export async function listWithdrawals({ page, size }: PageRequest): Promise<WithdrawalList> {
  if (WITHDRAWALS_MOCK) {
    await mockDelay(200);
    const items = adminWithdrawalsStore.get().map(toWithdrawal);
    return { ...paginatePage(items, { page, size }), summary: withdrawalSummary(items) };
  }
  const res = await getPage<WithdrawalDto, Withdrawal>('/admin/withdrawals', toWithdrawal, {
    query: { page, size },
  });
  const s = res.summary as {
    pending_count?: number;
    payable_amount?: number;
    blocked_amount?: number;
  };
  return {
    ...res,
    summary: {
      pendingCount: s.pending_count ?? 0,
      payableAmount: s.payable_amount ?? 0,
      blockedAmount: s.blocked_amount ?? 0,
    },
  };
}

const mockTransfer = (w: MockAdminWithdrawal): PayoutTransfer => {
  const content = payoutTransferContent(w.code);
  return toTransfer({
    ...w.transfer,
    bank_name: w.transfer.bank_name,
    account_number: w.transfer.account_number,
    account_holder: w.transfer.account_holder,
    amount: w.amount,
    transfer_content: content,
    qr_payload: `000201010212|${w.transfer.account_number}|${w.amount}|${content}`,
  });
};

function patchWithdrawal(id: number, fn: (w: MockAdminWithdrawal) => MockAdminWithdrawal) {
  const rows = adminWithdrawalsStore.get();
  const cur = rows.find((w) => w.id === id);
  if (!cur) mockFail('GNE-SYS-4040', { status: 404 });
  const next = fn(cur);
  adminWithdrawalsStore.set(rows.map((w) => (w.id === id ? next : w)));
  return next;
}

/** Duyệt chi → trả thông tin chuyển khoản (VietQR, nội dung TRWD…). */
export async function approveWithdrawal(id: number): Promise<PayoutTransfer> {
  if (WITHDRAWALS_MOCK) {
    await mockDelay(300);
    const w = patchWithdrawal(id, (x) => {
      if (x.shop_kyc_status !== 'VERIFIED') mockFail('GNE-WAL-4092');
      if (x.status !== 'PENDING') mockFail('GNE-SYS-4090', { status: 409 });
      return { ...x, status: 'APPROVED' };
    });
    return mockTransfer(w);
  }
  const res = await api.post<{ status: string; transfer: TransferDto }>(
    `/admin/withdrawals/${id}/approve`,
  );
  return toTransfer(res.transfer);
}

export async function getWithdrawalTransfer(id: number): Promise<PayoutTransfer> {
  if (WITHDRAWALS_MOCK) {
    await mockDelay(150);
    const w = adminWithdrawalsStore.get().find((x) => x.id === id);
    if (!w) mockFail('GNE-SYS-4040', { status: 404 });
    return mockTransfer(w);
  }
  return toTransfer(await api.get<TransferDto>(`/admin/withdrawals/${id}/transfer`));
}

export async function rejectWithdrawal(
  id: number,
  reason: WithdrawRejectReason,
  note: string | null,
): Promise<void> {
  if (WITHDRAWALS_MOCK) {
    await mockDelay(250);
    patchWithdrawal(id, (x) => ({ ...x, status: 'REJECTED', reject_reason: reason }));
    return;
  }
  await api.post(`/admin/withdrawals/${id}/reject`, { reason_code: reason, note });
}

/**
 * Hoàn tất chi: thật = webhook SePay (nội dung TRWD…) tự đánh dấu, hoặc "Xác nhận tay" sau 24 giờ
 * kèm mã giao dịch ngân hàng. Mock: cả hai đường dùng hàm này.
 */
export async function completeWithdrawal(id: number, bankReference: string): Promise<void> {
  if (WITHDRAWALS_MOCK) {
    await mockDelay(250);
    const w = patchWithdrawal(id, (x) => {
      if (x.status !== 'APPROVED' && x.status !== 'PROCESSING')
        mockFail('GNE-SYS-4090', { status: 409 });
      return { ...x, status: 'COMPLETED' };
    });
    appendLedger([
      {
        event_type: 'PAYOUT_SETTLE',
        reference: w.code,
        account: 'VENDOR_PAYABLE',
        debit: w.amount,
        credit: null,
      },
    ]);
    return;
  }
  await api.post(`/admin/withdrawals/${id}/complete`, { bank_reference: bankReference });
}

// Nhóm mock riêng `commission` — đã có backend (plan B2 C08.04)
const COMMISSION_MOCK = isMocked('commission');

// ---------- 11.8 Hoa hồng ----------
export async function getCommission(): Promise<CommissionSettings> {
  if (COMMISSION_MOCK) {
    await mockDelay(150);
    return toCommission(commissionStore.get());
  }
  return toCommission(await api.get<CommissionSettingsDto>('/admin/commission-settings'));
}

export async function saveDefaultRate(rate: number): Promise<CommissionSettings> {
  if (COMMISSION_MOCK) {
    await mockDelay(220);
    return toCommission(commissionStore.set({ ...commissionStore.get(), default_rate: rate }));
  }
  return toCommission(
    await api.patch<CommissionSettingsDto>('/admin/commission-settings', { default_rate: rate }),
  );
}

export async function saveCategoryRates(
  rows: CommissionSettings['categories'],
): Promise<CommissionSettings> {
  const categories = rows.map((c) => ({
    category_id: c.categoryId,
    rate: c.rate,
    is_enabled: c.enabled,
  }));
  if (COMMISSION_MOCK) {
    await mockDelay(250);
    const cur = commissionStore.get();
    return toCommission(
      commissionStore.set({
        ...cur,
        categories: cur.categories.map((c) => {
          const hit = categories.find((x) => x.category_id === c.category_id);
          return hit ? { ...c, rate: hit.rate, is_enabled: hit.is_enabled } : c;
        }),
      }),
    );
  }
  return toCommission(
    await api.patch<CommissionSettingsDto>('/admin/commission-settings', { categories }),
  );
}

// ---------- 11.9 Sổ cái ----------
export interface LedgerQuery {
  eventType?: LedgerEvent;
  q?: string;
  /** Lọc đúng một tài khoản (plan sửa sổ cái L06.07). */
  account?: string;
  /** Ngày Việt Nam "YYYY-MM-DD", tính cả hai đầu; trống = không giới hạn. */
  from?: string;
  to?: string;
}

/** Cùng một bộ tham số cho danh sách và file xuất. */
const ledgerParams = (f: LedgerQuery) => ({
  event_type: f.eventType,
  account: f.account,
  q: f.q?.trim() || undefined,
  from: f.from || undefined,
  to: f.to || undefined,
});

const LEDGER_LIMIT = 50;
/** Cờ `ledger` (plan C10 Q05) — `GET /admin/ledger-entries` + `/export`. */
const LEDGER_MOCK = isMocked('ledger');

/** Ngày cuối chọn được ở bộ lọc: mock dừng ở bút toán mới nhất của dữ liệu mẫu. */
export const ledgerToday = (): string => {
  const last = LEDGER_MOCK ? ledgerStore.get()[0]?.created_at : undefined;
  return last ? dayOfIso(last) : todayVN();
};

/** Kết quả một lượt đối soát (`POST /admin/ledger-reconciliation`): phép kiểm → mã đối tượng lệch. */
export async function runLedgerCheck(): Promise<LedgerCheck[]> {
  if (LEDGER_MOCK) {
    await mockDelay(400);
    return [];
  }
  const r = await api.post<{
    hash_mismatch_vendors: number[];
    sum_mismatch_vendors: number[];
    unbalanced_references: string[];
    findings: Record<string, string[]>;
  }>('/admin/ledger-reconciliation');
  return toLedgerChecks({
    WALLET_HASH_MISMATCH: r.hash_mismatch_vendors.map(String),
    WALLET_SUM_MISMATCH: r.sum_mismatch_vendors.map(String),
    UNBALANCED_REFERENCE: r.unbalanced_references,
    ...r.findings,
  });
}

export async function listLedger(
  f: LedgerQuery,
  cursor: string | null = null,
): Promise<CursorPage<LedgerEntry>> {
  const keep = (rows: LedgerEntryDto[]) =>
    rows.map(toLedgerEntry).filter((x): x is LedgerEntry => x !== null);
  if (LEDGER_MOCK) {
    await mockDelay(180);
    const needle = f.q?.trim().toLowerCase() ?? '';
    const rows = ledgerStore
      .get()
      .filter((r) => !f.eventType || r.event_type === f.eventType)
      .filter((r) => !f.account || r.account === f.account)
      .filter((r) => !f.from || dayOfIso(r.created_at) >= f.from)
      .filter((r) => !f.to || dayOfIso(r.created_at) <= f.to)
      .filter((r) => `${r.reference} ${r.account}`.toLowerCase().includes(needle));
    const page = paginateCursor(rows, { cursor, limit: LEDGER_LIMIT });
    return { ...page, items: keep(page.items) };
  }
  const res = await request<LedgerEntryDto[]>('/admin/ledger-entries', {
    query: { ...ledgerParams(f), cursor, limit: LEDGER_LIMIT },
  });
  const p = res.pagination && 'has_more' in res.pagination ? res.pagination : null;
  return {
    items: keep(res.data),
    limit: p?.limit ?? LEDGER_LIMIT,
    has_more: p?.has_more ?? false,
    next_cursor: p?.next_cursor ?? null,
  };
}

/** Mọi dòng khớp bộ lọc (để xuất CSV phía client khi chạy mock; thật dùng /ledger-entries/export). */
export async function listAllLedger(f: LedgerQuery): Promise<LedgerEntry[]> {
  const out: LedgerEntry[] = [];
  let cursor: string | null = null;
  for (let i = 0; i < 40; i += 1) {
    const page: CursorPage<LedgerEntry> = await listLedger(f, cursor);
    out.push(...page.items);
    if (!page.has_more || !page.next_cursor) break;
    cursor = page.next_cursor;
  }
  return out;
}

/**
 * Xuất sổ cái: API thật trả CSV do server sinh (`GET /admin/ledger-entries/export`, tối đa 100.000 dòng — `truncated` khi
 * bị cắt); mock trả `null` để màn tự dựng CSV từ {@link listAllLedger}.
 */
export async function exportLedger(
  f: LedgerQuery,
): Promise<{ blob: Blob; fileName: string; truncated: boolean } | null> {
  if (LEDGER_MOCK) return null;
  const file = await requestBlob('/admin/ledger-entries/export', {
    query: ledgerParams(f),
    timeout: 60_000,
  });
  return {
    blob: file.blob,
    fileName: file.fileName ?? 'so-cai-tai-chinh.csv',
    truncated: file.headers.get('X-Truncated') === 'true',
  };
}

// ---------- 11.7 Đối soát COD ----------
export interface CodRemittanceList extends Page<CodRemittance> {
  /** Phiên còn chờ đối soát trên TOÀN danh sách (không chỉ trang đang xem). */
  waiting: { count: number; amount: number };
}

export async function listCodRemittances({ page, size }: PageRequest): Promise<CodRemittanceList> {
  if (isMocked('cod-remittances')) {
    await mockDelay(180);
    const all = adminCodStore.get().map(toCodRemittance);
    const open = all.filter((s) => s.status === 'WAITING');
    return {
      ...paginatePage(all, { page, size }),
      waiting: { count: open.length, amount: open.reduce((n, s) => n + s.receivedAmount, 0) },
    };
  }
  const res = await getPage<CodRemittanceDto, CodRemittance>(
    '/admin/cod-remittances',
    toCodRemittance,
    { query: { page, size } },
  );
  return {
    ...res,
    waiting: {
      count: Number(res.summary.waiting_count ?? 0),
      amount: Number(res.summary.waiting_amount ?? 0),
    },
  };
}

const codLookup = (code: string) => {
  const hit = COD_SHIPMENTS[code];
  return hit ? { orderCode: hit.order_code, amount: hit.amount } : null;
};

export async function getCodRemittance(id: number): Promise<CodRemittanceDetail> {
  if (isMocked('cod-remittances')) {
    await mockDelay(150);
    const s = adminCodStore.get().find((x) => x.id === id);
    if (!s) mockFail('GNE-SYS-4040', { status: 404 });
    const done =
      s.status === 'DONE'
        ? toReconciliationDto(
            reconcile(
              s.confirmed_lines.map((l) => ({
                trackingCode: l.tracking_code,
                amount: l.amount,
                fee: l.fee,
              })),
              s.received_amount,
              codLookup,
            ),
          )
        : null;
    const dto: CodRemittanceDetailDto = {
      ...s,
      statement_file_name: s.statement_file_name,
      sample_lines: s.sample_lines,
      ...(done ? { lines: done.lines, totals: done.totals } : {}),
    };
    return toCodDetail(dto);
  }
  return toCodDetail(await api.get<CodRemittanceDetailDto>(`/admin/cod-remittances/${id}`));
}

export async function previewReconciliation(
  id: number,
  fileName: string,
  lines: StatementLine[],
): Promise<Reconciliation> {
  if (isMocked('cod-remittances')) {
    await mockDelay(250);
    const s = adminCodStore.get().find((x) => x.id === id);
    if (!s) mockFail('GNE-SYS-4040', { status: 404 });
    return reconcile(lines, s.received_amount, codLookup);
  }
  const form = new FormData();
  const csv = [
    'tracking_code,cod_amount,fee',
    ...lines.map((l) => [l.trackingCode, l.amount, l.fee].join(',')),
  ].join('\n');
  form.append('file', new Blob([csv], { type: 'text/csv' }), fileName);
  try {
    return toReconciliation(
      await api.post<ReconciliationDto>(
        `/admin/cod-remittances/${id}/reconciliation-preview`,
        form,
      ),
    );
  } catch (error) {
    if (
      error instanceof ApiError &&
      error.code === 'GNE-LOG-4221' &&
      Array.isArray(error.details.lines)
    ) {
      return toReconciliation(error.details as unknown as ReconciliationDto);
    }
    throw error;
  }
}

export async function confirmReconciliation(
  id: number,
  fileName: string,
  lines: StatementLine[],
  idempotencyKey: string,
): Promise<number> {
  if (isMocked('cod-remittances')) {
    await mockDelay(300);
    const rows = adminCodStore.get();
    const s = rows.find((x) => x.id === id);
    if (!s) mockFail('GNE-SYS-4040', { status: 404 });
    const r = reconcile(lines, s.received_amount, codLookup);
    if (!canConfirm(r)) mockFail('GNE-LOG-4221');
    adminCodStore.set(
      rows.map((x) =>
        x.id === id
          ? {
              ...x,
              status: 'DONE',
              statement_file_name: fileName,
              confirmed_lines: lines.map(toLineDto),
            }
          : x,
      ),
    );
    appendLedger(
      r.lines
        .filter((l) => l.result === 'MATCH')
        .map((l) => ({
          event_type: 'ESCROW_IN',
          reference: l.orderCode ?? l.trackingCode,
          account: 'ESCROW_LIABILITY',
          debit: null,
          credit: l.amount,
        })),
    );
    return r.totals.matchedCount;
  }
  const res = await api.post<{ status: string; funded_order_count: number }>(
    `/admin/cod-remittances/${id}/confirm`,
    { statement_file_name: fileName, lines: lines.map(toLineDto) },
    { idempotencyKey },
  );
  return res.funded_order_count;
}
