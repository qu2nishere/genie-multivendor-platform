// Tất toán (API_SPEC 11.21; policy 9.4; plan sửa sổ cái L07.01–L07.02): bốn ô số dư cần đưa về 0, lịch sử phiếu, hộp lập
// phiếu cho ba loại (VNPay chuyển về, trả hãng, hãng đền) — chọn giao dịch ngân hàng, xem trước bút toán, cảnh báo chênh lệch.
import { useMemo, useState } from 'react';
import { useOpenCarrierClaims } from '@/features/admin-disputes';
import { useAdminMe } from '@/features/admin-system';
import { errorMessage } from '@/shared/api/errors';
import { can } from '@/shared/auth/permissions';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { formatDateTime, formatVND } from '@/shared/lib/format';
import {
  Badge,
  Button,
  Checkbox,
  ClearFilters,
  EmptyList,
  Input,
  Modal,
  ModalCancel,
  Select,
  Skeleton,
  TablePager,
  toast,
} from '@/shared/ui';
import { useIncomingBankTransactions } from '../application/useBankTransactions';
import {
  useCancelSettlement,
  useCarrierPayables,
  useCreateSettlement,
  useSettlementBalances,
  useSettlements,
} from '../application/useSettlements';
import {
  balanced,
  canCancel,
  previewEntries,
  SETTLEMENT_KINDS,
  SETTLEMENT_STATUSES,
} from '../domain/settlement.rules';
import type { Settlement, SettlementInput, SettlementKind } from '../domain/settlement.types';

const CARRIERS = ['GHN', 'GHTK', 'VIETTEL_POST', 'JNT_EXPRESS', 'GENIE_EXPRESS'];
const th = 'px-3 py-[11px] whitespace-nowrap font-semibold text-xs text-muted text-left bg-gray-25';
const td = 'px-3 py-3 whitespace-nowrap';
const toNum = (s: string) => Number(s.replace(/\D/g, '') || 0);

