import { describe, expect, it } from 'vitest';
import { canReview, countClaims } from './claim.rules';

describe('claim.rules', () => {
  it('chỉ khoản chờ xác minh mới xác nhận / bỏ qua được', () => {
    expect(canReview({ status: 'PENDING_REVIEW' })).toBe(true);
    expect(canReview({ status: 'OPEN' })).toBe(false);
    expect(canReview({ status: 'DISMISSED' })).toBe(false);
  });
  it('đếm theo trạng thái', () => {
    const c = countClaims([{ status: 'OPEN' }, { status: 'OPEN' }, { status: 'PENDING_REVIEW' }]);
    expect(c.OPEN).toBe(2);
    expect(c.PENDING_REVIEW).toBe(1);
    expect(c.SETTLED).toBe(0);
  });
});
