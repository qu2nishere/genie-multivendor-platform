// Đơn hàng của shop (prototype Fulfillment.jsx) — plan G11.15–G11.17: tab trạng thái (+ badge Mới / Chờ
// chuẩn bị), tìm mã đơn / khách, sắp xếp, thẻ đơn (sản phẩm, lời nhắn, lý do từ chối), Xác nhận / Từ chối /
// Chuẩn bị hàng / Sẵn sàng giao ĐVVC / In lại vận đơn, Chi tiết. Tab, từ khóa, khoảng ngày, sắp xếp, trang giữ trên URL.
import { useState } from 'react';
import { errorMessage } from '@/shared/api/errors';
import { useSearchText } from '@/shared/hooks/usePagedQuery';
import { useT } from '@/shared/hooks/useT';
import { formatDateTime, formatVND } from '@/shared/lib/format';
import {
  Avatar,
  Badge,
  Button,
  ClearFilters,
  ConfirmDialog,
  DateRangeFilter,
  EmptyList,
  Icon,
  Pagination,
  Select,
  Skeleton,
  StatusBadge,
  toast,
} from '@/shared/ui';
import {
  useConfirmOrder,
  useConfirmReturnRefund,
  useCreateShipment,
  usePrepareOrder,
  useRedeliverOrder,
} from '../application/useFulfillment';
import { sellerToday, useSellerOrderList } from '../application/useSellerOrders';
import {
  allowedActions,
  CARRIER_NAME,
  PAYMENT_NAME,
  WORK_ACTIONS,
} from '../domain/fulfillment.rules';
import { orderBadge } from '../domain/order.rules';
import type { SellerOrder } from '../domain/order.types';
import { DetailModal, RejectModal, WaybillModal } from './OrderModals';
import { CancelText, OrderTabs, SkuLine } from './OrderParts';