export default function SettlementsPage() {
  const { t, locale } = useT();
  const balances = useSettlementBalances();
  const { query: list, filters, setFilters, filtered, clearFilters, pager } = useSettlements();
  const cancel = useCancelSettlement();
  const mayCreate = can(useAdminMe().data?.permissions, 'PROCESS_PAYOUT');
  const [creating, setCreating] = useState(false);
  const money = (n: number) => formatVND(n, { locale });
  const b = balances.data;
  const tiles = b
    ? [
        ['gateway_clearing', b.gatewayClearing],
        ['shipping_payable', b.shippingPayable],
        ['carrier_claim_receivable', b.carrierClaimReceivable],
        ['customer_refund_payable', b.customerRefundPayable],
      ]
    : [];

  return (
    <div className="max-w-[1180px]">
      <div className="flex items-center gap-2.5 mb-3.5 flex-wrap">
        <span className="text-sm text-muted flex-1 min-w-[260px]">
          {t('admin-finance.settlement.desc')}
        </span>
        {mayCreate && (
          <Button iconLeft="plus" onClick={() => setCreating(true)}>
            {t('admin-finance.settlement.create')}
          </Button>
        )}
      </div>
      <div className="grid grid-cols-4 gap-3 mb-4 max-lg:grid-cols-2 max-sm:grid-cols-1">
        {balances.isPending
          ? [0, 1, 2, 3].map((i) => <Skeleton key={i} className="h-[84px]" rounded="lg" />)
          : tiles.map(([k, v]) => (
              <div key={k as string} className="bg-surface-card rounded-lg shadow-sm p-4">
                <div className="text-xs text-muted">
                  {t(`admin-finance.settlement.balance.${k as string}`)}
                </div>
                <div className="text-xl font-bold text-strong tabular-nums mt-1">
                  {money(v as number)}
                </div>
              </div>
            ))}
      </div>
      <div className="flex gap-3 mb-3 flex-wrap">
        <Select
          className="w-[240px] max-sm:w-full"
          aria-label={t('admin-finance.settlement.kind_filter')}
          value={filters.kind}
          onChange={(kind) => setFilters({ kind })}
          options={(['', ...SETTLEMENT_KINDS] as const).map((k) => ({
            value: k,
            label: t(k ? `admin-finance.settlement.kind.${k}` : 'ui.filter.all_kinds'),
          }))}
        />
        <Select
          className="w-[200px] max-sm:w-full"
          aria-label={t('admin-finance.settlement.status_filter')}
          value={filters.status}
          onChange={(status) => setFilters({ status })}
          options={(['', ...SETTLEMENT_STATUSES] as const).map((s) => ({
            value: s,
            label: t(s ? `admin-finance.settlement.status.${s}` : 'ui.filter.all_statuses'),
          }))}
        />
        <ClearFilters show={filtered} onClick={clearFilters} />
      </div>
      <div className="bg-surface-card rounded-lg shadow-sm">
        <div className="relative overflow-x-auto">
          {list.isPending ? (
            <Skeleton lines={5} className="m-5" />
          ) : (
            <table className="w-full min-w-[860px] border-collapse tabular-nums">
              <thead>
                <tr>
                  <th className={th}>{t('admin-finance.settlement.col.code')}</th>
                  <th className={th}>{t('admin-finance.settlement.col.kind')}</th>
                  <th className={th}>{t('admin-finance.settlement.col.counterparty')}</th>
                  <th className={cn(th, 'text-right')}>
                    {t('admin-finance.settlement.col.settled')}
                  </th>
                  <th className={cn(th, 'text-right')}>{t('admin-finance.settlement.col.bank')}</th>
                  <th className={cn(th, 'text-right')}>
                    {t('admin-finance.settlement.col.difference')}
                  </th>
                  <th className={th}>{t('admin-finance.settlement.col.status')}</th>
                  <th className={th} aria-label={t('admin-finance.settlement.col.action')} />
                </tr>
              </thead>
              <tbody>
                {(list.data?.items ?? []).length === 0 && (
                  <tr>
                    <td colSpan={8}>
                      <EmptyList
                        text={t('admin-finance.settlement.empty')}
                        filtered={filtered}
                        onClear={clearFilters}
                      />
                    </td>
                  </tr>
                )}
                {(list.data?.items ?? []).map((s) => (
                  <tr
                    key={s.id}
                    className="border-0 border-t border-solid border-line-subtle text-[13px] text-body"
                  >
                    <td className={cn(td, 'font-mono text-xs')}>
                      {s.code}
                      <div className="text-subtle">{formatDateTime(s.createdAt, { locale })}</div>
                    </td>
                    <td className={td}>{t(`admin-finance.settlement.kind.${s.kind}`)}</td>
                    <td className={td}>{s.counterparty}</td>
                    <td className={cn(td, 'text-right')}>{money(s.settledAmount)}</td>
                    <td className={cn(td, 'text-right')}>{money(s.bankAmount)}</td>
                    <td
                      className={cn(td, 'text-right', s.differenceAmount !== 0 && 'text-red-600')}
                    >
                      {money(s.differenceAmount)}
                    </td>
                    <td className={td}>
                      <Badge
                        variant={
                          s.status === 'POSTED'
                            ? 'success'
                            : s.status === 'PENDING'
                              ? 'warning'
                              : 'neutral'
                        }
                      >
                        {t(`admin-finance.settlement.status.${s.status}`)}
                      </Badge>
                      {s.transfer && (
                        <div className="text-xs text-muted mt-1">
                          {t('admin-finance.settlement.transfer', {
                            content: s.transfer.content,
                            amount: money(s.transfer.amount),
                          })}
                        </div>
                      )}
                    </td>
                    <td className={cn(td, 'text-right')}>
                      {mayCreate && canCancel(s) && (
                        <Button
                          size="sm"
                          variant="ghost"
                          loading={cancel.isPending}
                          onClick={() =>
                            void cancel
                              .mutateAsync(s.id)
                              .then(() => toast.success(t('admin-finance.settlement.cancelled')))
                              .catch((e: unknown) => toast.error(errorMessage(e, t)))
                          }
                        >
                          {t('common.action.cancel')}
                        </Button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
        {pager && <TablePager {...pager} unit={t('ui.unit.slip')} />}
      </div>
      <CreateModal open={creating} onClose={() => setCreating(false)} />
    </div>
  );
}

function CreateModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t, locale } = useT();
  const money = (n: number) => formatVND(n, { locale });
  const [kind, setKind] = useState<SettlementKind>('GATEWAY_PAYOUT');
  const [bankId, setBankId] = useState<number | null>(null);
  const [gross, setGross] = useState('');
  const [carrier, setCarrier] = useState('GHN');
  const [picked, setPicked] = useState<number[]>([]);
  const [invoice, setInvoice] = useState('');
  const [alloc, setAlloc] = useState<Record<number, string>>({});
  const [acceptShortfall, setAcceptShortfall] = useState(false);
  const [reason, setReason] = useState('');
  const [created, setCreated] = useState<Settlement | null>(null);
  const create = useCreateSettlement();
  const incoming = useIncomingBankTransactions(open);
  const payables = useCarrierPayables(open && kind === 'CARRIER_PAYMENT' ? carrier : null);
  const claims = useOpenCarrierClaims(open);
  const bankTx = (incoming.data ?? []).find((x) => x.id === bankId) ?? null;
  const owedTotal = (payables.data ?? [])
    .filter((p) => picked.includes(p.orderId))
    .reduce((n, p) => n + p.owed, 0);
  const outstanding = Object.fromEntries(
    (claims.data ?? []).map((c) => [c.id, c.outstandingAmount]),
  );

  const input: SettlementInput | null = useMemo(() => {
    if (kind === 'GATEWAY_PAYOUT')
      return bankId ? { kind, bankTransactionId: bankId, grossAmount: toNum(gross), reason } : null;
    if (kind === 'CARRIER_PAYMENT')
      return picked.length
        ? { kind, carrier, orderIds: picked, invoiceAmount: toNum(invoice) || owedTotal, reason }
        : null;
    const allocations = Object.entries(alloc)
      .map(([id, v]) => ({ claimId: Number(id), amount: toNum(v) }))
      .filter((a) => a.amount > 0);
    return bankId && allocations.length
      ? { kind, bankTransactionId: bankId, allocations, acceptShortfall, reason }
      : null;
  }, [kind, bankId, gross, carrier, picked, invoice, owedTotal, alloc, acceptShortfall, reason]);

  const lines = input
    ? previewEntries(input, {
        bankAmount:
          kind === 'CARRIER_PAYMENT' ? toNum(invoice) || owedTotal : (bankTx?.amount ?? 0),
        owedTotal,
        outstanding,
      })
    : [];
  const difference =
    kind === 'GATEWAY_PAYOUT'
      ? toNum(gross) - (bankTx?.amount ?? 0)
      : kind === 'CARRIER_PAYMENT'
        ? (toNum(invoice) || owedTotal) - owedTotal
        : 0;
  const allocTotal = Object.values(alloc).reduce((n, v) => n + toNum(v), 0);
  const allocMismatch =
    kind === 'CARRIER_COMPENSATION' && bankTx != null && allocTotal !== bankTx.amount;

  const close = () => {
    setCreated(null);
    setBankId(null);
    setGross('');
    setPicked([]);
    setInvoice('');
    setAlloc({});
    setReason('');
    onClose();
  };

  const submit = async () => {
    if (!input) return;
    try {
      const s: Settlement = await create.mutateAsync(input);
      toast.success(t('admin-finance.settlement.created'));
      if (s.transfer) setCreated(s);
      else close();
    } catch (e) {
      toast.error(errorMessage(e, t));
    }
  };

  return (
    <Modal
      open={open}
      onClose={close}
      width={680}
      title={t('admin-finance.settlement.create')}
      footer={
        created ? (
          <Button onClick={close}>{t('common.action.close')}</Button>
        ) : (
          <>
            <ModalCancel />
            <Button
              loading={create.isPending}
              disabled={!input || !balanced(lines) || allocMismatch}
              onClick={() => void submit()}
            >
              {t('admin-finance.settlement.submit')}
            </Button>
          </>
        )
      }
    >
      {created?.transfer ? (
        <p className="m-0 text-sm text-body">
          {t('admin-finance.settlement.transfer_now', {
            content: created.transfer.content,
            amount: money(created.transfer.amount),
          })}
        </p>
      ) : (
        <div className="flex flex-col gap-3 text-sm">
          <Select<SettlementKind>
            label={t('admin-finance.settlement.col.kind')}
            value={kind}
            onChange={(v) => {
              setKind(v);
              setBankId(null);
            }}
            options={SETTLEMENT_KINDS.map((k) => ({
              value: k,
              label: t(`admin-finance.settlement.kind.${k}`),
            }))}
          />
          {kind !== 'CARRIER_PAYMENT' && (
            <Select<string>
              label={t('admin-finance.settlement.bank_tx')}
              value={bankId == null ? '' : String(bankId)}
              onChange={(v) => setBankId(v ? Number(v) : null)}
              options={[
                { value: '', label: t('admin-finance.settlement.pick_bank_tx') },
                ...(incoming.data ?? []).map((x) => ({
                  value: String(x.id),
                  label: `${formatDateTime(x.transactionDate ?? x.createdAt, { locale })} · ${money(x.amount)} · ${x.content ?? ''}`,
                })),
              ]}
            />
          )}
          {kind === 'GATEWAY_PAYOUT' && (
            <Input
              label={t('admin-finance.settlement.gross')}
              inputMode="numeric"
              value={gross}
              onChange={(e) => setGross(e.target.value.replace(/\D/g, ''))}
            />
          )}
          {kind === 'CARRIER_PAYMENT' && (
            <>
              <Select<string>
                label={t('admin-finance.settlement.carrier')}
                value={carrier}
                onChange={(v) => {
                  setCarrier(v);
                  setPicked([]);
                }}
                options={CARRIERS.map((c) => ({ value: c, label: c }))}
              />
              <fieldset className="border-0 p-0 m-0 flex flex-col gap-1.5 max-h-[220px] overflow-y-auto">
                <legend className="text-xs text-muted mb-1">
                  {t('admin-finance.settlement.orders')}
                </legend>
                {(payables.data ?? []).length === 0 && (
                  <span className="text-muted">{t('admin-finance.settlement.no_payables')}</span>
                )}
                {(payables.data ?? []).map((p) => (
                  <Checkbox
                    key={p.orderId}
                    checked={picked.includes(p.orderId)}
                    onChange={(e) =>
                      setPicked((cur) =>
                        e.target.checked ? [...cur, p.orderId] : cur.filter((x) => x !== p.orderId),
                      )
                    }
                  >
                    {p.orderCode} · {money(p.owed)}
                  </Checkbox>
                ))}
              </fieldset>
              <Input
                label={t('admin-finance.settlement.invoice')}
                inputMode="numeric"
                placeholder={String(owedTotal)}
                value={invoice}
                onChange={(e) => setInvoice(e.target.value.replace(/\D/g, ''))}
              />
            </>
          )}
          {kind === 'CARRIER_COMPENSATION' && (
            <>
              <fieldset className="border-0 p-0 m-0 flex flex-col gap-1.5 max-h-[220px] overflow-y-auto">
                <legend className="text-xs text-muted mb-1">
                  {t('admin-finance.settlement.claims')}
                </legend>
                {(claims.data ?? []).map((c) => (
                  <div key={c.id} className="grid grid-cols-[1fr_160px] gap-2 items-center">
                    <span>
                      #{c.id} · {c.carrier} · {c.orderCode} ·{' '}
                      {t('admin-finance.settlement.outstanding', {
                        amount: money(c.outstandingAmount),
                      })}
                    </span>
                    <Input
                      aria-label={t('admin-finance.settlement.allocate', { id: c.id })}
                      inputMode="numeric"
                      value={alloc[c.id] ?? ''}
                      onChange={(e) =>
                        setAlloc((cur) => ({ ...cur, [c.id]: e.target.value.replace(/\D/g, '') }))
                      }
                    />
                  </div>
                ))}
              </fieldset>
              <Checkbox
                checked={acceptShortfall}
                onChange={(e) => setAcceptShortfall(e.target.checked)}
              >
                {t('admin-finance.settlement.accept_shortfall')}
              </Checkbox>
              {allocMismatch && (
                <p className="m-0 text-xs text-red-600">
                  {t('admin-finance.settlement.alloc_mismatch')}
                </p>
              )}
            </>
          )}
          <Input
            label={t('admin-finance.settlement.reason')}
            value={reason}
            maxLength={500}
            onChange={(e) => setReason(e.target.value)}
          />
          {difference !== 0 && input && (
            <p className="m-0 px-3 py-2 rounded-md bg-amber-50 text-sm">
              {t('admin-finance.settlement.difference_warning', { amount: money(difference) })}
            </p>
          )}
          {lines.length > 0 && (
            <table className="w-full border-collapse text-[13px] tabular-nums">
              <caption className="text-left text-xs text-muted mb-1">
                {t('admin-finance.settlement.preview')}
              </caption>
              <tbody>
                {lines.map((l) => (
                  <tr
                    key={`${l.account}-${l.debit}-${l.credit}`}
                    className="border-0 border-t border-solid border-line-subtle"
                  >
                    <td className="py-1.5">{t(`admin-finance.ledger.accounts.${l.account}`)}</td>
                    <td className="py-1.5 text-right">{l.debit ? money(l.debit) : ''}</td>
                    <td className="py-1.5 text-right">{l.credit ? money(l.credit) : ''}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </Modal>
  );
}
