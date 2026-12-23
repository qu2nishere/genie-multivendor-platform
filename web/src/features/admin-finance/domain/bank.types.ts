// Giao dịch ngân hàng chưa khớp (API_SPEC 11.20; plan sửa sổ cái L02.06).
export type BankTransferType = 'IN' | 'OUT';
export type BankTransactionStatus = 'UNMATCHED' | 'MATCHED' | 'IGNORED';

/** Mã lý do server tách khỏi `note`; mã lạ hiển thị nguyên văn. */
export type BankReason =
  | 'ERROR'
  | 'AMOUNT_MISMATCH'
  | 'NO_CODE'
  | 'NO_MATCHER'
  | 'REFUND_NOT_FOUND'
  | 'NOT_MANUAL_REFUND'
  | 'ALREADY_REFUNDED'
  | (string & {});

export interface BankTransaction {
  id: number;
  sepayId: number;
  transferType: BankTransferType;
  amount: number;
  content: string | null;
  referenceCode: string | null;
  transactionDate: string | null;
  status: BankTransactionStatus;
  note: string | null;
  reason: BankReason | null;
  /** Số lần job đã tự thử lại. */
  retryCount: number;
  /** Job còn tự thử (lỗi tạm, chưa quá 5 lần). */
  autoRetry: boolean;
  createdAt: string;
}