function OrderCard({
  o,
  onDetail,
  onReject,
  onWaybill,
}: {
  o: SellerOrder;
  onDetail: () => void;
  onReject: () => void;
  onWaybill: () => void;
}) {
  const { t, locale } = useT();
  const confirm = useConfirmOrder();
  const prepare = usePrepareOrder();
  const ship = useCreateShipment();
  const redeliver = useRedeliverOrder();
  const endReturn = useConfirmReturnRefund();
  const [ending, setEnding] = useState(false);
  const b = orderBadge(o);
  const actions = allowedActions(o);
  // dòng vận đơn chỉ khi không còn việc phải làm (giao lại hàng hoàn về vẫn có vận đơn cũ)
  const showWaybill = !!o.shipment?.trackingCode && !actions.some((a) => WORK_ACTIONS.includes(a));
  const fail = (e: unknown) => toast.error(errorMessage(e, t));
  return (
    <article className="bg-surface-card rounded-lg shadow-sm overflow-hidden">
      <div className="flex items-center gap-2.5 px-[18px] py-3.5 border-0 border-b border-solid border-line-subtle bg-gray-25 flex-wrap">
        <span className="code text-[13px] font-semibold text-strong">{o.code}</span>
        <StatusBadge status={b.tone} label={t(b.key)} />
        {o.handover?.overdue && (
          <Badge variant="danger" icon="clock">
            {t('seller-orders.handover.badge')}
          </Badge>
        )}
        <Badge variant="neutral">{PAYMENT_NAME[o.payment]}</Badge>
        {o.shippingCarrier && !o.shipment?.trackingCode && (
          <Badge variant="mint" icon="truck">
            {CARRIER_NAME[o.shippingCarrier]}
          </Badge>
        )}
        <span className="ml-auto flex items-center gap-2 max-md:ml-0">
          <Avatar name={o.customer.name} src={o.customer.avatarUrl} size={26} />
          <span className="text-sm text-body">
            {o.customer.name} · {o.shipTo}
          </span>
        </span>
      </div>
      <div className="px-[18px] py-3.5">
        {o.items.map((i, k) => (
          <div key={k} className="flex items-center gap-2.5 py-1.5 text-sm text-body">
            <Icon name="package" size={15} className="text-subtle flex-none" />
            <span className="flex-1 min-w-0">
              {i.name}
              {i.variant && <span className="text-muted"> · {i.variant}</span>}
              {i.sku && <SkuLine sku={i.sku} />}
            </span>
            <span className="text-muted">x{i.quantity}</span>
            <span className="w-[110px] text-right tabular-nums font-semibold max-md:w-auto">
              {formatVND(i.unitPrice, { locale })}
            </span>
          </div>
        ))}
        {o.note && (
          <div className="flex gap-2 mt-2 px-3 py-2 bg-amber-50 rounded-md text-sm text-body">
            <Icon name="message-square" size={15} className="text-amber-600 flex-none mt-0.5" />
            <span>
              <b>{t('seller-orders.card.note')}:</b> {o.note}
            </span>
          </div>
        )}
        {o.status === 'RETURN_PENDING' && (
          <div className="flex gap-2 mt-2 px-3 py-2 bg-red-50 rounded-md text-sm text-body">
            <Icon name="undo-2" size={15} className="text-red-600 flex-none mt-0.5" />
            <span>
              {t('seller-orders.return_pending.note')}
              {o.returnDecisionDueAt &&
                ` ${t('seller-orders.return_pending.due', {
                  date: formatDateTime(o.returnDecisionDueAt, { locale }),
                })}`}
            </span>
          </div>
        )}
        {o.lostParcel && (
          <div
            className="flex gap-2 mt-2 px-3 py-2 bg-amber-50 rounded-md text-sm text-body"
            role="status"
          >
            <Icon name="package" size={15} className="text-amber-600 flex-none mt-0.5" />
            <span>
              {t(
                o.lostParcel.status === 'CONFIRMED'
                  ? 'seller-orders.lost.confirmed'
                  : 'seller-orders.lost.verifying',
              )}
            </span>
          </div>
        )}
        {o.handover?.overdue && (
          <div
            className="flex gap-2 mt-2 px-3 py-2 bg-red-50 rounded-md text-sm text-body"
            role="status"
          >
            <Icon name="clock" size={15} className="text-red-600 flex-none mt-0.5" />
            <span>
              {t('seller-orders.handover.overdue', {
                due: formatDateTime(o.handover.dueAt, { locale }),
                cancel: formatDateTime(o.handover.autoCancelAt, { locale }),
              })}
            </span>
          </div>
        )}
        {o.cancel && !o.lostParcel && (
          <div className="mt-2 text-xs text-red-600">
            <CancelText cancel={o.cancel} />
          </div>
        )}
      </div>
      <div className="flex items-center gap-2.5 px-[18px] py-3 border-0 border-t border-solid border-line-subtle flex-wrap">
        <Button variant="ghost" size="sm" iconLeft="file-text" onClick={onDetail}>
          {t('seller-orders.card.detail')}
        </Button>
        {showWaybill && o.shipment ? (
          <>
            <Badge variant="mint" icon="truck">
              {CARRIER_NAME[o.shipment.carrier]}
            </Badge>
            <span className="code text-[13px] text-body">
              {t('seller-orders.card.waybill', { code: o.shipment.trackingCode ?? '' })}
            </span>
            {actions.includes('PRINT_LABEL') && (
              <Button
                variant="ghost"
                size="sm"
                iconLeft="printer"
                className="ml-auto"
                onClick={onWaybill}
              >
                {t('seller-orders.card.reprint')}
              </Button>
            )}
          </>
        ) : (
          <>
            <span className="text-sm text-muted">
              {t('seller-orders.card.total')}{' '}
              <b className="text-price">{formatVND(o.total, { locale })}</b>
            </span>
            <span className="ml-auto flex gap-2">
              {actions.includes('REJECT') && (
                <Button size="sm" variant="ghost" className="!text-red-600" onClick={onReject}>
                  {t('seller-orders.card.reject')}
                </Button>
              )}
              {actions.includes('CONFIRM') && (
                <Button
                  size="sm"
                  iconLeft="check"
                  loading={confirm.isPending}
                  onClick={() =>
                    confirm.mutate(o.id, {
                      onSuccess: () => toast.success(t('seller-orders.card.confirmed')),
                      onError: fail,
                    })
                  }
                >
                  {t('seller-orders.card.confirm')}
                </Button>
              )}
              {actions.includes('PREPARE') && (
                <Button
                  size="sm"
                  iconLeft="package"
                  loading={prepare.isPending}
                  onClick={() =>
                    prepare.mutate(o.id, {
                      onSuccess: () => toast.success(t('seller-orders.card.prepared')),
                      onError: fail,
                    })
                  }
                >
                  {t('seller-orders.card.prepare')}
                </Button>
              )}
              {actions.includes('HAND_OVER') && (
                <Button
                  size="sm"
                  iconLeft="truck"
                  loading={ship.isPending}
                  onClick={() =>
                    ship.mutate(
                      { id: o.id, carrier: o.shippingCarrier ?? undefined },
                      {
                        onSuccess: () => {
                          toast.success(t('seller-orders.route.done'));
                          onWaybill();
                        },
                        onError: fail,
                      },
                    )
                  }
                >
                  {t('seller-orders.card.hand_over')}
                </Button>
              )}
              {actions.includes('CONFIRM_RETURN_REFUND') && (
                <Button
                  size="sm"
                  variant="ghost"
                  className="!text-red-600"
                  onClick={() => setEnding(true)}
                >
                  {t('seller-orders.return_pending.refund')}
                </Button>
              )}
              {actions.includes('REDELIVER') && (
                <Button
                  size="sm"
                  iconLeft="truck"
                  loading={redeliver.isPending}
                  onClick={() =>
                    redeliver.mutate(o.id, {
                      onSuccess: () => toast.success(t('seller-orders.return_pending.redelivered')),
                      onError: fail,
                    })
                  }
                >
                  {t('seller-orders.return_pending.redeliver')}
                </Button>
              )}
            </span>
          </>
        )}
      </div>
      <ConfirmDialog
        open={ending}
        tone="danger"
        title={t('seller-orders.return_pending.refund_title')}
        message={t(
          o.payment === 'COD'
            ? 'seller-orders.return_pending.refund_text_cod'
            : 'seller-orders.return_pending.refund_text',
          { amount: formatVND(o.total, { locale }) },
        )}
        confirmLabel={t('seller-orders.return_pending.refund')}
        cancelLabel={t('common.action.cancel')}
        loading={endReturn.isPending}
        onCancel={() => setEnding(false)}
        onConfirm={() =>
          endReturn.mutate(o.id, {
            onSuccess: () => {
              toast.success(t('seller-orders.return_pending.refunded'));
              setEnding(false);
            },
            onError: fail,
          })
        }
      />
    </article>
  );
}

