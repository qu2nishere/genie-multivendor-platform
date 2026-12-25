// Giao dịch ngân hàng chưa khớp (mock) — hình DTO API 11.20.
import { mockState } from '@/shared/api/mock';
import type { BankTransactionDto } from './bank.dto';

export const bankTransactionsStore = mockState<BankTransactionDto[]>(
  'admin.bank-transactions',
  () => [
    {
      id: 9102,
      sepay_id: 7_000_102,
      transfer_type: 'OUT',
      amount: 218_700,
      content: 'MB chuyen tien TRRF231',
      reference_code: 'FT26170199001',
      transaction_date: '2026-06-12T10:02:00+07:00',
      status: 'UNMATCHED',
      note: 'ERROR: IllegalStateException #2',
      reason: 'ERROR',
      retry_count: 1,
      auto_retry: true,
      created_at: '2026-06-12T10:02:03+07:00',
    },
    {
      id: 9101,
      sepay_id: 7_000_101,
      transfer_type: 'IN',
      amount: 529_000,
      content: 'TR1742 Nguyen Van A',
      reference_code: 'FT26170198877',
      transaction_date: '2026-06-11T16:40:00+07:00',
      status: 'UNMATCHED',
      note: 'AMOUNT_MISMATCH: cần 530000, chuyển 529000',
      reason: 'AMOUNT_MISMATCH',
      retry_count: 0,
      auto_retry: false,
      created_at: '2026-06-11T16:40:02+07:00',
    },
  ],
);
