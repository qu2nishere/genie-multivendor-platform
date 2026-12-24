// Giao dịch ngân hàng chưa khớp (API_SPEC 11.20; plan sửa sổ cái L02.06): danh sách giao dịch SePay chưa khớp,
// lý do bằng tiếng Việt, số lần hệ thống đã tự thử, nút "Khớp lại" (PROCESS_PAYOUT). Tiền ra lỗi khi ghi nhận có
// cảnh báo "tiền đã rời tài khoản — không chuyển lại".
import { useState } from 'react';
import { useAdminMe } from '@/features/admin-system';
import { errorMessage } from '@/shared/api/errors';
import { can } from '@/shared/auth/permissions';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { formatDateTime, formatVND } from '@/shared/lib/format';
import { Badge, Button, Select, Skeleton, TablePager, toast } from '@/shared/ui';
import { useRematch, useUnmatchedBankTransactions } from '../application/useBankTransactions';
import { canRematch, isKnownReason, isOutgoingError } from '../domain/bank.rules';
import type { BankTransaction, BankTransferType } from '../domain/bank.types';

const th = 'px-3 py-[11px] whitespace-nowrap font-semibold text-xs text-muted text-left bg-gray-25';
const td = 'px-3 py-3 align-top';

export default function BankTransactionsPage() {
  const { t, locale } = useT();
  const { query: list, filters, setFilters, pager } = useUnmatchedBankTransactions();
  const rows = list.data?.items ?? [];
  const mayRematch = can(useAdminMe().data?.permissions, 'PROCESS_PAYOUT');
  const rematch = useRematch();
  const [busy, setBusy] = useState<number | null>(null);

  const reasonLabel = (b: BankTransaction) =>
    isKnownReason(b.reason) ? t(`admin-finance.bank.reasons.${b.reason}`) : (b.note ?? '—');

  const doRematch = async (b: BankTransaction) => {
    setBusy(b.id);
    try {
      const after = await rematch.mutateAsync(b.id);
      if (after.status === 'MATCHED') toast.success(t('admin-finance.bank.matched'));
      else toast.info(t('admin-finance.bank.still_unmatched'));
    } catch (e) {
      toast.error(errorMessage(e, t));
    } finally {
      setBusy(null);
    }
  };

  return (
    <div className="max-w-[1180px]">
      <div className="flex items-center gap-2.5 mb-3.5 flex-wrap">
        <span className="text-sm text-muted flex-1 min-w-[260px]">
          {t('admin-finance.bank.desc')}
        </span>
        <Select<BankTransferType | ''>
          className="w-[200px] max-sm:w-full"
          aria-label={t('admin-finance.bank.type_filter')}
          value={filters.type}
          onChange={(type) => setFilters({ type })}
          options={[
            { value: '', label: t('admin-finance.bank.all_types') },
            { value: 'IN', label: t('admin-finance.bank.types.IN') },
            { value: 'OUT', label: t('admin-finance.bank.types.OUT') },
          ]}
        />
      </div>
      <div className="bg-surface-card rounded-lg shadow-sm">
        <div className="relative overflow-x-auto">
          {list.isPending ? (
            <Skeleton lines={5} className="m-5" />
          ) : list.isError ? (
            <p className="p-8 text-center text-base text-red-600">{errorMessage(list.error, t)}</p>
          ) : (
            <table className="w-full min-w-[920px] border-collapse tabular-nums">
              <thead>
                <tr>
                  <th className={th}>{t('admin-finance.bank.col.time')}</th>
                  <th className={th}>{t('admin-finance.bank.col.type')}</th>
                  <th className={cn(th, 'text-right')}>{t('admin-finance.bank.col.amount')}</th>
                  <th className={th}>{t('admin-finance.bank.col.content')}</th>
                  <th className={th}>{t('admin-finance.bank.col.reason')}</th>
                  <th className={th}>{t('admin-finance.bank.col.retries')}</th>
                  <th className={th} aria-label={t('admin-finance.bank.col.action')} />
                </tr>
              </thead>
              <tbody>
                {rows.length === 0 && (
                  <tr>
                    <td colSpan={7} className="p-8 text-center text-base text-muted">
                      {t('admin-finance.bank.empty')}
                    </td>
                  </tr>
                )}
                {rows.map((b) => (
                  <tr
                    key={b.id}
                    className="border-0 border-t border-solid border-line-subtle text-[13px] text-body"
                  >
                    <td className={cn(td, 'font-mono text-xs text-muted whitespace-nowrap')}>
                      {formatDateTime(b.transactionDate ?? b.createdAt, { locale })}
                      <div className="text-subtle">SePay #{b.sepayId}</div>
                    </td>
                    <td className={td}>
                      <Badge variant={b.transferType === 'IN' ? 'success' : 'warning'}>
                        {t(`admin-finance.bank.types.${b.transferType}`)}
                      </Badge>
                    </td>
                    <td
                      className={cn(td, 'text-right font-semibold text-strong whitespace-nowrap')}
                    >
                      {formatVND(b.amount, { locale })}
                    </td>
                    <td className={cn(td, 'max-w-[260px] break-words')}>
                      <span className="font-mono text-xs">{b.content ?? '—'}</span>
                      {b.referenceCode && (
                        <div className="font-mono text-xs text-subtle">{b.referenceCode}</div>
                      )}
                    </td>
                    <td className={cn(td, 'max-w-[280px]')}>
                      <div>{reasonLabel(b)}</div>
                      {isOutgoingError(b) && (
                        <div className="text-xs text-red-600 font-semibold mt-1">
                          {t('admin-finance.bank.do_not_resend')}
                        </div>
                      )}
                    </td>
                    <td className={cn(td, 'whitespace-nowrap text-xs')}>
                      {t('admin-finance.bank.retry_count', { n: b.retryCount })}
                      {b.autoRetry && (
                        <div className="text-subtle">{t('admin-finance.bank.auto_retry')}</div>
                      )}
                    </td>
                    <td className={cn(td, 'text-right whitespace-nowrap')}>
                      {mayRematch && canRematch(b) && (
                        <Button
                          variant="secondary"
                          size="sm"
                          iconLeft="refresh-cw"
                          loading={busy === b.id}
                          onClick={() => void doRematch(b)}
                        >
                          {t('admin-finance.bank.rematch')}
                        </Button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
        {pager && <TablePager {...pager} unit={t('ui.unit.transaction')} />}
      </div>
    </div>
  );
}
