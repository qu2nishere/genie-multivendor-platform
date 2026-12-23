// Hàm thuần màn "Giao dịch chưa khớp" (API_SPEC 11.20).
import type { BankReason, BankTransaction } from './bank.types';

/** Lý do có nhãn tiếng Việt riêng (khóa admin-finance.bank.reasons.*). */
export const KNOWN_REASONS = [
  'ERROR',
  'AMOUNT_MISMATCH',
  'NO_CODE',
  'NO_MATCHER',
  'REFUND_NOT_FOUND',
  'NOT_MANUAL_REFUND',
  'ALREADY_REFUNDED',
] as const;

export const isKnownReason = (r: BankReason | null): r is (typeof KNOWN_REASONS)[number] =>
  r !== null && (KNOWN_REASONS as readonly string[]).includes(r);

/** Tiền ra lỗi khi ghi nhận: tiền đã rời tài khoản sàn — nhắc không chuyển lại. */
export const isOutgoingError = (b: Pick<BankTransaction, 'transferType' | 'reason'>): boolean =>
  b.transferType === 'OUT' && b.reason === 'ERROR';

/** Nút "Khớp lại": chỉ giao dịch còn chưa khớp. */
export const canRematch = (b: Pick<BankTransaction, 'status'>): boolean => b.status === 'UNMATCHED';
