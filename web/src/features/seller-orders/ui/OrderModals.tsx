// Các hộp thoại của màn Đơn hàng (prototype Fulfillment.jsx) — plan G11.16–G11.17: Từ chối đơn (lý do,
// react-hook-form + zod), Chi tiết đơn (10.3 GET detail), Yêu cầu lấy hàng (so sánh hãng, bàn giao ĐVVC),
// Phiếu gửi hàng (in).
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import logomark from '@/assets/brand/logomark.svg';
import { errorMessage } from '@/shared/api/errors';
import { useT } from '@/shared/hooks/useT';
import { formatDateTime, formatVND } from '@/shared/lib/format';
import { zodResolver } from '@/shared/lib/zodResolver';
import {
  Badge,
  Button,
  Icon,
  Modal,
  ModalCancel,
  Select,
  Skeleton,
  StatusBadge,
  Textarea,
  toast,
} from '@/shared/ui';
import {
  useCreateShipment,
  useRejectOrder,
  useSellerOrder,
  useShippingLabel,
  useShippingQuotes,
} from '../application/useFulfillment';
import { CARRIER_NAME, PAYMENT_NAME, REJECT_REASONS, pickQuote } from '../domain/fulfillment.rules';
import { rejectSchema, type RejectValues } from '../domain/fulfillment.schema';
import { orderBadge } from '../domain/order.rules';
import type { PaymentMethod, SellerOrder } from '../domain/order.types';
import { CancelText, Row, SkuLine, When } from './OrderParts';

export function RejectModal({
  order,
  onClose,
}: {
  order: SellerOrder | null;
  onClose: () => void;
}) {
  const { t } = useT();
  const reject = useRejectOrder();
  const form = useForm<RejectValues>({
    resolver: zodResolver(rejectSchema),
    defaultValues: { reason: 'OUT_OF_STOCK', note: '' },
  });
  useEffect(() => {
    if (order) form.reset({ reason: 'OUT_OF_STOCK', note: '' });
  }, [order, form]);
  const reason = form.watch('reason');
  const note = form.watch('note');
  const err = form.formState.errors.note?.message;
  const submit = form.handleSubmit((v) => {
    if (!order) return;
    reject.mutate(
      {
        id: order.id,
        reason: v.reason,
        note: v.note || null,
      },
      {
        onSuccess: () => {
          toast.success(
            t(
              order.payment === 'COD'
                ? 'seller-orders.reject.done_cod'
                : 'seller-orders.reject.done',
            ),
          );
          onClose();
        },
        onError: (e) => toast.error(errorMessage(e, t)),
      },
    );
  });
  return (
    <Modal
      open={!!order}
      onClose={onClose}
      width={460}
      title={order ? t('seller-orders.reject.title', { code: order.code }) : ''}
      footer={
        <>
          <ModalCancel />
          <Button
            variant="danger"
            loading={reject.isPending}
            disabled={reason === 'OTHER' && !note.trim()}
            onClick={() => void submit()}
          >
            {t('seller-orders.reject.submit')}
          </Button>
        </>
      }
    >
      <form className="flex flex-col gap-3" onSubmit={(e) => void submit(e)} noValidate>
        <Select
          label={t('seller-orders.reject.reason')}
          value={reason}
          onChange={(v) => form.setValue('reason', v, { shouldValidate: true })}
          options={REJECT_REASONS.map((r) => ({
            value: r,
            label: t(`seller-orders.reject.reasons.${r}`),
          }))}
        />
        {reason === 'OTHER' && (
          <Textarea
            aria-label={t('seller-orders.reject.note')}
            placeholder={t('seller-orders.reject.note_placeholder')}
            rows={3}
            maxLength={500}
            error={err ? t(err) : undefined}
            {...form.register('note')}
          />
        )}
        <p className="m-0 text-xs text-muted leading-normal">{t('seller-orders.reject.hint')}</p>
      </form>
    </Modal>
  );
}

const PAYMENT_ICON: Record<PaymentMethod, 'credit-card' | 'qr-code' | 'banknote'> = {
  VNPAY: 'credit-card',
  VIETQR: 'qr-code',
  COD: 'banknote',
};

