import type { BankTransaction } from '../domain/bank.types';
import type { BankTransactionDto } from './bank.dto';

export const toBankTransaction = (d: BankTransactionDto): BankTransaction => ({
  id: d.id,
  sepayId: d.sepay_id,
  transferType: d.transfer_type,
  amount: d.amount,
  content: d.content,
  referenceCode: d.reference_code,
  transactionDate: d.transaction_date,
  status: d.status,
  note: d.note,
  reason: d.reason,
  retryCount: d.retry_count,
  autoRetry: d.auto_retry,
  createdAt: d.created_at,
});
