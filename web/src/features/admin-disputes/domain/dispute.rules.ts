// Hàm thuần của màn phân xử (API_SPEC 11.4).
import type { Dispute, DisputeOutcome, DisputeStatus, GatewayRefund } from './dispute.types';

export const OUTCOMES: DisputeOutcome[] = [
  'REFUND_NOW',
  'RETURN_THEN_REFUND',
  'DENY',
  'CARRIER_FAULT',
];
export const COUNTED: DisputeStatus[] = ['OPEN', 'REFUNDED', 'DENIED'];

/** Trạng thái sau phán quyết (mock dùng để mô phỏng server). */
export function statusAfter(o: DisputeOutcome): DisputeStatus {
  if (o === 'RETURN_THEN_REFUND') return 'AWAITING_RETURN';
  if (o === 'DENY') return 'DENIED';
  return 'REFUNDED';
}

export type DisputeAction = 'resolve' | 'freeze' | 'unfreeze' | 'confirm_return' | 'reopen';

/**
 * Thao tác theo trạng thái: đang mở → phân xử + phong tỏa / gỡ; chờ hàng hoàn → "Hàng đã về kho shop".
 * "Mở lại" (plan C8 D14) chỉ cho phán quyết có lợi cho khách chưa hoàn tiền: đang chờ hàng hoàn, hoặc đã duyệt hoàn mà
 * lệnh hoàn chưa có / thất bại. Bác yêu cầu (DENY) là phán quyết cuối — đơn đã hoàn tất, ký quỹ có thể đã giải ngân.
 */
export function disputeActions(
  d: Pick<Dispute, 'status' | 'escrow'> & Partial<Pick<Dispute, 'outcome' | 'refund'>>,
): DisputeAction[] {
  const buyerWon = d.outcome != null && d.outcome !== 'DENY';
  switch (d.status) {
    case 'OPEN':
      return ['resolve', d.escrow.status === 'FROZEN' ? 'unfreeze' : 'freeze'];
    case 'AWAITING_RETURN':
      return buyerWon ? ['confirm_return', 'reopen'] : ['confirm_return'];
    case 'REFUNDED':
      return buyerWon && (!d.refund || d.refund.status === 'FAILED') ? ['reopen'] : [];
    default:
      return [];
  }
}

/**
 * Không phong tỏa được khi đơn có lệnh hoàn đang chạy (policy 9.3 — server trả 409 GNE-PAY-4095): ký quỹ đã khóa vì
 * tranh chấp nên phong tỏa không bảo vệ thêm gì, chỉ làm tiền ra mà không ghi được sổ.
 */
export const freezeBlocked = (d: Pick<Dispute, 'escrow'>): boolean =>
  d.escrow.status !== 'FROZEN' && d.escrow.refundInProgress === true;

/** Hoàn qua cổng (VNPay) hay chuyển khoản tay (VietQR / COD). */
export const isManualRefund = (r: GatewayRefund): boolean => r.manualTransfer !== null;

/** Nội dung chuyển khoản hoàn tiền: RFN-0231 → TRRF0231. */
export const refundTransferContent = (code: string): string => `TRRF${code.replace(/\D/g, '')}`;

/** Thao tác trên khối hoàn tiền Gateway. */
export function refundActions(
  r: GatewayRefund,
): ('sync' | 'retry' | 'switch_to_transfer' | 'mark_transferred')[] {
  if (r.manualTransfer?.awaitingCodRemittance) return []; // COD chưa đối soát: chưa có lệnh chuyển
  if (isManualRefund(r)) return r.status === 'SUCCESS' ? [] : ['mark_transferred'];
  if (r.status === 'FAILED') return ['retry', 'switch_to_transfer'];
  return r.status === 'PENDING' ? ['sync'] : [];
}

export function countByStatus(rows: Pick<Dispute, 'status'>[]): Record<DisputeStatus, number> {
  const c: Record<DisputeStatus, number> = { OPEN: 0, AWAITING_RETURN: 0, REFUNDED: 0, DENIED: 0 };
  for (const r of rows) c[r.status] += 1;
  return c;
}
