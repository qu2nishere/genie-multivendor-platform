// Tất toán sổ cái (API_SPEC 11.21; policy 9.4; plan sửa sổ cái L07).
export type SettlementKind = 'GATEWAY_PAYOUT' | 'CARRIER_PAYMENT' | 'CARRIER_COMPENSATION';
export type SettlementStatus = 'PENDING' | 'POSTED' | 'CANCELLED';

/** Số dư bốn tài khoản trung gian cần đưa về 0. */
export interface SettlementBalances {
  gatewayClearing: number;
  shippingPayable: number;
  carrierClaimReceivable: number;
  customerRefundPayable: number;
}

export interface SettlementEntry {
  account: string;
  debit: number;
  credit: number;
}

export interface Settlement {
  id: number;
  code: string;
  kind: SettlementKind;
  counterparty: string;
  settledAmount: number;
  bankAmount: number;
  differenceAmount: number;
  differenceReason: string | null;
  status: SettlementStatus;
  createdAt: string;
  postedAt: string | null;
  /** Phiếu trả hãng chờ chuyển khoản: nội dung TRST… và số tiền. */
  transfer: { content: string; amount: number } | null;
  items: { orderId: number | null; carrierClaimId: number | null; amount: number }[];
  entries: SettlementEntry[];
}

export interface CarrierPayable {
  orderId: number;
  orderCode: string;
  owed: number;
}

export type SettlementInput =
  | { kind: 'GATEWAY_PAYOUT'; bankTransactionId: number; grossAmount: number; reason?: string }
  | {
      kind: 'CARRIER_PAYMENT';
      carrier: string;
      orderIds: number[];
      invoiceAmount: number;
      reason?: string;
    }
  | {
      kind: 'CARRIER_COMPENSATION';
      bankTransactionId: number;
      allocations: { claimId: number; amount: number }[];
      acceptShortfall: boolean;
      reason?: string;
    };
