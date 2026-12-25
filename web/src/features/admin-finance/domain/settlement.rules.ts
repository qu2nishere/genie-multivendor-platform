// Hàm thuần màn "Tất toán" (API_SPEC 11.21; policy 9.4) — xem trước bút toán trước khi lập phiếu.
import type { SettlementEntry, SettlementInput } from './settlement.types';

export const SETTLEMENT_KINDS = [
  'GATEWAY_PAYOUT',
  'CARRIER_PAYMENT',
  'CARRIER_COMPENSATION',
] as const;

export const SETTLEMENT_STATUSES = ['PENDING', 'POSTED', 'CANCELLED'] as const;

/** Phiếu trả hãng chưa chuyển khoản thì hủy được. */
export const canCancel = (s: { kind: string; status: string }): boolean =>
  s.kind === 'CARRIER_PAYMENT' && s.status === 'PENDING';

/**
 * Bút toán dự kiến (cùng công thức server — SettlementService):
 * - VNPay chuyển về: Nợ BANK = tiền nhận + Nợ GATEWAY_FEE_EXPENSE = phần chênh / Có GATEWAY_CLEARING = số gộp.
 * - Trả hãng: Nợ SHIPPING_PAYABLE = số đã ghi, chênh hóa đơn vào MARKETING_EXPENSE / Có BANK = hóa đơn.
 * - Hãng đền: Nợ BANK = tiền nhận / Có CARRIER_CLAIM_RECEIVABLE; đền thiếu chấp nhận → Nợ CARRIER_LOSS_EXPENSE,
 *   đền dư → Có CARRIER_LOSS_EXPENSE.
 */
export function previewEntries(
  input: SettlementInput,
  ctx: { bankAmount: number; owedTotal?: number; outstanding?: Record<number, number> },
): SettlementEntry[] {
  const lines: SettlementEntry[] = [];
  const add = (account: string, debit: number, credit: number) => {
    if (debit > 0 || credit > 0) lines.push({ account, debit, credit });
  };
  if (input.kind === 'GATEWAY_PAYOUT') {
    add('BANK', ctx.bankAmount, 0);
    add('GATEWAY_FEE_EXPENSE', Math.max(input.grossAmount - ctx.bankAmount, 0), 0);
    add('GATEWAY_CLEARING', 0, input.grossAmount);
  } else if (input.kind === 'CARRIER_PAYMENT') {
    const settled = ctx.owedTotal ?? 0;
    const diff = input.invoiceAmount - settled;
    add('SHIPPING_PAYABLE', settled, 0);
    add('MARKETING_EXPENSE', Math.max(diff, 0), Math.max(-diff, 0));
    add('BANK', 0, input.invoiceAmount);
  } else {
    let reduction = 0;
    let excess = 0;
    let shortfall = 0;
    for (const a of input.allocations) {
      const out = ctx.outstanding?.[a.claimId] ?? 0;
      reduction += Math.min(a.amount, out);
      excess += Math.max(a.amount - out, 0);
      if (input.acceptShortfall) shortfall += Math.max(out - a.amount, 0);
    }
    add('BANK', ctx.bankAmount, 0);
    add('CARRIER_LOSS_EXPENSE', shortfall, excess);
    add('CARRIER_CLAIM_RECEIVABLE', 0, reduction + shortfall);
  }
  return lines;
}

/** Bút toán cân Nợ = Có. */
export const balanced = (lines: SettlementEntry[]): boolean =>
  lines.reduce((n, l) => n + l.debit - l.credit, 0) === 0;
