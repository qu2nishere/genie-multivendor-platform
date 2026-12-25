import type {
  ConfirmReceiptResult,
  OrderDetail,
  OrderItem,
  OrderSummary,
  ShipmentEvent,
} from '../domain/order.types';
import type {
  ConfirmReceiptDto,
  OrderDetailDto,
  OrderItemDto,
  OrderSummaryDto,
  TimelineEventDto,
} from './order.dto';

const toEvent = (e: TimelineEventDto): ShipmentEvent => ({
  status: e.status,
  source: e.source ?? 'CARRIER',
  description: e.description,
  location: e.location,
  occurredAt: e.occurred_at,
});

const toItem = (d: OrderItemDto): OrderItem => ({
  id: d.id,
  productId: d.product_id,
  variantId: d.variant_id,
  productSlug: d.product_slug,
  title: d.product_name,
  image: d.image_url,
  variantLabel: d.variant_name,
  qty: d.quantity,
  price: d.unit_price,
  paidUnitPrice: d.paid_unit_price ?? null,
});

export const toOrderSummary = (d: OrderSummaryDto): OrderSummary => ({
  id: d.id,
  code: d.code,
  sessionId: d.checkout_session_id,
  status: d.status,
  paymentMethod: d.payment_method,
  shop: { id: d.shop.id, name: d.shop.name, authentic: d.shop.is_mall },
  items: d.items.map(toItem),
  subtotal: d.subtotal,
  shippingFee: d.shipping_fee,
  discountTotal: d.discount_total,
  grandTotal: d.grand_total,
  paymentExpiresAt: d.payment_expires_at,
  deliveredAt: d.delivered_at,
  customerConfirmedAt: d.customer_confirmed_at ?? null,
  reviewed: d.is_reviewed,
  actions: d.allowed_actions,
});

export const toOrderDetail = (d: OrderDetailDto): OrderDetail => ({
  ...toOrderSummary(d),
  placedAt: d.placed_at,
  shopDiscount: d.money.shop_discount ?? 0,
  platformDiscount: d.money.platform_discount ?? 0,
  freeshipDiscount: d.money.freeship_discount ?? 0,
  coinDiscount: d.money.coin_discount,
  otherDiscount:
    d.money.shop_discount === undefined ? d.money.discount_total - d.money.coin_discount : 0,
  address: {
    recipient: d.shipping_address.recipient_name,
    phone: d.shipping_address.phone_number,
    full: d.shipping_address.full_address,
  },
  shipment: d.shipment && {
    carrier: d.shipment.carrier,
    trackingCode: d.shipment.tracking_code,
    estimatedDeliveryAt: d.shipment.estimated_delivery_at,
    deliveredAt: d.shipment.delivered_at,
    events: d.shipment.events.map(toEvent),
  },
  escrowReleaseAt: d.escrow_release_at,
  returnDecisionDueAt: d.return_decision_due_at ?? null,
  handover: d.handover
    ? { overdue: d.handover.overdue, autoCancelAt: d.handover.auto_cancel_at }
    : null,
  lostParcel: d.lost_parcel
    ? { status: d.lost_parcel.status, reportedAt: d.lost_parcel.reported_at }
    : null,
  returnWindowClosed: d.return_window_closed,
  refund: d.refund_request && {
    id: d.refund_request.id,
    code: d.refund_request.code,
    status: d.refund_request.status,
    requestType: d.refund_request.request_type,
    reasonCode: d.refund_request.reason_code,
    refundAmount: d.refund_request.refund_amount,
    shopMessage: d.refund_request.shop_message,
    messageFrom: d.refund_request.message_from ?? null,
    closeReason: d.refund_request.close_reason ?? null,
    deadlineAt: d.refund_request.deadline_at,
    refundBankMasked: d.refund_request.refund_bank_masked,
    resolvedAt: d.refund_request.resolved_at,
  },
  cancelReason: d.cancel_reason,
  note: d.note,
  milestones: (d.milestones ?? []).map(toEvent),
  cancelledBy: d.cancelled_by ?? null,
  cancelledAt: d.cancelled_at ?? null,
  completedAt: d.completed_at ?? null,
});

export const toConfirmResult = (d: ConfirmReceiptDto): ConfirmReceiptResult => ({
  status: d.status,
  completedAt: d.completed_at,
  escrowReleased: d.escrow_released ?? d.status === 'COMPLETED',
  message: d.message ?? null,
});
