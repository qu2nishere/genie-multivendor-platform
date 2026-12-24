// Nút trên đơn theo allowed_actions (prototype Account.jsx Actions) + các hộp thoại đi kèm — plan
// G10.32–G10.34, G10.37: Thanh toán ngay (6.12 qua PaymentFlow của checkout), Hủy đơn có lý do,
// Đã nhận hàng (Genie chuyển tiền cho shop), Mua lại (6.6), Liên hệ shop, Theo dõi, Đánh giá, Trả hàng.
import { useState, type ReactNode } from 'react';
import { buyAgain } from '@/features/cart';
import { PaymentFlow, useCheckoutSession } from '@/features/checkout';
import { errorMessage } from '@/shared/api/errors';
import { useT } from '@/shared/hooks/useT';
import { formatVND } from '@/shared/lib/format';
import { Button, ConfirmDialog, Select, Textarea, toast } from '@/shared/ui';
import {
  cancelHintOf,
  useCancelOrders,
  useConfirmReceipt,
  useRefundReturned,
} from '../application/useOrders';
import { CANCEL_REASONS } from '../domain/order.rules';
import type { CancelReason, OrderItem, OrderSummary } from '../domain/order.types';

export const orderHref = (id: number) => `/orders/${id}`;
export const chatHref = (o: Pick<OrderSummary, 'id' | 'shop'>) =>
  `/chat?shop=${o.shop.id}&order=${o.id}`;

/** Hành động cần hộp thoại — một "host" cho cả trang, thẻ đơn chỉ gọi. */
export interface OrderHandlers {
  pay: (sessionId: number) => void;
  cancel: (orders: OrderSummary[]) => void;
  confirm: (o: OrderSummary) => void;
  /** Hàng hoàn về shop: hủy và nhận lại tiền. */
  refundReturned: (o: OrderSummary) => void;
  again: (items: OrderItem[]) => void;
}

export function useOrderHandlers(): { handlers: OrderHandlers; dialogs: ReactNode } {
  const { t, locale } = useT();
  const [paySession, setPaySession] = useState<number | null>(null);
  const session = useCheckoutSession(paySession);
  const [cancelling, setCancelling] = useState<OrderSummary[] | null>(null);
  const [reason, setReason] = useState<CancelReason>('CHANGE_OF_MIND');
  const [note, setNote] = useState('');
  const [confirming, setConfirming] = useState<OrderSummary | null>(null);
  const cancel = useCancelOrders();
  const confirm = useConfirmReceipt();
  const [ending, setEnding] = useState<OrderSummary | null>(null);
  const endReturned = useRefundReturned();

  const handlers: OrderHandlers = {
    pay: setPaySession,
    cancel: (orders) => {
      setReason('CHANGE_OF_MIND');
      setNote('');
      setCancelling(orders);
    },
    confirm: setConfirming,
    refundReturned: setEnding,
    again: (items) =>
      void buyAgain(items.map((i) => ({ variantId: i.variantId, qty: i.qty })))
        .then((r) => {
          if (r.added === 0) {
            toast.error(t('orders.again.none'));
            return;
          }
          toast.success(t(r.skipped ? 'orders.again.partial' : 'orders.again.added'));
          window.location.assign('/cart');
        })
        .catch((e) => toast.error(errorMessage(e, t))),
  };

  const paidOnline = (cancelling ?? []).some(
    (o) => o.status !== 'PENDING_PAYMENT' && o.paymentMethod !== 'COD',
  );
  const dialogs = (
    <>
      {session.data && (
        <PaymentFlow session={session.data} pick onClose={() => setPaySession(null)} />
      )}
      <ConfirmDialog
        open={cancelling !== null}
        tone="danger"
        title={t('orders.cancel.title')}
        confirmLabel={t('orders.cancel.confirm')}
        cancelLabel={t('orders.cancel.keep')}
        loading={cancel.isPending}
        onCancel={() => setCancelling(null)}
        onConfirm={() => {
          if (!cancelling) return;
          if (reason === 'OTHER' && !note.trim()) {
            toast.error(t('orders.cancel.note_required'));
            return;
          }
          cancel.mutate(
            { orders: cancelling, reason, note: note.trim() || null },
            {
              onSuccess: (r) => {
                toast.success(
                  t(r.count > 1 ? 'orders.cancel.done_group' : 'orders.cancel.done') +
                    (r.refund ? t('orders.cancel.refund') : ''),
                );
                setCancelling(null);
              },
              onError: (e) => {
                // 4092 kèm hint (plan C5 Q7): hướng dẫn thay vì chỉ báo lỗi chung
                const hint = cancelHintOf(e);
                toast.error(hint ? t(`orders.cancel.hint.${hint}`) : errorMessage(e, t));
                if (hint) setCancelling(null);
              },
            },
          );
        }}
      >
        <p className="m-0 mb-3 text-base text-body leading-normal">
          {t(
            cancelling && cancelling.length > 1 ? 'orders.cancel.text_group' : 'orders.cancel.text',
            { count: cancelling?.length ?? 1 },
          )}
          {paidOnline && ` ${t('orders.cancel.refund_note')}`}
        </p>
        <Select
          label={t('orders.cancel.reason')}
          value={reason}
          onChange={(v) => setReason(v as CancelReason)}
          options={CANCEL_REASONS.map((r) => ({
            value: r,
            label: t(`orders.cancel.reasons.${r}`),
          }))}
        />
        {reason === 'OTHER' && (
          <Textarea
            className="mt-3"
            label={t('orders.cancel.note')}
            value={note}
            maxLength={500}
            onChange={(e) => setNote(e.target.value)}
          />
        )}
      </ConfirmDialog>
      <ConfirmDialog
        open={confirming !== null}
        title={t('orders.receipt.title')}
        message={t('orders.receipt.text', {
          amount: formatVND(confirming?.grandTotal ?? 0, { locale }),
          shop: confirming?.shop.name ?? '',
        })}
        confirmLabel={t('orders.receipt.confirm')}
        cancelLabel={t('common.action.cancel')}
        loading={confirm.isPending}
        onCancel={() => setConfirming(null)}
        onConfirm={() =>
          confirming &&
          confirm.mutate(confirming.id, {
            onSuccess: (r) => {
              // COD sàn chưa đối soát: chỉ ghi nhận, đơn hoàn tất khi tiền thu hộ về (plan C5 Q12)
              if (r.message === 'COD_AWAITING_REMITTANCE')
                toast.success(t('orders.receipt.done_cod'));
              else if (r.escrowReleased) toast.success(t('orders.receipt.done'));
              else toast.success(t('orders.receipt.done_hold'));
              setConfirming(null);
            },
            onError: (e) => toast.error(errorMessage(e, t)),
          })
        }
      />
      <ConfirmDialog
        open={ending !== null}
        tone="danger"
        title={t('orders.refund_returned.title')}
        message={t(
          ending?.paymentMethod === 'COD'
            ? 'orders.refund_returned.text_cod'
            : 'orders.refund_returned.text',
          { amount: formatVND(ending?.grandTotal ?? 0, { locale }) },
        )}
        confirmLabel={t('orders.refund_returned.confirm')}
        cancelLabel={t('orders.refund_returned.keep')}
        loading={endReturned.isPending}
        onCancel={() => setEnding(null)}
        onConfirm={() =>
          ending &&
          endReturned.mutate(ending.id, {
            onSuccess: () => {
              toast.success(
                t(
                  ending.paymentMethod === 'COD'
                    ? 'orders.refund_returned.done_cod'
                    : 'orders.refund_returned.done',
                ),
              );
              setEnding(null);
            },
            onError: (e) => toast.error(errorMessage(e, t)),
          })
        }
      />
    </>
  );
  return { handlers, dialogs };
}

