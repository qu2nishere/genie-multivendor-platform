import type { SellerOrder } from '../domain/order.types';
import type { SellerOrderDto } from './order.dto';

/** Server trả SKU thay tên khi biến thể không có tên — tách ra để màn hình không hiện hai lần một mã. */
export const variantOf = (d: { variant_name: string | null; sku?: string | null }) => ({
  variant: d.variant_name && d.variant_name !== d.sku ? d.variant_name : '',
  sku: d.sku ?? '',
});

export const toSellerOrder = (d: SellerOrderDto): SellerOrder => ({
  id: d.id,
  code: d.code,
  status: d.status,
  payment: d.payment_method,
  shippingCarrier: d.shipping_carrier ?? null,
  customer: { id: d.customer.id, name: d.customer.name, avatarUrl: d.customer.avatar_url },
  shipTo: d.ship_to,
  items: d.items.map((i) => ({
    name: i.product_name,
    ...variantOf(i),
    quantity: i.quantity,
    unitPrice: i.unit_price,
  })),
  total: d.grand_total,
  note: d.buyer_note,
  autoConfirmed: d.auto_confirmed,
  confirmedAt: d.confirmed_at,
  readyForPickupAt: d.ready_for_pickup_at,
  deliveredAt: d.delivered_at,
  returnDecisionDueAt: d.return_decision_due_at ?? null,
  lostParcel: d.lost_parcel
    ? { status: d.lost_parcel.status, reportedAt: d.lost_parcel.reported_at }
    : null,
  cancel: d.cancelled_by
    ? { by: d.cancelled_by, reason: d.cancel_reason ?? null, note: d.cancel_note ?? null }
    : null,
  handover: d.handover
    ? {
        dueAt: d.handover.due_at,
        overdue: d.handover.overdue,
        autoCancelAt: d.handover.auto_cancel_at,
      }
    : null,
  shipment: d.shipment && {
    carrier: d.shipment.carrier,
    trackingCode: d.shipment.tracking_code,
    status: d.shipment.status,
    statusText: d.shipment.carrier_status_text,
  },
  createdAt: d.created_at,
});