export function DetailModal({ id, onClose }: { id: number | null; onClose: () => void }) {
  const { t, locale } = useT();
  const q = useSellerOrder(id);
  const o = q.data;
  const b = o ? orderBadge(o) : null;

  const copyText = (value: string) => {
    void navigator.clipboard?.writeText(value).then(() => {
      toast.success(t('seller-orders.detail.copied'));
    });
  };

  const vnd = (n: number) => formatVND(n, { locale });
  const totalQty = o ? o.items.reduce((sum, item) => sum + item.quantity, 0) : 0;
  const itemsSubtotal = o
    ? o.items.reduce((sum, item) => sum + item.unitPrice * item.quantity, 0)
    : 0;
  const adjustment = o ? o.total - itemsSubtotal : 0;
  const hasTimeline = !!(o && (o.confirmedAt || o.readyForPickupAt || o.deliveredAt));

  return (
    <Modal
      open={id != null}
      onClose={onClose}
      width={580}
      title={
        o ? t('seller-orders.detail.title', { code: o.code }) : t('seller-orders.detail.loading')
      }
      footer={<Button onClick={onClose}>{t('common.action.close')}</Button>}
    >
      {q.error ? (
        <p role="alert">{errorMessage(q.error, t)}</p>
      ) : !o || !b ? (
        <Skeleton lines={6} />
      ) : (
        <div className="flex flex-col gap-4">
          {/* Thanh trạng thái + phương thức thanh toán + thời gian đặt */}
          <div className="flex items-center gap-2 flex-wrap rounded-lg border border-solid border-line-subtle bg-surface-subtle/60 px-3.5 py-2.5">
            <StatusBadge status={b.tone} label={t(b.key)} />
            <Badge variant="neutral" icon={PAYMENT_ICON[o.payment]}>
              {PAYMENT_NAME[o.payment]}
            </Badge>
            {o.shippingCarrier && !o.shipment?.trackingCode && (
              <Badge variant="mint" icon="truck">
                {CARRIER_NAME[o.shippingCarrier]}
              </Badge>
            )}
            {o.autoConfirmed && (
              <Badge variant="neutral">{t('seller-orders.detail.auto_confirmed')}</Badge>
            )}
            <span className="ml-auto inline-flex items-center gap-1.5 text-xs text-muted">
              <Icon name="clock" size={13} />
              {t('seller-orders.detail.placed')} <When iso={o.createdAt} />
            </span>
          </div>

          {/* Thông tin người nhận */}
          <section className="rounded-lg border border-solid border-line-subtle bg-surface-card p-3.5">
            <div className="flex items-center gap-2 mb-2.5">
              <span className="w-6 h-6 rounded-md bg-primary-tint text-primary grid place-items-center flex-none">
                <Icon name="map-pin" size={14} />
              </span>
              <h3 className="m-0 text-xs font-semibold uppercase tracking-[0.04em] text-muted">
                {t('seller-orders.detail.recipient')}
              </h3>
            </div>
            <div className="flex items-center gap-2 flex-wrap">
              <span className="text-sm font-semibold text-strong">{o.address.recipient}</span>
              <span className="text-line-strong" aria-hidden="true">
                ·
              </span>
              <button
                type="button"
                onClick={() => copyText(o.address.phone)}
                title={t('seller-orders.detail.copy')}
                className="inline-flex items-center gap-1 px-2 py-0.5 rounded bg-surface-subtle border-0 text-xs font-medium text-body tabular-nums cursor-pointer hover:bg-primary-tint hover:text-primary transition-colors"
              >
                <Icon name="phone" size={12} />
                {o.address.phone}
              </button>
            </div>
            <p className="m-0 mt-1.5 text-sm text-muted leading-relaxed">{o.address.full}</p>
          </section>

          {/* Danh sách sản phẩm & chi tiết thanh toán */}
          <section className="rounded-lg border border-solid border-line-subtle bg-surface-card overflow-hidden">
            <div className="flex items-center justify-between gap-2 px-3.5 py-2.5 bg-surface-subtle/50 border-0 border-b border-solid border-line-subtle">
              <div className="flex items-center gap-2">
                <span className="w-6 h-6 rounded-md bg-primary-tint text-primary grid place-items-center flex-none">
                  <Icon name="package" size={14} />
                </span>
                <h3 className="m-0 text-xs font-semibold uppercase tracking-[0.04em] text-muted">
                  {t('seller-orders.detail.items')}
                </h3>
              </div>
              <span className="text-xs font-medium text-muted">
                {t('seller-orders.detail.item_count', { count: totalQty })}
              </span>
            </div>

            <div className="divide-y divide-line-subtle px-3.5">
              {o.items.map((item, idx) => (
                <div key={idx} className="flex items-start justify-between gap-4 py-3">
                  <div className="min-w-0 flex-1">
                    <div className="text-sm font-medium text-strong leading-snug">{item.name}</div>
                    {item.sku && <SkuLine sku={item.sku} />}
                    <div className="mt-1.5 flex items-center gap-2 flex-wrap text-xs text-muted">
                      {item.variant && (
                        <span className="inline-flex items-center px-2 py-0.5 rounded bg-surface-subtle border border-solid border-line-subtle text-[11px] text-body">
                          {item.variant}
                        </span>
                      )}
                      <span className="tabular-nums">
                        {formatVND(item.unitPrice, { locale })} × {item.quantity}
                      </span>
                    </div>
                  </div>
                  <div className="flex-none text-right text-sm font-semibold text-strong tabular-nums whitespace-nowrap">
                    {formatVND(item.unitPrice * item.quantity, { locale })}
                  </div>
                </div>
              ))}
            </div>

            <div className="border-0 border-t border-solid border-line-subtle bg-surface-subtle/40 px-3.5 py-3 flex flex-col gap-1">
              {adjustment !== 0 && (
                <>
                  <Row
                    k={t('seller-orders.detail.subtotal')}
                    v={formatVND(itemsSubtotal, { locale })}
                  />
                  {adjustment < 0 ? (
                    <Row
                      k={t('seller-orders.detail.discount')}
                      v={
                        <span className="text-emerald-600 font-semibold">
                          −{formatVND(-adjustment, { locale })}
                        </span>
                      }
                    />
                  ) : (
                    <Row
                      k={t('seller-orders.detail.shipping_fee')}
                      v={`+${formatVND(adjustment, { locale })}`}
                    />
                  )}
                  <div className="border-0 border-t border-dashed border-line-strong my-1" />
                </>
              )}
              <div className="flex items-baseline justify-between gap-3 pt-0.5">
                <span className="text-sm font-semibold text-strong">
                  {t('seller-orders.detail.paid')}
                </span>
                <span className="text-lg font-extrabold text-price tabular-nums">
                  {formatVND(o.total, { locale })}
                </span>
              </div>
            </div>
          </section>

          {/* Tiền shop nhận: Gross Amount − Commission − ship shop chịu = Net Amount */}
          {o.money && !o.money.closed && (
            <section className="rounded-lg border border-solid border-line-subtle bg-surface-card p-3.5">
              <h3 className="m-0 mb-2 text-xs font-semibold uppercase tracking-[0.04em] text-muted">
                {t('seller-orders.detail.money.title')}
              </h3>
              <Row k={t('seller-orders.detail.subtotal')} v={vnd(o.money.subtotal)} />
              {o.money.shopDiscount > 0 && (
                <Row
                  k={t('seller-orders.detail.money.shop_discount')}
                  v={`−${vnd(o.money.shopDiscount)}`}
                />
              )}
              {o.money.refunded > 0 && (
                <Row k={t('seller-orders.detail.money.refunded')} v={`−${vnd(o.money.refunded)}`} />
              )}
              <Row k={t('seller-orders.detail.money.gross')} v={vnd(o.money.gross)} />
              <Row
                k={t('seller-orders.detail.money.commission')}
                v={`−${vnd(o.money.commission)}`}
              />
              <Row
                k={t('seller-orders.detail.money.shop_shipping')}
                v={o.money.shopShipping > 0 ? `−${vnd(o.money.shopShipping)}` : vnd(0)}
              />
              {o.money.returnShipping > 0 && (
                <Row
                  k={t('seller-orders.detail.money.return_shipping')}
                  v={`−${vnd(o.money.returnShipping)}`}
                />
              )}
              <div className="flex items-baseline justify-between gap-3 pt-2 mt-1 border-0 border-t border-dashed border-line-strong">
                <span className="text-sm font-semibold text-strong">
                  {t('seller-orders.detail.money.net')}
                </span>
                <span className="text-lg font-extrabold text-strong tabular-nums">
                  {vnd(o.money.net)}
                </span>
              </div>
              <p className="m-0 mt-1.5 text-xs text-muted">
                {t('seller-orders.detail.money.hint')}
              </p>
            </section>
          )}

          {/* Lời nhắn của khách */}
          {o.note && (
            <section className="rounded-lg border border-solid border-amber-200 bg-amber-50/70 px-3.5 py-2.5 flex items-start gap-2.5">
              <Icon name="message-square" size={16} className="text-amber-600 mt-0.5 flex-none" />
              <div className="min-w-0 flex-1">
                <div className="text-xs font-semibold text-amber-800 mb-0.5">
                  {t('seller-orders.card.note')}
                </div>
                <p className="m-0 text-sm text-body leading-relaxed">{o.note}</p>
              </div>
            </section>
          )}

          {/* Thông tin vận chuyển */}
          {o.shipment?.trackingCode && (
            <section className="rounded-lg border border-solid border-line-subtle bg-surface-card p-3.5">
              <div className="flex items-center gap-2 mb-2">
                <span className="w-6 h-6 rounded-md bg-primary-tint text-primary grid place-items-center flex-none">
                  <Icon name="truck" size={14} />
                </span>
                <h3 className="m-0 text-xs font-semibold uppercase tracking-[0.04em] text-muted">
                  {t('seller-orders.detail.shipping')}
                </h3>
              </div>
              <Row
                k={CARRIER_NAME[o.shipment.carrier]}
                v={
                  <button
                    type="button"
                    onClick={() => o.shipment?.trackingCode && copyText(o.shipment.trackingCode)}
                    title={t('seller-orders.detail.copy')}
                    className="inline-flex items-center gap-1.5 bg-transparent border-0 p-0 cursor-pointer text-strong hover:text-primary"
                  >
                    <span className="code font-semibold">{o.shipment.trackingCode}</span>
                    <Icon name="copy" size={13} className="text-muted" />
                  </button>
                }
              />
              <Row
                k={t('seller-orders.detail.carrier_status')}
                v={t(`seller-orders.shipment.${o.shipment.status}`)}
              />
              {o.previousShipments.map((s) => (
                <Row
                  key={s.trackingCode}
                  k={t('seller-orders.detail.previous_waybill', {
                    carrier: CARRIER_NAME[s.carrier],
                  })}
                  v={<span className="code text-muted">{s.trackingCode}</span>}
                />
              ))}
              {o.redeliveryFee > 0 && (
                <Row
                  k={t('seller-orders.detail.redelivery_fee')}
                  v={`-${formatVND(o.redeliveryFee, { locale })}`}
                />
              )}
            </section>
          )}
          {(o.refund || o.restocked) && (
            <section className="rounded-lg border border-solid border-line-subtle bg-surface-card p-3.5">
              <div className="flex items-center gap-2 mb-2">
                <span className="w-6 h-6 rounded-md bg-primary-tint text-primary grid place-items-center flex-none">
                  <Icon name="circle-check" size={14} />
                </span>
                <h3 className="m-0 text-xs font-semibold uppercase tracking-[0.04em] text-muted">
                  {t('seller-orders.detail.outcome')}
                </h3>
              </div>
              {o.refund && (
                <Row
                  k={t(
                    `seller-orders.detail.refund.${o.refund.status === 'REFUNDED' ? 'done' : 'pending'}`,
                  )}
                  v={formatVND(o.refund.amount, { locale })}
                />
              )}
              {o.restocked && <Row k={t('seller-orders.detail.restocked')} v="✓" />}
            </section>
          )}

          {/* Mốc thời gian xử lý */}
          {hasTimeline && (
            <section className="rounded-lg border border-solid border-line-subtle bg-surface-card p-3.5">
              <div className="flex items-center gap-2 mb-2">
                <span className="w-6 h-6 rounded-md bg-surface-subtle text-muted grid place-items-center flex-none">
                  <Icon name="clock" size={14} />
                </span>
                <h3 className="m-0 text-xs font-semibold uppercase tracking-[0.04em] text-muted">
                  {t('seller-orders.detail.timeline')}
                </h3>
              </div>
              {o.confirmedAt && (
                <Row k={t('seller-orders.status.CONFIRMED')} v={<When iso={o.confirmedAt} />} />
              )}
              {o.handover && (
                <Row
                  k={t('seller-orders.handover.due')}
                  v={formatDateTime(o.handover.dueAt, { locale })}
                />
              )}
              {o.readyForPickupAt && (
                <Row
                  k={t('seller-orders.shipment.AWAITING_PICKUP')}
                  v={<When iso={o.readyForPickupAt} />}
                />
              )}
              {o.deliveredAt && (
                <Row k={t('seller-orders.status.DELIVERED')} v={<When iso={o.deliveredAt} />} />
              )}
            </section>
          )}

          {/* Lý do từ chối / hủy */}
          {o.cancel && (
            <div className="rounded-lg border border-solid border-red-200 bg-red-50 px-3.5 py-2.5 flex items-start gap-2 text-xs text-red-700">
              <Icon name="triangle-alert" size={15} className="mt-0.5 flex-none text-red-600" />
              <span>
                <CancelText cancel={o.cancel} />
              </span>
            </div>
          )}
        </div>
      )}
    </Modal>
  );
}

