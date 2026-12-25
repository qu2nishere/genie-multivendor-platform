// Hàm thuần tài chính sàn (API_SPEC 11.6, 11.8, 11.9, 16.4).
import type {
  LedgerAccount,
  LedgerCheck,
  LedgerEvent,
  Withdrawal,
  WithdrawalSummary,
} from './finance.types';

// ---------- Rút tiền ----------
/** Lý do từ chối rút tiền (16.4). */
export const WITHDRAW_REJECT_REASONS = [
  'ACCOUNT_MISMATCH',
  'OPEN_DISPUTE',
  'SUSPICIOUS',
  'OTHER',
] as const;
export type WithdrawRejectReason = (typeof WITHDRAW_REJECT_REASONS)[number];

/** Nội dung chuyển khoản chi: PAYOUT-0012 → TRWD0012. */
export const payoutTransferContent = (code: string): string => `TRWD${code.replace(/\D/g, '')}`;

export type WithdrawalView = 'review' | 'blocked' | 'awaiting_transfer' | 'completed' | 'rejected';

/** Cột thao tác: chờ + shop đã xác minh → Từ chối / Duyệt chi; shop chưa xác minh → chặn. */
export function withdrawalView(w: Pick<Withdrawal, 'status' | 'shopKycStatus'>): WithdrawalView {
  switch (w.status) {
    case 'PENDING':
      return w.shopKycStatus === 'VERIFIED' ? 'review' : 'blocked';
    case 'APPROVED':
    case 'PROCESSING':
      return 'awaiting_transfer';
    case 'COMPLETED':
      return 'completed';
    case 'REJECTED':
      return 'rejected';
  }
}

export function withdrawalSummary(
  rows: Pick<Withdrawal, 'status' | 'shopKycStatus' | 'amount'>[],
): WithdrawalSummary {
  const pending = rows.filter((w) => w.status === 'PENDING');
  const payable = pending.filter((w) => w.shopKycStatus === 'VERIFIED');
  const sum = (xs: { amount: number }[]) => xs.reduce((n, x) => n + x.amount, 0);
  return {
    pendingCount: pending.length,
    payableAmount: sum(payable),
    blockedAmount: sum(pending) - sum(payable),
  };
}

// ---------- Hoa hồng ----------
/** Khung hoa hồng ngành 3,5–8 % (plan B2 D1 — backend `CommissionRates`). */
export const MIN_RATE = 3.5;
export const MAX_RATE = 8;

/** Tỷ lệ 3,5–8, cho phép thập phân (dấu phẩy hoặc chấm); sai → null. */
export function parseRate(raw: string): number | null {
  const s = raw.trim().replace(',', '.');
  if (!s) return null;
  const n = Number(s);
  return Number.isFinite(n) && n >= MIN_RATE && n <= MAX_RATE ? Math.round(n * 100) / 100 : null;
}

// ---------- Sổ cái ----------
/** Các phép kiểm của đối soát hằng đêm có nhãn trên giao diện (server: LedgerReconciliationJob). */
export const LEDGER_CHECKS = [
  'WALLET_HASH_MISMATCH',
  'WALLET_SUM_MISMATCH',
  'UNBALANCED_REFERENCE',
  'VENDOR_PAYABLE_MISMATCH',
  'CLOSED_ESCROW_LIABILITY',
  'STUCK_HELD_ESCROW',
  'UNMATCHED_OUTGOING',
  'REFUND_PENDING_TOO_LONG',
  'LOST_WITHOUT_CLAIM',
  'CLAIM_LEDGER_MISMATCH',
  'CUSTOMER_REFUND_MISMATCH',
] as const;

/** Chỉ giữ phép kiểm có lệch. */
export const toLedgerChecks = (raw: Record<string, string[]>): LedgerCheck[] =>
  Object.entries(raw)
    .filter(([, items]) => items.length > 0)
    .map(([code, items]) => ({ code, items }));

export const LEDGER_EVENTS: LedgerEvent[] = [
  'ESCROW_IN',
  'COMMISSION',
  'PLATFORM_VOUCHER',
  'FREESHIP_COST',
  'COIN_COST',
  'ESCROW_RELEASE',
  'PAYOUT_ACCRUE',
  'PAYOUT_SETTLE',
  'REFUND',
  'GATEWAY_FEE',
  'SETTLEMENT',
];

/** Màu nhãn sự kiện (prototype EVENT). */
export const EVENT_TONE: Record<
  LedgerEvent,
  'warning' | 'primary' | 'success' | 'mint' | 'neutral' | 'danger'
> = {
  ESCROW_IN: 'warning',
  COMMISSION: 'primary',
  PLATFORM_VOUCHER: 'neutral',
  FREESHIP_COST: 'neutral',
  COIN_COST: 'neutral',
  ESCROW_RELEASE: 'success',
  PAYOUT_ACCRUE: 'mint',
  PAYOUT_SETTLE: 'neutral',
  REFUND: 'danger',
  GATEWAY_FEE: 'neutral',
  SETTLEMENT: 'mint',
};

export const LEDGER_ACCOUNTS: LedgerAccount[] = [
  'GATEWAY_CLEARING',
  'BANK',
  'COD_RECEIVABLE',
  'ESCROW_LIABILITY',
  'VENDOR_PAYABLE',
  'COMMISSION_REVENUE',
  'SHIPPING_PAYABLE',
  'MARKETING_EXPENSE',
  'GATEWAY_FEE_EXPENSE',
  'CUSTOMER_REFUND_PAYABLE',
  'CARRIER_CLAIM_RECEIVABLE',
  'VENDOR_RECEIVABLE',
  'CARRIER_LOSS_EXPENSE',
];
