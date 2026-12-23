// Khoản khách trả trùng / trả sau khi đơn đã hủy (API_SPEC 11.22; plan sửa sổ cái L05.06): hiện ở đầu trang Đơn mua khi
// còn khoản đang hoàn; khoản chuyển khoản tay chưa có tài khoản thì cho khách nhập ngay (số được mã hóa, chỉ hiện bản che).
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { errorMessage } from '@/shared/api/errors';
import { useT } from '@/shared/hooks/useT';
import { formatVND } from '@/shared/lib/format';
import { zodResolver } from '@/shared/lib/zodResolver';
import { Button, Icon, Input, Select, toast } from '@/shared/ui';
import { useMyPaymentRefunds, useSavePayoutAccount } from '../application/usePaymentRefunds';
import { useBanks } from '../application/useRefunds';
import type { PaymentRefund } from '../domain/paymentRefund.types';
import { refundBankSchema, type RefundBankValues } from '../domain/refund.schema';

export function PaymentRefundsNotice() {
  const { t } = useT();
  const list = useMyPaymentRefunds();
  const pending = (list.data ?? []).filter((r) => r.status !== 'SUCCESS');
  if (pending.length === 0) return null;
  return (
    <section
      aria-label={t('refunds.payment_refunds.title')}
      className="flex flex-col gap-2.5 px-4 py-3.5 mb-3.5 rounded-md border border-solid bg-amber-50 border-amber-200"
    >
      <h2 className="m-0 text-sm font-semibold text-strong flex items-center gap-2">
        <Icon name="undo-2" size={16} className="text-amber-600" />
        {t('refunds.payment_refunds.title')}
      </h2>
      {pending.map((r) => (
        <Row key={r.id} r={r} />
      ))}
    </section>
  );
}

function Row({ r }: { r: PaymentRefund }) {
  const { t, locale } = useT();
  const [editing, setEditing] = useState(false);
  const banks = useBanks(editing);
  const save = useSavePayoutAccount();
  const form = useForm<RefundBankValues>({
    resolver: zodResolver(refundBankSchema),
    defaultValues: { code: 'VCB', accountNumber: '', holder: '' },
  });
  const err = (k?: string) => (k ? t(k) : undefined);
  const amount = formatVND(r.amount, { locale });

  const submit = form.handleSubmit(async (values) => {
    try {
      await save.mutateAsync({ id: r.id, values });
      toast.success(t('refunds.payment_refunds.saved'));
      setEditing(false);
    } catch (e) {
      toast.error(errorMessage(e, t));
    }
  });

  return (
    <div className="text-sm text-body">
      <p className="m-0">
        {t(`refunds.payment_refunds.${r.purpose}`, { amount, code: r.sourcePaymentCode ?? '' })}{' '}
        {r.method === 'VNPAY_API'
          ? t('refunds.payment_refunds.vnpay')
          : r.needsAccount
            ? t('refunds.payment_refunds.need_account')
            : t('refunds.payment_refunds.transfer_pending', { account: r.accountMasked ?? '' })}
      </p>
      {r.needsAccount && !editing && (
        <Button variant="secondary" size="sm" className="mt-2" onClick={() => setEditing(true)}>
          {t('refunds.payment_refunds.enter_account')}
        </Button>
      )}
      {editing && (
        <form
          className="grid grid-cols-[1fr_1fr_1fr_auto] gap-2 mt-2 max-sm:grid-cols-1"
          onSubmit={submit}
        >
          <Select
            aria-label={t('refunds.form.bank_name')}
            value={form.watch('code')}
            onChange={(v) => form.setValue('code', v)}
            options={(banks.data ?? []).map((b) => ({ value: b.code, label: b.name }))}
          />
          <Input
            placeholder={t('refunds.form.account')}
            aria-label={t('refunds.form.account')}
            inputMode="numeric"
            error={err(form.formState.errors.accountNumber?.message)}
            {...form.register('accountNumber', {
              onChange: (e) => form.setValue('accountNumber', e.target.value.replace(/\D/g, '')),
            })}
          />
          <Input
            placeholder={t('refunds.form.holder')}
            aria-label={t('refunds.form.holder')}
            error={err(form.formState.errors.holder?.message)}
            {...form.register('holder')}
          />
          <Button type="submit" size="sm" loading={save.isPending}>
            {t('common.action.save')}
          </Button>
        </form>
      )}
    </div>
  );
}
