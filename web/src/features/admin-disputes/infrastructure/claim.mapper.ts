import type { CarrierClaim, CarrierClaimDetail } from '../domain/claim.types';
import type { CarrierClaimDetailDto, CarrierClaimRowDto } from './claim.dto';

export const toCarrierClaim = (d: CarrierClaimRowDto): CarrierClaim => ({
  id: d.claim.id,
  orderId: d.claim.order_id,
  orderCode: d.order?.code ?? null,
  orderStatus: d.order?.status ?? null,
  paymentMethod: d.order?.payment_method ?? null,
  carrier: d.claim.carrier_type,
  kind: d.claim.kind,
  status: d.claim.status,
  trackingCode: d.tracking_code,
  advancedAmount: d.claim.advanced_amount,
  suggestedAmount: d.claim.suggested_amount,
  compensatedAmount: d.claim.compensated_amount,
  outstandingAmount: d.claim.outstanding_amount,
  note: d.claim.note,
  createdAt: d.claim.created_at,
});

export const toCarrierClaimDetail = (d: CarrierClaimDetailDto): CarrierClaimDetail => ({
  ...toCarrierClaim(d),
  events: d.events.map((e) => ({
    status: e.status,
    occurredAt: e.occurred_at,
    location: e.location,
    description: e.description,
  })),
  preview: {
    customerCash: d.preview.customer_cash,
    customerCoins: d.preview.customer_coins,
    vendorNet: d.preview.vendor_net,
    platformAdvance: d.preview.platform_advance,
  },
});
