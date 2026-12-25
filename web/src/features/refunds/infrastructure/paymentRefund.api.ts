// GET /me/payment-refunds, PUT /me/payment-refunds/{id}/payout-account (API_SPEC 11.22). Cờ thật:
// PUBLIC_REAL_API=…,payment-refunds — mock mặc định không có khoản nào.
import { api } from '@/shared/api/http';
import { mockDelay, mockState } from '@/shared/api/mock';
import { isMocked } from '@/shared/config/env';
import type { PaymentRefund } from '../domain/paymentRefund.types';
import type { RefundBankValues } from '../domain/refund.schema';

const MOCK = isMocked('payment-refunds');

interface PaymentRefundDto {
  id: number;
  code: string;
  purpose: PaymentRefund['purpose'];
  method: PaymentRefund['method'];
  status: PaymentRefund['status'];
  amount: number;
  source_payment_code: string | null;
  needs_account: boolean;
  account_masked: string | null;
}

const toPaymentRefund = (d: PaymentRefundDto): PaymentRefund => ({
  id: d.id,
  code: d.code,
  purpose: d.purpose,
  method: d.method,
  status: d.status,
  amount: d.amount,
  sourcePaymentCode: d.source_payment_code,
  needsAccount: d.needs_account,
  accountMasked: d.account_masked,
});

const store = mockState<PaymentRefundDto[]>('me.payment-refunds', () => []);

export async function listMyPaymentRefunds(): Promise<PaymentRefund[]> {
  if (MOCK) {
    await mockDelay(80);
    return store.get().map(toPaymentRefund);
  }
  return (await api.get<PaymentRefundDto[]>('/me/payment-refunds')).map(toPaymentRefund);
}

export async function savePayoutAccount(id: number, v: RefundBankValues): Promise<PaymentRefund> {
  if (MOCK) {
    await mockDelay(200);
    const masked = `${v.code} ••${v.accountNumber.slice(-4)}`;
    const rows = store
      .get()
      .map((r) => (r.id === id ? { ...r, needs_account: false, account_masked: masked } : r));
    store.set(rows);
    return toPaymentRefund(rows.find((r) => r.id === id) ?? rows[0]);
  }
  return toPaymentRefund(
    await api.put<PaymentRefundDto>(`/me/payment-refunds/${id}/payout-account`, {
      bank_code: v.code,
      account_number: v.accountNumber,
      account_holder: v.holder,
    }),
  );
}
