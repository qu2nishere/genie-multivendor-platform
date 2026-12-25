// Trả hàng & Hoàn tiền — phân xử (API_SPEC 11.4; prototype admin/Disputes.jsx Refunds, GatewayCard).
export type DisputeStatus = 'OPEN' | 'AWAITING_RETURN' | 'REFUNDED' | 'DENIED';
export type DisputeOutcome = 'REFUND_NOW' | 'RETURN_THEN_REFUND' | 'DENY' | 'CARRIER_FAULT';
export type EscrowStatus = 'HELD' | 'DISPUTED' | 'FROZEN' | 'RELEASED' | 'REFUNDED';
export type RefundStatus = 'PENDING' | 'SUCCESS' | 'FAILED';
export type PaymentMethod = 'VNPAY' | 'VIETQR' | 'COD';

export interface Media {
  type: 'IMAGE' | 'VIDEO';
  url: string;
}

export interface GatewayRefund {
  id: number;
  gateway: 'VNPAY' | null;
  originalTransactionId: string | null;
  gatewayRefundId: string | null;
  amount: number;
  status: RefundStatus;
  /** Lệnh hoàn chưa tạo (đơn COD chờ đối soát tiền thu hộ — plan C8 D11) → null. */
  createdAt: string | null;
  /** Đơn VietQR / COD: chuyển khoản tay tới tài khoản khách, nội dung TRRF… */
  manualTransfer: {
    toAccount: string;
    transferContent: string;
    /** COD chưa đối soát: chưa chuyển được (sàn chưa nhận tiền của khách). */
    awaitingCodRemittance?: boolean;
  } | null;
  /** Mã / lời nhắn lỗi gần nhất của cổng (VNPay từ chối). */
  failureReason?: string | null;
}

export interface Dispute {
  id: number;
  code: string;
  order: { id: number; code: string; paymentMethod: PaymentMethod };
  customer: { id: number; name: string };
  shop: { id: number; name: string };
  reasonCode: string;
  amount: number;
  status: DisputeStatus;
  openedAt: string;
  customerEvidence: Media[];
  shopEvidence: Media[];
  /** refundInProgress: đơn có lệnh hoàn đang chạy → không phong tỏa được (policy 9.3, GNE-PAY-4095). */
  escrow: { id: number; status: EscrowStatus; refundInProgress?: boolean };
  refund: GatewayRefund | null;
  /** Phán quyết gần nhất (null khi chưa lên sàn / đã mở lại) — quyết định nút "Mở lại" (plan C8 D14). */
  outcome?: DisputeOutcome | null;
  /** Bên có lỗi: đã duyệt → bên chụp lúc duyệt, chưa → theo lý do khách chọn (policy 11.4). */
  atFault: 'VENDOR' | 'CARRIER' | null;
  /** Phí ship thu của shop; null khi không phải lỗi shop. */
  shippingCharge: {
    returnFee: number;
    outboundFee: number;
    total: number;
    estimated: boolean;
  } | null;
}

/** Tài khoản khách đưa cho nhân viên khi VNPay từ chối hoàn. */
export interface TransferAccount {
  bankCode: string;
  accountNumber: string;
  accountHolder: string;
}

export type DisputeCounts = Record<DisputeStatus, number>;