export default function FulfillmentPage() {
  const { t } = useT();
  const list = useSellerOrderList();
  const { filters } = list;
  const [q, setQ] = useSearchText(filters.q, (v) => list.setFilters({ q: v }));
  const [detail, setDetail] = useState<number | null>(null);
  const [reject, setReject] = useState<SellerOrder | null>(null);
  const [waybill, setWaybill] = useState<number | null>(null);

  const data = list.query.data;

  return (
    <div className="max-w-[1180px]">
      <OrderTabs value={filters.tab} counts={data?.counts} />
      <div className="flex items-center gap-3 mt-3.5 flex-wrap">
        <div className="relative flex-1 max-w-[360px] min-w-[200px]">
          <Icon
            name="search"
            size={16}
            className="absolute left-3 top-3 text-subtle pointer-events-none"
          />
          <input
            type="search"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            aria-label={t('seller-orders.search')}
            placeholder={t('seller-orders.search_placeholder')}
            className="w-full h-10 pl-9 pr-3 border-[1.5px] border-solid border-line rounded-md text-sm bg-surface-card text-body outline-none focus:border-primary"
          />
        </div>
        <DateRangeFilter compact value={filters} today={sellerToday()} onChange={list.setFilters} />
        <ClearFilters show={list.filtered} onClick={list.clearFilters} />
        <div className="w-[150px] ml-auto">
          <Select
            aria-label={t('seller-orders.sort.label')}
            value={filters.sort}
            onChange={(sort) => list.setFilters({ sort })}
            options={[
              { value: 'NEWEST', label: t('seller-orders.sort.NEWEST') },
              { value: 'OLDEST', label: t('seller-orders.sort.OLDEST') },
            ]}
          />
        </div>
      </div>
      <div className="mt-4 flex flex-col gap-3.5">
        {!data ? (
          <Skeleton lines={8} />
        ) : data.items.length === 0 ? (
          <div className="bg-surface-card rounded-lg py-8">
            <EmptyList
              text={t('seller-orders.empty')}
              filtered={list.filtered}
              onClear={list.clearFilters}
            />
          </div>
        ) : (
          data.items.map((o) => (
            <OrderCard
              key={o.id}
              o={o}
              onDetail={() => setDetail(o.id)}
              onReject={() => setReject(o)}
              onWaybill={() => setWaybill(o.id)}
            />
          ))
        )}
        {list.pager && list.pager.totalPages > 1 && (
          <Pagination
            page={list.pager.page}
            total={list.pager.totalPages}
            onChange={list.pager.onChange}
          />
        )}
      </div>

      <RejectModal order={reject} onClose={() => setReject(null)} />
      <DetailModal id={detail} onClose={() => setDetail(null)} />
      <WaybillModal id={waybill} onClose={() => setWaybill(null)} />
    </div>
  );
}
