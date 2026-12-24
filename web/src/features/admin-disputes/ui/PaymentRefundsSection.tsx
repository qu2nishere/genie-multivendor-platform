// Khối "Trả trùng / trả trễ" trên trang Trả hàng & Hoàn tiền (API_SPEC 11.22; plan sửa sổ cái L05.06): lệnh hoàn còn chờ
// cho khoản khách trả trùng hoặc trả sau khi đơn đã hủy — nhãn loại, số tiền, tài khoản khách (bản rõ cho nhân viên),
// "Gọi VNPay hoàn" (lệnh dữ liệu cũ chờ bấm) và "Đã chuyển khoản".
import { errorMessage } from '@/shared/api/errors';
import { useT } from '@/shared/hooks/useT';
import { formatVND } from '@/shared/lib/format';
import { Badge, Button, TablePager, toast } from '@/shared/ui';
import {
  usePaymentRefundAction,
  usePendingPaymentRefunds,
} from '../application/useAdminPaymentRefunds';
import type { AdminPaymentRefund } from '../domain/paymentRefund.types';

export function PaymentRefundsSection() {
  const { t, locale } = useT();
  const { query: list, pager } = usePendingPaymentRefunds();
  const act = usePaymentRefundAction();
  const rows = list.data?.items ?? [];
  if (rows.length === 0) return null;

  const run = async (kind: 'execute' | 'transferred', r: AdminPaymentRefund) => {
    try {
      await act.mutateAsync({ kind, id: r.id });
      toast.success(t('admin-disputes.payment_refunds.done'));
    } catch (e) {
      toast.error(errorMessage(e, t));
    }
  };

  return (
    <section
      aria-label={t('admin-disputes.payment_refunds.title')}
      className="bg-surface-card rounded-lg shadow-sm p-[18px] mb-3.5"
    >
      <h2 className="m-0 mb-3 text-sm font-semibold text-strong">
        {t('admin-disputes.payment_refunds.title')}
      </h2>
      <ul className="m-0 p-0 list-none flex flex-col gap-2.5">
        {rows.map((r) => (
          <li key={r.id} className="flex items-center gap-2.5 flex-wrap text-[13px] text-body">
            <Badge variant={r.purpose === 'DUPLICATE_PAYMENT' ? 'warning' : 'neutral'}>
              {t(`admin-disputes.payment_refunds.purpose.${r.purpose}`)}
            </Badge>
            <span className="font-mono text-xs">{r.code}</span>
            <span className="font-semibold">{formatVND(r.amount, { locale })}</span>
            <span className="text-muted text-xs">{r.sourcePaymentCode}</span>
            <span className="text-xs">
              {r.method === 'VNPAY_API'
                ? t('admin-disputes.payment_refunds.vnpay')
                : r.account
                  ? `${r.account.bankName} · ${r.account.accountNumber} · ${r.account.accountHolder}`
                  : t('admin-disputes.payment_refunds.waiting_account')}
            </span>
            <span className="ml-auto flex gap-2">
              {r.method === 'VNPAY_API' && !r.autoExecute && (
                <Button size="sm" variant="secondary" onClick={() => void run('execute', r)}>
                  {t('admin-disputes.payment_refunds.execute')}
                </Button>
              )}
              {r.method === 'MANUAL_TRANSFER' && r.account && (
                <Button size="sm" variant="secondary" onClick={() => void run('transferred', r)}>
                  {t('admin-disputes.payment_refunds.transferred')}
                </Button>
              )}
            </span>
          </li>
        ))}
      </ul>
      {pager && pager.totalPages > 1 && (
        <TablePager {...pager} unit={t('ui.unit.refund')} className="mt-3 px-0" />
      )}
    </section>
  );
}