export function RouteModal({
  order,
  onClose,
  onDone,
}: {
  order: SellerOrder | null;
  onClose: () => void;
  onDone: (id: number) => void;
}) {
  const { t, locale } = useT();
  const quotes = useShippingQuotes(order?.id ?? null);
  const ship = useCreateShipment();
  const best = quotes.data ? pickQuote(quotes.data) : null;
  const [choice, setChoice] = useState<string>();
  useEffect(() => setChoice(undefined), [order?.id]);
  const selected = quotes.data?.find((quote) => quote.carrier === choice) ?? best;
  const busy = ship.isPending;
  return (
    <Modal
      open={!!order}
      onClose={() => !busy && onClose()}
      busy={busy}
      width={460}
      title={t('seller-orders.route.title')}
      footer={
        <>
          <Button variant="ghost" disabled={busy} onClick={onClose}>
            {t('common.action.cancel')}
          </Button>
          <Button
            iconLeft="truck"
            loading={busy}
            disabled={!best}
            onClick={() =>
              order &&
              selected &&
              ship.mutate(
                { id: order.id, carrier: selected.carrier },
                {
                  onSuccess: () => {
                    toast.success(t('seller-orders.route.done'));
                    onDone(order.id);
                  },
                  onError: (e) => toast.error(errorMessage(e, t)),
                },
              )
            }
          >
            {busy ? t('seller-orders.route.placing') : t('seller-orders.route.submit')}
          </Button>
        </>
      }
    >
      {order && (
        <div>
          <p className="m-0 mb-3 text-base text-body">
            {t('seller-orders.route.intro_a')} <b className="code">{order.code}</b>
            {t('seller-orders.route.intro_b')}
          </p>
          {quotes.error ? (
            <p role="alert">{errorMessage(quotes.error, t)}</p>
          ) : !quotes.data ? (
            <Skeleton lines={2} />
          ) : (
            quotes.data.map((c) => {
              const on = selected?.carrier === c.carrier;
              return (
                <label
                  key={c.carrier}
                  className={`flex items-center gap-2.5 px-3 py-2.5 mb-2 rounded-md border-[1.5px] border-solid cursor-pointer ${
                    on ? 'border-primary bg-primary-tint' : 'border-line-subtle bg-surface-card'
                  }`}
                >
                  <input
                    type="radio"
                    name="carrier"
                    aria-label={CARRIER_NAME[c.carrier]}
                    checked={selected?.carrier === c.carrier}
                    onChange={() => setChoice(c.carrier)}
                  />
                  <Icon name="truck" size={17} className="text-muted" />
                  <b className="flex-1 font-semibold text-sm text-strong">
                    {CARRIER_NAME[c.carrier]}
                  </b>
                  <span className="text-xs text-muted">
                    {t('seller-orders.route.days', { count: c.estimatedDays })}
                  </span>
                  <span className="font-semibold text-sm">{formatVND(c.fee, { locale })}</span>
                  {on && <Badge variant="primary">{t('seller-orders.route.selected')}</Badge>}
                </label>
              );
            })
          )}
          <p className="m-0 text-xs text-muted">{t('seller-orders.route.settings_hint')}</p>
        </div>
      )}
    </Modal>
  );
}