/** Nút trên thẻ đơn (thứ tự và kiểu bám prototype Actions). */
export function OrderActionButtons({ o, h }: { o: OrderSummary; h: OrderHandlers }) {
  const { t } = useT();
  const a = new Set(o.actions);
  const track = (primary: boolean) => (
    <Button
      size="sm"
      variant={primary ? 'primary' : 'outline'}
      iconLeft="truck"
      href={orderHref(o.id)}
    >
      {t('orders.action.track')}
    </Button>
  );
  const chat = a.has('CHAT') && (
    <Button size="sm" variant="ghost" iconLeft="message-circle" href={chatHref(o)}>
      {t('orders.action.chat')}
    </Button>
  );
  const again = a.has('BUY_AGAIN') && (
    <Button size="sm" variant="outline" onClick={() => h.again(o.items)}>
      {t('orders.action.again')}
    </Button>
  );
  const cancel = a.has('CANCEL') && (
    <Button size="sm" variant="ghost" className="text-red-600" onClick={() => h.cancel([o])}>
      {t('orders.action.cancel')}
    </Button>
  );

  if (o.status === 'PENDING_PAYMENT')
    return (
      <>
        {a.has('PAY') && o.sessionId != null ? (
          <Button size="sm" onClick={() => h.pay(o.sessionId as number)}>
            {t('orders.action.pay')}
          </Button>
        ) : (
          <Button size="sm" variant="outline" iconLeft="clock" disabled>
            {t('orders.action.await_shop')}
          </Button>
        )}
        {cancel}
      </>
    );
  const review = a.has('REVIEW') && (
    <Button size="sm" iconLeft="star" href={`${orderHref(o.id)}?review=1`}>
      {t('orders.action.review')}
    </Button>
  );
  if (o.status !== 'COMPLETED' && (a.has('CONFIRM_RECEIPT') || a.has('REQUEST_RETURN') || review))
    return (
      <>
        {review}
        {a.has('CONFIRM_RECEIPT') && (
          <Button size="sm" iconLeft="check" onClick={() => h.confirm(o)}>
            {t('orders.action.received')}
          </Button>
        )}
        {a.has('REQUEST_RETURN') && (
          <Button
            size="sm"
            variant="outline"
            iconLeft="undo-2"
            href={`${orderHref(o.id)}?return=1`}
          >
            {t('orders.action.return')}
          </Button>
        )}
        {track(false)}
      </>
    );
  if (a.has('REFUND_RETURNED'))
    return (
      <>
        {track(true)}
        <Button
          size="sm"
          variant="ghost"
          className="text-red-600"
          onClick={() => h.refundReturned(o)}
        >
          {t('orders.action.refund_returned')}
        </Button>
        {chat}
      </>
    );
  if (a.has('VIEW_RETURN'))
    return (
      <>
        <Button size="sm" iconLeft="undo-2" href={`${orderHref(o.id)}#return`}>
          {t('orders.action.view_return')}
        </Button>
        {chat}
      </>
    );
  if (o.status === 'COMPLETED')
    return (
      <>
        {review || (
          <Button size="sm" iconLeft="star" disabled>
            {t('orders.action.reviewed')}
          </Button>
        )}
        {again}
        {chat}
      </>
    );
  if (a.has('TRACK'))
    return (
      <>
        {track(!cancel)}
        {chat}
        {cancel}
      </>
    );
  return (
    <>
      {again}
      {chat}
    </>
  );
}
