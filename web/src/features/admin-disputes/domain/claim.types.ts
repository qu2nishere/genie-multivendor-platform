// Hàng thất lạc & đòi hãng (API_SPEC 11.19; policy 10.6; plan sửa sổ cái L04.04).
export type ClaimKind = 'LOST_OUTBOUND' | 'LOST_RETURN' | 'DELIVERED_DAMAGED';
export type ClaimStatus = 'PENDING_REVIEW' | 'OPEN' | 'SETTLED' | 'WRITTEN_OFF' | 'DISMISSED';

export interface CarrierClaim {
  id: number;
  orderId: number;
  orderCode: string | null;
  orderStatus: string | null;
  paymentMethod: 'VNPAY' | 'VIETQR' | 'COD' | null;
  carrier: string;
  kind: ClaimKind;
  status: ClaimStatus;
  trackingCode: string | null;
  advancedAmount: number;
  suggestedAmount: number;
  compensatedAmount: number;
  outstandingAmount: number;
  note: string | null;
  createdAt: string;
}

export interface ClaimEvent {
  status: string;
  occurredAt: string;
  location: string | null;
  description: string | null;
}

/** Xem trước tiền khi xác nhận thất lạc. */
export interface ClaimPreview {
  customerCash: number;
  customerCoins: number;
  vendorNet: number;
  platformAdvance: number;
}

export interface CarrierClaimDetail extends CarrierClaim {
  events: ClaimEvent[];
  preview: ClaimPreview;
}

export type ClaimCounts = Record<ClaimStatus, number>;
