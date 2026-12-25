// Sổ cái tài chính (prototype admin/Finance.jsx Ledger) — plan G12.28: "Append-only · bất biến", tìm mã
// tham chiếu / tài khoản, lọc sự kiện, bảng Seq / Thời gian / Sự kiện / Tham chiếu / Tài khoản / Nợ / Có,
// "Tải thêm" theo con trỏ (API 11.9 limit 50), Xuất sổ cái CSV (mọi dòng khớp bộ lọc).
import { useState } from 'react';
import { errorMessage } from '@/shared/api/errors';
import { useSearchText, useUrlFilters } from '@/shared/hooks/usePagedQuery';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { downloadBlob, downloadCsv } from '@/shared/lib/csv';
import { dateRangeSpec, spanIssue, spanOf } from '@/shared/lib/dateRange';
import { formatDateTime, formatVND } from '@/shared/lib/format';
import {
  Badge,
  Button,
  ClearFilters,
  DateRangeFilter,
  EmptyList,
  Icon,
  Input,
  Modal,
  Select,
  Skeleton,
  toast,
} from '@/shared/ui';
import {
  exportLedger,
  ledgerToday,
  listAllLedger,
  useLedger,
  useLedgerCheck,
} from '../application/useFinance';
import { EVENT_TONE, LEDGER_ACCOUNTS, LEDGER_CHECKS, LEDGER_EVENTS } from '../domain/finance.rules';
import type { LedgerCheck } from '../domain/finance.types';

const th = 'px-3 py-[11px] whitespace-nowrap font-semibold text-xs text-muted text-left bg-gray-25';
const td = 'px-3 py-3 whitespace-nowrap';
const FILTERS = {
  ...dateRangeSpec,
  event: ['', ...LEDGER_EVENTS],
  account: ['', ...LEDGER_ACCOUNTS],
  q: null,
} as const;

