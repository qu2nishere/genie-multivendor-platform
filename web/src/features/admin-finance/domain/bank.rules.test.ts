import { describe, expect, it } from 'vitest';
import { canRematch, isKnownReason, isOutgoingError } from './bank.rules';

describe('bank.rules', () => {
  it('lý do có nhãn riêng', () => {
    expect(isKnownReason('AMOUNT_MISMATCH')).toBe(true);
    expect(isKnownReason('LATE_PAYMENT_REFUND')).toBe(false);
    expect(isKnownReason(null)).toBe(false);
  });
  it('tiền ra lỗi khi ghi nhận thì nhắc không chuyển lại', () => {
    expect(isOutgoingError({ transferType: 'OUT', reason: 'ERROR' })).toBe(true);
    expect(isOutgoingError({ transferType: 'IN', reason: 'ERROR' })).toBe(false);
    expect(isOutgoingError({ transferType: 'OUT', reason: 'AMOUNT_MISMATCH' })).toBe(false);
  });
  it('chỉ khớp lại giao dịch chưa khớp', () => {
    expect(canRematch({ status: 'UNMATCHED' })).toBe(true);
    expect(canRematch({ status: 'MATCHED' })).toBe(false);
  });
});