const BARS = Array.from({ length: 48 }, (_, i) => ((i * 7) % 3) + 1);

export function WaybillModal({ id, onClose }: { id: number | null; onClose: () => void }) {
  const { t, locale } = useT();
  const q = useShippingLabel(id);
  const [pdfUrl, setPdfUrl] = useState<string>();
  useEffect(() => {
    if (!(q.data instanceof Blob) || id == null) {
      setPdfUrl(undefined);
      return;
    }
    const url = URL.createObjectURL(q.data);
    setPdfUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [q.data, id]);
  const l = q.data instanceof Blob ? undefined : q.data;
  return (
    <Modal
      open={id != null}
      onClose={onClose}
      width={420}
      title={t('seller-orders.waybill.title')}
      footer={
        <>
          <ModalCancel>{t('common.action.close')}</ModalCancel>
          <Button
            iconLeft="printer"
            disabled={!l && !pdfUrl}
            onClick={() => (pdfUrl ? window.open(pdfUrl, '_blank', 'noopener') : window.print())}
          >
            {t('seller-orders.waybill.print')}
          </Button>
        </>
      }
    >
      {q.error ? (
        <p role="alert">{errorMessage(q.error, t)}</p>
      ) : pdfUrl ? (
        <iframe src={pdfUrl} title={t('seller-orders.waybill.title')} className="w-full h-80" />
      ) : !l ? (
        <Skeleton lines={6} />
      ) : (
        <div className="border-2 border-dashed border-line-strong rounded-md p-[18px]">
          <div className="flex items-center gap-2 pb-3 border-0 border-b border-solid border-line">
            <img src={logomark.src} width={28} height={28} alt="" />
            <div className="flex flex-col">
              <span className="font-extrabold text-base text-strong">
                {CARRIER_NAME[l.carrier]}
              </span>
              <span className="text-[11px] text-subtle">{t('seller-orders.waybill.partner')}</span>
            </div>
            <Badge variant="mint" icon="shield-check" className="ml-auto">
              {l.prepaid ? t('seller-orders.waybill.prepaid') : t('seller-orders.waybill.cod')}
            </Badge>
          </div>
          <div className="flex gap-[1.5px] h-[54px] mt-3.5 mb-1.5 items-stretch" aria-hidden="true">
            {BARS.map((f, i) => (
              <span key={i} style={{ flex: f }} className={i % 2 ? 'bg-white' : 'bg-ink-900'} />
            ))}
          </div>
          <div className="code text-center font-bold text-base tracking-[.12em] text-strong mb-3.5">
            {l.trackingCode}
          </div>
          <Row k={t('seller-orders.waybill.recipient')} v={l.recipient} />
          <Row k={t('seller-orders.waybill.address')} v={l.shipTo} />
          <Row
            k={t('seller-orders.waybill.parcel')}
            v={t('seller-orders.waybill.items', { count: l.itemCount })}
          />
          <Row
            k={t('seller-orders.waybill.collect')}
            v={
              l.prepaid
                ? t('seller-orders.waybill.collect_none')
                : formatVND(l.codAmount, { locale })
            }
            strong={!l.prepaid}
          />
        </div>
      )}
    </Modal>
  );
}
