// Hàng thất lạc & đòi hãng (API_SPEC 11.19; policy 10.6; plan sửa sổ cái L04.04): tab theo trạng thái (chờ xác minh lên
// đầu), bảng khoản đòi, hộp chi tiết có hành trình vận đơn + xem trước tiền khách / shop / sàn; "Xác nhận thất lạc" và
// "Hãng đã tìm thấy" (ghi chú bắt buộc) đều hỏi lại trước khi gửi.
import { useState } from 'react';
import { useAdminMe } from '@/features/admin-system';
import { errorMessage } from '@/shared/api/errors';
import { can } from '@/shared/auth/permissions';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { hasKey } from '@/shared/lib/i18n';
import { formatDateTime, formatVND } from '@/shared/lib/format';
import {
  Badge,
  Button,
  ClearFilters,
  EmptyList,
  Input,
  Modal,
  Select,
  Skeleton,
  TablePager,
  Tabs,
  toast,
} from '@/shared/ui';
import {
  useCarrierClaim,
  useCarrierClaims,
  useClaimCommand,
  type ClaimCommand,
} from '../application/useCarrierClaims';
import {
  canReview,
  CLAIM_CARRIERS,
  CLAIM_KINDS,
  CLAIM_STATUSES,
  CLAIM_TONE,
} from '../domain/claim.rules';

const th = 'px-3 py-[11px] whitespace-nowrap font-semibold text-xs text-muted text-left bg-gray-25';
const td = 'px-3 py-3 whitespace-nowrap';

