import { describe, expect, it } from 'vitest';
import { balanced, canCancel, previewEntries } from './settlement.rules';

describe('settlement.rules', () => {
  it('VNPay chuyển về 990.000 cho 1.000.000 đã thu (policy 9.4)', () => {
    const l = previewEntries(
      { kind: 'GATEWAY_PAYOUT', bankTransactionId: 1, grossAmount: 1_000_000 },
      { bankAmount: 990_000 },
    );
    expect(l).toEqual([
      { account: 'BANK', debit: 990_000, credit: 0 },
      { account: 'GATEWAY_FEE_EXPENSE', debit: 10_000, credit: 0 },
      { account: 'GATEWAY_CLEARING', debit: 0, credit: 1_000_000 },
    ]);
    expect(balanced(l)).toBe(true);
  });
  it('trả hãng có hóa đơn cao hơn số đã ghi', () => {
    const l = previewEntries(
      { kind: 'CARRIER_PAYMENT', carrier: 'GHN', orderIds: [1], invoiceAmount: 32_000 },
      { bankAmount: 32_000, owedTotal: 30_000 },
    );
    expect(l.find((x) => x.account === 'MARKETING_EXPENSE')).toEqual({
      account: 'MARKETING_EXPENSE',
      debit: 2_000,
      credit: 0,
    });
    expect(balanced(l)).toBe(true);
  });
  it('hãng đền thiếu, chấp nhận mất phần còn lại (K5)', () => {
    const l = previewEntries(
      {
        kind: 'CARRIER_COMPENSATION',
        bankTransactionId: 1,
        allocations: [{ claimId: 7, amount: 500_000 }],
        acceptShortfall: true,
      },
      { bankAmount: 500_000, outstanding: { 7: 530_000 } },
    );
    expect(l).toEqual([
      { account: 'BANK', debit: 500_000, credit: 0 },
      { account: 'CARRIER_LOSS_EXPENSE', debit: 30_000, credit: 0 },
      { account: 'CARRIER_CLAIM_RECEIVABLE', debit: 0, credit: 530_000 },
    ]);
    expect(balanced(l)).toBe(true);
  });
  it('chỉ hủy phiếu trả hãng chưa chuyển', () => {
    expect(canCancel({ kind: 'CARRIER_PAYMENT', status: 'PENDING' })).toBe(true);
    expect(canCancel({ kind: 'CARRIER_PAYMENT', status: 'POSTED' })).toBe(false);
    expect(canCancel({ kind: 'GATEWAY_PAYOUT', status: 'PENDING' })).toBe(false);
  });
});
