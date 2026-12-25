// Lệnh hoàn khoản trả trùng / trả trễ — Admin (API_SPEC 11.22). Cờ thật: PUBLIC_REAL_API=…,payment-refunds; mock rỗng.
import { api, getPage } from '@/shared/api/http';
import { mockDelay, paginatePage } from '@/shared/api/mock';
import type { Page, PageRequest } from '@/shared/api/types';
import { isMocked } from '@/shared/config/env';
import type { AdminPaymentRefund } from '../domain/paymentRefund.types';

const MOCK = isMocked('payment-refunds');

interface Dto {
  id: number;
  code: string;
  purpose: AdminPaymentRefund['purpose'];
  method: AdminPaymentRefund['method'];
  status: AdminPaymentRefund['status'];
  amount: number;
  source_payment_code: string | null;
  needs_account: boolean;
  auto_execute: boolean;
  failure_reason: string | null;
  created_at: string;
  account: { bank_name: string; account_number: string; account_holder: string } | null;
}

const toRow = (d: Dto): AdminPaymentRefund => ({
  id: d.id,
  code: d.code,
  purpose: d.purpose,
  method: d.method,
  status: d.status,
  amount: d.amount,
  sourcePaymentCode: d.source_payment_code,
  needsAccount: d.needs_account,
  autoExecute: d.auto_execute,
  failureReason: d.failure_reason,
  createdAt: d.created_at,
  account: d.account
    ? {
        bankName: d.account.bank_name,
        accountNumber: d.account.account_number,
        accountHolder: d.account.account_holder,
      }
    : null,
});

export async function listPendingPaymentRefunds({
  page,
  size,
}: PageRequest): Promise<Page<AdminPaymentRefund>> {
  if (MOCK) {
    await mockDelay(80);
    return paginatePage<AdminPaymentRefund>([], { page, size });
  }
  return getPage<Dto, AdminPaymentRefund>('/admin/payment-refunds', toRow, {
    query: { status: 'PENDING', page, size },
  });
}

export async function executePaymentRefund(id: number): Promise<void> {
  await api.post(`/admin/payment-refunds/${id}/execute`);
}

export async function markPaymentRefundTransferred(id: number): Promise<void> {
  await api.post(`/admin/payment-refunds/${id}/mark-transferred`, {});
}