export default function CarrierClaimsPage() {
  const { t, locale } = useT();
  const [openId, setOpenId] = useState<number | null>(null);
  const { query: list, filters, setFilters, filtered, clearFilters, pager } = useCarrierClaims();
  const rows = list.data?.items ?? [];
  const counts = list.data?.counts;
  const money = (n: number) => formatVND(n, { locale });

  return (
    <div className="max-w-[1180px]">
      <p className="text-sm text-muted mt-0 mb-3.5">{t('admin-disputes.claims.desc')}</p>
      <Tabs
        value={filters.tab}
        onChange={(tab) => setFilters({ tab })}
        items={CLAIM_STATUSES.map((s) => ({
          id: s,
          label: t(`admin-disputes.claims.status.${s}`),
          badge: counts?.[s] ? counts[s] : undefined,
        }))}
      />
      <div className="flex gap-3 mt-3 flex-wrap">
        <Select
          className="w-[220px] max-sm:w-full"
          aria-label={t('admin-disputes.claims.kind_filter')}
          value={filters.kind}
          onChange={(kind) => setFilters({ kind })}
          options={(['', ...CLAIM_KINDS] as const).map((k) => ({
            value: k,
            label: t(k ? `admin-disputes.claims.kind.${k}` : 'ui.filter.all_kinds'),
          }))}
        />
        <Select
          className="w-[200px] max-sm:w-full"
          aria-label={t('admin-disputes.claims.carrier_filter')}
          value={filters.carrier}
          onChange={(carrier) => setFilters({ carrier })}
          options={[
            { value: '', label: t('ui.filter.all_carriers') },
            ...Object.entries(CLAIM_CARRIERS).map(([value, label]) => ({ value, label })),
          ]}
        />
        <ClearFilters show={filtered} onClick={clearFilters} />
      </div>
      <div className="bg-surface-card rounded-lg shadow-sm mt-3">
        <div className="relative overflow-x-auto">
          {list.isPending ? (
            <Skeleton lines={5} className="m-5" />
          ) : list.isError ? (
            <p className="p-8 text-center text-base text-red-600">{errorMessage(list.error, t)}</p>
          ) : (
            <table className="w-full min-w-[880px] border-collapse tabular-nums">
              <thead>
                <tr>
                  <th className={th}>{t('admin-disputes.claims.col.claim')}</th>
                  <th className={th}>{t('admin-disputes.claims.col.order')}</th>
                  <th className={th}>{t('admin-disputes.claims.col.kind')}</th>
                  <th className={th}>{t('admin-disputes.claims.col.carrier')}</th>
                  <th className={cn(th, 'text-right')}>
                    {t('admin-disputes.claims.col.advanced')}
                  </th>
                  <th className={cn(th, 'text-right')}>
                    {t('admin-disputes.claims.col.suggested')}
                  </th>
                  <th className={th}>{t('admin-disputes.claims.col.created')}</th>
                </tr>
              </thead>
              <tbody>
                {rows.length === 0 && (
                  <tr>
                    <td colSpan={7}>
                      <EmptyList
                        text={t('admin-disputes.claims.empty')}
                        filtered={filtered}
                        onClear={clearFilters}
                      />
                    </td>
                  </tr>
                )}
                {rows.map((c) => (
                  <tr
                    key={c.id}
                    className="border-0 border-t border-solid border-line-subtle text-[13px] text-body"
                  >
                    <td className={td}>
                      <button
                        type="button"
                        className="font-mono text-xs text-primary underline bg-transparent border-0 p-0 cursor-pointer"
                        onClick={() => setOpenId(c.id)}
                      >
                        #{c.id}
                      </button>
                    </td>
                    <td className={cn(td, 'font-mono text-xs')}>
                      {c.orderCode ?? `#${c.orderId}`}
                    </td>
                    <td className={td}>{t(`admin-disputes.claims.kind.${c.kind}`)}</td>
                    <td className={td}>
                      {CLAIM_CARRIERS[c.carrier] ?? c.carrier}
                      {c.trackingCode && (
                        <div className="font-mono text-xs text-subtle">{c.trackingCode}</div>
                      )}
                    </td>
                    <td className={cn(td, 'text-right')}>{money(c.advancedAmount)}</td>
                    <td className={cn(td, 'text-right text-muted')}>{money(c.suggestedAmount)}</td>
                    <td className={cn(td, 'font-mono text-xs text-muted')}>
                      {formatDateTime(c.createdAt, { locale })}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
        {pager && <TablePager {...pager} unit={t('ui.unit.claim')} />}
      </div>
      <ClaimModal id={openId} onClose={() => setOpenId(null)} />
    </div>
  );
}

function ClaimModal({ id, onClose }: { id: number | null; onClose: () => void }) {
  const { t, locale } = useT();
  const detail = useCarrierClaim(id);
  const command = useClaimCommand();
  const perms = useAdminMe().data?.permissions;
  const mayReview = can(perms, 'HANDLE_DISPUTE');
  const mayWriteOff = can(perms, 'PROCESS_PAYOUT');
  const [asking, setAsking] = useState<'confirm' | 'dismiss' | 'write_off' | null>(null);
  const [note, setNote] = useState('');
  const c = detail.data;
  const money = (n: number) => formatVND(n, { locale });

  const run = async (cmd: ClaimCommand, done: string) => {
    try {
      await command.mutateAsync(cmd);
      toast.success(done);
      setAsking(null);
      setNote('');
      onClose();
    } catch (e) {
      toast.error(errorMessage(e, t));
    }
  };

  return (
    <Modal
      open={id != null}
      onClose={() => {
        setAsking(null);
        onClose();
      }}
      title={c ? t('admin-disputes.claims.detail_title', { id: c.id }) : ''}
      width={640}
      footer={
        c && mayReview && canReview(c) ? (
          asking == null ? (
            <>
              <Button variant="ghost" onClick={() => setAsking('dismiss')}>
                {t('admin-disputes.claims.dismiss')}
              </Button>
              <Button variant="primary" onClick={() => setAsking('confirm')}>
                {t('admin-disputes.claims.confirm')}
              </Button>
            </>
          ) : (
            <>
              <Button variant="ghost" onClick={() => setAsking(null)}>
                {t('common.action.cancel')}
              </Button>
              <Button
                variant={asking === 'confirm' ? 'primary' : 'secondary'}
                loading={command.isPending}
                disabled={asking === 'dismiss' && note.trim() === ''}
                onClick={() =>
                  void run(
                    asking === 'confirm'
                      ? { kind: 'confirm', id: c.id }
                      : { kind: 'dismiss', id: c.id, note: note.trim() },
                    t(
                      asking === 'confirm'
                        ? 'admin-disputes.claims.confirmed'
                        : 'admin-disputes.claims.dismissed',
                    ),
                  )
                }
              >
                {t(
                  asking === 'confirm'
                    ? 'admin-disputes.claims.confirm_sure'
                    : 'admin-disputes.claims.dismiss_sure',
                )}
              </Button>
            </>
          )
        ) : c && mayWriteOff && c.status === 'OPEN' ? (
          asking === 'write_off' ? (
            <>
              <Button variant="ghost" onClick={() => setAsking(null)}>
                {t('common.action.cancel')}
              </Button>
              <Button
                variant="secondary"
                loading={command.isPending}
                disabled={note.trim() === ''}
                onClick={() =>
                  void run(
                    { kind: 'write_off', id: c.id, reason: note.trim() },
                    t('admin-disputes.claims.written_off'),
                  )
                }
              >
                {t('admin-disputes.claims.write_off_sure')}
              </Button>
            </>
          ) : (
            <Button variant="ghost" onClick={() => setAsking('write_off')}>
              {t('admin-disputes.claims.write_off')}
            </Button>
          )
        ) : undefined
      }
    >
      {!c ? (
        <Skeleton lines={6} />
      ) : (
        <div className="flex flex-col gap-4 text-sm text-body">
          <div className="flex gap-2 flex-wrap items-center">
            <Badge variant={CLAIM_TONE[c.status]}>
              {t(`admin-disputes.claims.status.${c.status}`)}
            </Badge>
            <span>{t(`admin-disputes.claims.kind.${c.kind}`)}</span>
            <span className="font-mono text-xs text-muted">
              {c.orderCode} · {CLAIM_CARRIERS[c.carrier] ?? c.carrier} {c.trackingCode ?? ''}
            </span>
          </div>
          <dl className="grid grid-cols-2 gap-x-6 gap-y-2 m-0 max-sm:grid-cols-1">
            <dt className="text-muted">{t('admin-disputes.claims.preview.customer')}</dt>
            <dd className="m-0 font-semibold">
              {c.paymentMethod === 'COD' && c.kind === 'LOST_OUTBOUND'
                ? t('admin-disputes.claims.preview.cod_free')
                : money(c.preview.customerCash)}
              {c.preview.customerCoins > 0 &&
                ` · ${t('admin-disputes.claims.preview.coins', { n: c.preview.customerCoins })}`}
            </dd>
            <dt className="text-muted">{t('admin-disputes.claims.preview.vendor')}</dt>
            <dd className="m-0 font-semibold">{money(c.preview.vendorNet)}</dd>
            <dt className="text-muted">{t('admin-disputes.claims.preview.platform')}</dt>
            <dd className="m-0 font-semibold">{money(c.preview.platformAdvance)}</dd>
            <dt className="text-muted">{t('admin-disputes.claims.col.suggested')}</dt>
            <dd className="m-0">{money(c.suggestedAmount)}</dd>
          </dl>
          {c.events.length > 0 && (
            <ol className="m-0 pl-5 flex flex-col gap-1">
              {c.events.map((e, i) => (
                <li key={`${e.occurredAt}-${i}`}>
                  <span className="font-mono text-xs text-muted">
                    {formatDateTime(e.occurredAt, { locale })}
                  </span>{' '}
                  <b>
                    {hasKey(`seller-orders.shipment.${e.status}`)
                      ? t(`seller-orders.shipment.${e.status}`)
                      : e.status}
                  </b>
                  {e.location && ` · ${e.location}`}
                  {e.description && ` · ${e.description}`}
                </li>
              ))}
            </ol>
          )}
          {asking === 'confirm' && (
            <p className="m-0 px-3 py-2 rounded-md bg-amber-50 text-sm">
              {t(
                c.kind === 'LOST_RETURN'
                  ? 'admin-disputes.claims.confirm_hint_return'
                  : 'admin-disputes.claims.confirm_hint',
              )}
            </p>
          )}
          {(asking === 'dismiss' || asking === 'write_off') && (
            <Input
              label={t(
                asking === 'write_off'
                  ? 'admin-disputes.claims.write_off_reason'
                  : 'admin-disputes.claims.note',
              )}
              value={note}
              maxLength={500}
              onChange={(e) => setNote(e.target.value)}
              placeholder={t('admin-disputes.claims.note_placeholder')}
            />
          )}
        </div>
      )}
    </Modal>
  );
}
