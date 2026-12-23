// Lệnh hoàn khoản trả trùng / trả trễ nhìn từ Admin (API_SPEC 11.22; plan sửa sổ cái L05.06).
export interface AdminPaymentRefund {
  id: number;
  code: string;
  purpose: 'DUPLICATE_PAYMENT' | 'LATE_PAYMENT';
  method: 'VNPAY_API' | 'MANUAL_TRANSFER';
  status: 'PENDING' | 'SUCCESS' | 'FAILED';
  amount: number;
  sourcePaymentCode: string | null;
  needsAccount: boolean;
  autoExecute: boolean;
  failureReason: string | null;
  createdAt: string;
  account: { bankName: string; accountNumber: string; accountHolder: string } | null;
}
