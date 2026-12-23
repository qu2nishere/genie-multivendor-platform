// Lệnh hoàn khoản khách trả trùng / trả sau khi đơn đã hủy (API_SPEC 11.22; plan sửa sổ cái L05.06).
export type PaymentRefundPurpose = 'DUPLICATE_PAYMENT' | 'LATE_PAYMENT';

export interface PaymentRefund {
  id: number;
  /** Nội dung chuyển khoản nhân viên dùng: TRDP{id}. */
  code: string;
  purpose: PaymentRefundPurpose;
  method: 'VNPAY_API' | 'MANUAL_TRANSFER';
  status: 'PENDING' | 'SUCCESS' | 'FAILED';
  amount: number;
  sourcePaymentCode: string | null;
  /** Lệnh chuyển khoản tay còn chờ mà chưa có tài khoản nhận tiền. */
  needsAccount: boolean;
  accountMasked: string | null;
}
