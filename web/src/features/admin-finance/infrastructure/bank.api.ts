// Giao dịch ngân hàng chưa khớp (API_SPEC 11.20). Cờ thật: PUBLIC_REAL_API=…,bank-transactions.
import { api, getAllPages, getPage } from '@/shared/api/http';
import { mockDelay, mockFail, paginatePage } from '@/shared/api/mock';
import type { Page, PageRequest } from '@/shared/api/types';
import { isMocked } from '@/shared/config/env';
import type { BankTransaction, BankTransferType } from '../domain/bank.types';
import type { BankTransactionDto } from './bank.dto';
import { toBankTransaction } from './bank.mapper';
import { bankTransactionsStore } from './bank.mock';

const MOCK = isMocked('bank-transactions');

export interface BankQuery {
  type?: BankTransferType;
}

const mockUnmatched = (q: BankQuery) =>
  bankTransactionsStore
    .get()
    .filter((b) => b.status === 'UNMATCHED' && (!q.type || b.transfer_type === q.type))
    .map(toBankTransaction);

export async function listUnmatched(q: BankQuery & PageRequest): Promise<Page<BankTransaction>> {
  if (MOCK) {
    await mockDelay(150);
    return paginatePage(mockUnmatched(q), q);
  }
  return getPage<BankTransactionDto, BankTransaction>(
    '/admin/bank-transactions',
    toBankTransaction,
    { query: { status: 'UNMATCHED', type: q.type, page: q.page, size: q.size } },
  );
}

/** Mọi giao dịch chưa khớp — ô chọn giao dịch khi lập phiếu tất toán. */
export async function listAllUnmatched(q: BankQuery): Promise<BankTransaction[]> {
  if (MOCK) return mockUnmatched(q);
  return getAllPages<BankTransactionDto, BankTransaction>(
    '/admin/bank-transactions',
    toBankTransaction,
    { query: { status: 'UNMATCHED', type: q.type } },
  );
}

export async function rematch(id: number, idempotencyKey: string): Promise<BankTransaction> {
  if (MOCK) {
    await mockDelay(250);
    const rows = bankTransactionsStore.get();
    const row = rows.find((b) => b.id === id);
    if (!row) mockFail('GNE-SYS-4040', { status: 404 });
    // mock: lỗi tạm thì khớp được, lệch tiền thì vẫn chờ người
    const next: BankTransactionDto =
      row.reason === 'ERROR'
        ? { ...row, status: 'MATCHED', note: null, reason: null, auto_retry: false }
        : row;
    bankTransactionsStore.set(rows.map((b) => (b.id === id ? next : b)));
    return toBankTransaction(next);
  }
  return toBankTransaction(
    await api.post<BankTransactionDto>(`/admin/bank-transactions/${id}/rematch`, undefined, {
      idempotencyKey,
    }),
  );
}