export default function LedgerPage() {
  const { t, locale } = useT();
  const { filters, setFilters, filtered, clearFilters } = useUrlFilters(FILTERS);
  const [q, setQ] = useSearchText(filters.q, (v) => setFilters({ q: v }));
  const [exporting, setExporting] = useState(false);
  const [checks, setChecks] = useState<LedgerCheck[] | null>(null);
  const check = useLedgerCheck();
  const today = ledgerToday();
  const issue = spanIssue(filters, today);
  const filter = {
    eventType: filters.event || undefined,
    q: filters.q || undefined,
    account: filters.account || undefined,
    ...spanOf(filters, today),
  };
  const ledger = useLedger(filter, !issue);
  const rows = ledger.data?.pages.flatMap((p) => p.items) ?? [];
  const money = (v: number | null) => (v ? formatVND(v, { locale }) : '—');

  const exportCsv = async () => {
    setExporting(true);
    try {
      const file = await exportLedger(filter);
      if (file) {
        // API thật: CSV do server sinh (BOM, chống chèn công thức, giờ Việt Nam, ≤ 100.000 dòng)
        downloadBlob(file.fileName, file.blob);
        if (file.truncated) toast.info(t('admin-finance.ledger.export_truncated'));
        return;
      }
      const all = await listAllLedger(filter);
      downloadCsv('so-cai-tai-chinh.csv', [
        [
          t('admin-finance.ledger.col.seq'),
          t('admin-finance.ledger.col.time'),
          t('admin-finance.ledger.col.event'),
          t('admin-finance.ledger.col.ref'),
          t('admin-finance.ledger.col.account'),
          t('admin-finance.ledger.col.debit'),
          t('admin-finance.ledger.col.credit'),
        ],
        ...all.map((r) => [
          r.seq,
          formatDateTime(r.createdAt, { locale }),
          r.eventType,
          r.reference,
          r.account,
          r.debit,
          r.credit,
        ]),
      ]);
    } catch (e) {
      toast.error(errorMessage(e, t));
    } finally {
      setExporting(false);
    }
  };

  return (
    <div className="max-w-[1180px]">
      <div className="flex items-center gap-2.5 mb-3.5 flex-wrap">
        <Badge variant="neutral" icon="lock">
          {t('admin-finance.ledger.append_only')}
        </Badge>
        <span className="text-sm text-muted">{t('admin-finance.ledger.desc')}</span>
        <Button
          variant="secondary"
          size="sm"
          iconLeft="shield-check"
          className="ml-auto"
          loading={check.isPending}
          onClick={() =>
            check.mutate(undefined, {
              onSuccess: setChecks,
              onError: (e) => toast.error(errorMessage(e, t)),
            })
          }
        >
          {t('admin-finance.ledger.check.run')}
        </Button>
        <Button
          variant="secondary"
          size="sm"
          iconLeft="download"
          disabled={!!issue}
          loading={exporting}
          onClick={() => void exportCsv()}
        >
          {t('admin-finance.ledger.export')}
        </Button>
      </div>
      <div className="flex items-start gap-3 mb-3 flex-wrap">
        <Input
          aria-label={t('admin-finance.ledger.search')}
          wrapperClassName="flex-1 max-w-[360px] min-w-[220px]"
          iconLeft="search"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          placeholder={t('admin-finance.ledger.search_placeholder')}
        />
        <DateRangeFilter compact value={filters} today={today} onChange={setFilters} />
        <Select
          className="w-[240px] max-sm:w-full"
          aria-label={t('admin-finance.ledger.event_filter')}
          value={filters.event}
          onChange={(event) => setFilters({ event })}
          options={[
            { value: '', label: t('admin-finance.ledger.all_events') },
            ...LEDGER_EVENTS.map((x) => ({
              value: x,
              label: `${x} · ${t(`admin-finance.ledger.events.${x}`)}`,
            })),
          ]}
        />
        <Select
          className="w-[240px] max-sm:w-full"
          aria-label={t('admin-finance.ledger.account_filter')}
          value={filters.account}
          onChange={(account) => setFilters({ account })}
          options={[
            { value: '', label: t('admin-finance.ledger.all_accounts') },
            ...LEDGER_ACCOUNTS.map((x) => ({
              value: x,
              label: t(`admin-finance.ledger.accounts.${x}`),
            })),
          ]}
        />
        <ClearFilters show={filtered} onClick={clearFilters} />
      </div>
      <div className="bg-surface-card rounded-lg shadow-sm overflow-x-auto">
        {ledger.isPending ? (
          <Skeleton lines={6} className="m-5" />
        ) : (
          <table className="w-full min-w-[900px] border-collapse tabular-nums">
            <thead>
              <tr>
                <th className={th}>{t('admin-finance.ledger.col.seq')}</th>
                <th className={th}>{t('admin-finance.ledger.col.time')}</th>
                <th className={th}>{t('admin-finance.ledger.col.event')}</th>
                <th className={th}>{t('admin-finance.ledger.col.ref')}</th>
                <th className={th}>{t('admin-finance.ledger.col.account')}</th>
                <th className={cn(th, 'text-right')}>{t('admin-finance.ledger.col.debit')}</th>
                <th className={cn(th, 'text-right')}>{t('admin-finance.ledger.col.credit')}</th>
              </tr>
            </thead>
            <tbody>
              {rows.length === 0 && (
                <tr>
                  <td colSpan={7}>
                    <EmptyList
                      text={t('admin-finance.ledger.empty')}
                      filtered={filtered}
                      onClear={clearFilters}
                    />
                  </td>
                </tr>
              )}
              {rows.map((r) => (
                <tr
                  key={r.seq}
                  className="border-0 border-t border-solid border-line-subtle text-[13px] text-body"
                >
                  <td className={cn(td, 'font-mono text-subtle')}>#{r.seq}</td>
                  <td className={cn(td, 'font-mono text-muted text-xs')}>
                    {formatDateTime(r.createdAt, { locale })}
                  </td>
                  <td className={td}>
                    <Badge variant={EVENT_TONE[r.eventType]} title={r.eventType}>
                      {t(`admin-finance.ledger.events.${r.eventType}`)}
                    </Badge>
                  </td>
                  <td className={cn(td, 'font-mono text-xs')}>
                    {r.reference.startsWith('STL-') ? (
                      <a href="/admin/settlements" className="text-primary underline">
                        {r.reference}
                      </a>
                    ) : (
                      r.reference
                    )}
                  </td>
                  <td className={td}>{t(`admin-finance.ledger.accounts.${r.account}`)}</td>
                  <td
                    className={cn(
                      td,
                      'text-right',
                      r.debit ? 'text-strong font-semibold' : 'text-disabled',
                    )}
                  >
                    {money(r.debit)}
                  </td>
                  <td
                    className={cn(
                      td,
                      'text-right',
                      r.credit ? 'text-strong font-semibold' : 'text-disabled',
                    )}
                  >
                    {money(r.credit)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
      {ledger.hasNextPage && (
        <div className="text-center mt-3">
          <Button
            variant="outline"
            size="sm"
            loading={ledger.isFetchingNextPage}
            onClick={() => void ledger.fetchNextPage()}
          >
            <Icon name="chevron-down" size={16} />
            {t('admin-finance.ledger.more')}
          </Button>
        </div>
      )}
      <CheckModal checks={checks} onClose={() => setChecks(null)} />
    </div>
  );
}

/** Kết quả "Chạy đối soát": khớp hết, hoặc từng phép kiểm lệch kèm mã đối tượng cần xem. */
function CheckModal({ checks, onClose }: { checks: LedgerCheck[] | null; onClose: () => void }) {
  const { t } = useT();
  const known: readonly string[] = LEDGER_CHECKS;
  return (
    <Modal
      open={checks !== null}
      onClose={onClose}
      title={t('admin-finance.ledger.check.title')}
      width={560}
      footer={
        <Button variant="secondary" onClick={onClose}>
          {t('common.action.close')}
        </Button>
      }
    >
      {checks?.length === 0 ? (
        <p className="m-0 flex items-start gap-2 text-sm text-body">
          <Icon name="circle-check" size={18} className="flex-none mt-0.5 text-mint-600" />
          {t('admin-finance.ledger.check.clean', { count: LEDGER_CHECKS.length })}
        </p>
      ) : (
        <div className="flex flex-col gap-3 text-sm text-body">
          <p className="m-0">{t('admin-finance.ledger.check.found')}</p>
          <ul className="m-0 p-0 list-none flex flex-col gap-3">
            {checks?.map((c) => (
              <li key={c.code} className="px-3 py-2.5 rounded-md bg-red-50">
                <b className="text-strong">
                  {known.includes(c.code)
                    ? t(`admin-finance.ledger.check.codes.${c.code}`)
                    : c.code}{' '}
                  ({c.items.length})
                </b>
                <div className="mt-1 font-mono text-xs break-words max-h-[120px] overflow-y-auto">
                  {c.items.join(', ')}
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}
    </Modal>
  );
}
