// Xử lý đơn phía shop (API_SPEC 10.3): chi tiết, xác nhận, từ chối, chuẩn bị, báo giá hãng, bàn giao ĐVVC,
// phiếu gửi hàng. Mock ghi vào kho dùng chung để Tổng quan, huy hiệu nav, tìm nhanh đổi theo.
import { isMocked } from '@/shared/config/env';
import { api, requestBlob } from '@/shared/api/http';
import { newIdempotencyKey } from '@/shared/api/idempotency';
import { mockDelay, mockFail } from '@/shared/api/mock';
import { sellerOrdersStore, type MockSellerOrder } from '@/shared/api/mock/seller';
import type { RejectReason, ShippingQuote } from '../domain/fulfillment.rules';
import type { Carrier, SellerOrder } from '../domain/order.types';
import type { SellerOrderMoney } from '../domain/order.types';
import type { SellerOrderDto } from './order.dto';
import { toSellerOrder } from './order.mapper';

export interface SellerOrderDetail extends SellerOrder {
  address: { recipient: string; phone: string; full: string };
  /** Vận đơn chiều đi trước (đã hoàn về) khi đơn được giao lại. */
  previousShipments: { carrier: Carrier; trackingCode: string; status: string }[];
  /** Tổng phí các vận đơn giao lại — shop chịu, trừ khi giải ngân. */
  redeliveryFee: number;
  refund: { status: string; amount: number; reason: string } | null;
  /** Hàng hoàn về đã được cộng lại kho. */
  restocked: boolean;
  /** Tiền shop nhận của đơn (policy mục 7); null khi đơn chưa có ký quỹ. */
  money: SellerOrderMoney | null;
}

interface DetailDto extends SellerOrderDto {
  shipping_address: { recipient_name: string; phone_number: string; full_address: string };
  previous_shipments?: { carrier: Carrier; tracking_code: string; status: string }[] | null;
  redelivery_fee?: number | null;
  refund?: { status: string; amount: number; reason: string } | null;
  restocked?: boolean;
  money?: {
    subtotal: number;
    shop_discount: number;
    refunded: number;
    gross_amount: number;
    commission: number;
    shop_shipping: number;
    return_shipping: number;
    net_amount: number;
    escrow_status: string;
  } | null;
}

export interface ShippingLabel {
  carrier: Carrier;
  trackingCode: string;
  recipient: string;
  shipTo: string;
  itemCount: number;
  codAmount: number;
  prepaid: boolean;
}

const toDetail = (d: DetailDto): SellerOrderDetail => ({
  ...toSellerOrder(d),
  address: {
    recipient: d.shipping_address.recipient_name,
    phone: d.shipping_address.phone_number,
    full: d.shipping_address.full_address,
  },
  previousShipments: (d.previous_shipments ?? []).map((s) => ({
    carrier: s.carrier,
    trackingCode: s.tracking_code,
    status: s.status,
  })),
  redeliveryFee: d.redelivery_fee ?? 0,
  refund: d.refund ?? null,
  restocked: d.restocked ?? false,
  money: d.money
    ? {
        subtotal: d.money.subtotal,
        shopDiscount: d.money.shop_discount,
        refunded: d.money.refunded,
        gross: d.money.gross_amount,
        commission: d.money.commission,
        shopShipping: d.money.shop_shipping,
        returnShipping: d.money.return_shipping,
        net: d.money.net_amount,
        closed: d.money.escrow_status === 'REFUNDED' || d.money.escrow_status === 'CLOSED_UNFUNDED',
      }
    : null,
});

function patch(id: number, f: (o: MockSellerOrder) => MockSellerOrder): MockSellerOrder {
  const all = sellerOrdersStore.get();
  const cur = all.find((o) => o.id === id);
  if (!cur) mockFail('GNE-ORD-4041');
  const next = f(cur);
  sellerOrdersStore.set(all.map((o) => (o.id === id ? next : o)));
  return next;
}

function need(id: number, status: MockSellerOrder['status']): MockSellerOrder {
  const o = sellerOrdersStore.get().find((x) => x.id === id);
  if (!o) mockFail('GNE-ORD-4041');
  if (o.status !== status) mockFail('GNE-ORD-4092');
  return o;
}

export async function getSellerOrder(id: number): Promise<SellerOrderDetail> {
  if (isMocked('seller-orders')) {
    await mockDelay(150);
    const o = sellerOrdersStore.get().find((x) => x.id === id);
    if (!o) mockFail('GNE-ORD-4041');
    const subtotal = o.items.reduce((n, i) => n + i.unit_price * i.quantity, 0);
    const commission = Math.round(subtotal * 0.05);
    return toDetail({
      ...o,
      money: {
        subtotal,
        shop_discount: 0,
        refunded: 0,
        gross_amount: subtotal,
        commission,
        shop_shipping: 0,
        return_shipping: 0,
        net_amount: subtotal - commission,
        escrow_status: 'HELD',
      },
      shipping_address: {
        recipient_name: o.customer.name,
        phone_number: '09******' + String(o.customer.id).slice(-2),
        full_address: o.ship_to,
      },
    });
  }
  return toDetail(await api.get<DetailDto>(`/seller/orders/${id}`));
}

export async function confirmOrder(id: number): Promise<void> {
  if (isMocked('seller-orders')) {
    await mockDelay(250);
    need(id, 'NEW');
    patch(id, (o) => ({ ...o, status: 'CONFIRMED' }));
    return;
  }
  await api.post(`/seller/orders/${id}/confirm`);
}

export async function rejectOrder(
  id: number,
  body: { reason: RejectReason; note: string | null },
): Promise<void> {
  if (isMocked('seller-orders')) {
    await mockDelay(300);
    const current = sellerOrdersStore.get().find((o) => o.id === id);
    if (!current || !['NEW', 'CONFIRMED', 'PREPARING'].includes(current.status))
      mockFail('GNE-ORD-4092');
    patch(id, (o) => ({
      ...o,
      status: 'CANCELLED',
      cancelled_by: 'VENDOR',
      cancel_reason: body.reason,
      cancel_note: body.note,
      handover: null,
      shipment: null,
    }));
    return;
  }
  await api.post(`/seller/orders/${id}/reject`, {
    reason_code: body.reason === 'UNSERVICEABLE_AREA' ? 'CANNOT_DELIVER_AREA' : body.reason,
    note: body.note,
  });
}

export async function prepareOrder(id: number): Promise<void> {
  if (isMocked('seller-orders')) {
    await mockDelay(250);
    need(id, 'CONFIRMED');
    patch(id, (o) => ({ ...o, status: 'PREPARING' }));
    return;
  }
  await api.post(`/seller/orders/${id}/prepare`);
}

/** Hàng bị hãng hoàn về: giao lại — đơn quay về PREPARING, tạo vận đơn mới như bình thường (phí shop chịu). */
export async function redeliverOrder(id: number): Promise<void> {
  if (isMocked('seller-orders')) {
    await mockDelay(250);
    need(id, 'RETURN_PENDING');
    patch(id, (o) => ({ ...o, status: 'PREPARING' }));
    return;
  }
  await api.post(`/seller/orders/${id}/redeliver`);
}

/** Hàng bị hãng hoàn về: kết thúc đơn, trả hàng về kho, hoàn tiền cho khách (COD: không thu). */
export async function confirmReturnRefund(id: number): Promise<void> {
  if (isMocked('seller-orders')) {
    await mockDelay(250);
    need(id, 'RETURN_PENDING');
    patch(id, (o) => ({ ...o, status: 'CANCELLED' }));
    return;
  }
  await api.post(`/seller/orders/${id}/confirm-return-refund`);
}

interface QuoteDto {
  carrier: Carrier;
  fee: number;
  estimated_days: number;
  is_selected: boolean;
}

export async function getShippingQuotes(id: number): Promise<ShippingQuote[]> {
  const map = (q: QuoteDto): ShippingQuote => ({
    carrier: q.carrier,
    fee: q.fee,
    estimatedDays: q.estimated_days,
    selected: q.is_selected,
  });
  if (isMocked('seller-orders')) {
    await mockDelay(300);
    // Hãng shop đã bật (Cài đặt → Vận chuyển: GHN, GHTK); hệ thống chọn phí thấp nhất
    return [
      { carrier: 'GHN', fee: 24000, estimated_days: 2, is_selected: false },
      { carrier: 'GHTK', fee: 22000, estimated_days: 3, is_selected: true },
    ].map((q) => map(q as QuoteDto));
  }
  return (await api.get<QuoteDto[]>(`/seller/orders/${id}/shipping-quotes`)).map(map);
}

/** 🔁 Bàn giao ĐVVC — một khóa idempotency cho mỗi lần bấm; ưu tiên hãng khách đã chọn lúc đặt hàng. */
export async function createShipment({
  id,
  carrier,
}: {
  id: number;
  carrier?: Carrier;
}): Promise<{ carrier: Carrier; trackingCode: string }> {
  if (isMocked('seller-orders')) {
    await mockDelay(500);
    need(id, 'PREPARING');
    const chosen: Carrier = carrier ?? 'GHN';
    const trackingCode = `VN${931042800 + id}`;
    patch(id, (o) => ({
      ...o,
      status: 'DELIVERING',
      shipment: {
        carrier: chosen,
        tracking_code: trackingCode,
        status: 'AWAITING_PICKUP',
        carrier_status_text: 'Chờ lấy hàng',
      },
    }));
    return { carrier: chosen, trackingCode };
  }
  const d = await api.post<{ carrier: Carrier; tracking_code: string }>(
    `/seller/orders/${id}/shipments`,
    carrier ? { carrier } : {},
    { idempotencyKey: newIdempotencyKey() },
  );
  return { carrier: d.carrier, trackingCode: d.tracking_code };
}

interface LabelDto {
  carrier: Carrier;
  tracking_code: string;
  recipient_name: string;
  ship_to: string;
  item_count: number;
  cod_amount: number;
  is_prepaid: boolean;
}

export async function getShippingLabel(id: number): Promise<ShippingLabel | Blob> {
  const map = (d: LabelDto): ShippingLabel => ({
    carrier: d.carrier,
    trackingCode: d.tracking_code,
    recipient: d.recipient_name,
    shipTo: d.ship_to,
    itemCount: d.item_count,
    codAmount: d.cod_amount,
    prepaid: d.is_prepaid,
  });
  if (isMocked('seller-orders')) {
    await mockDelay(150);
    const o = sellerOrdersStore.get().find((x) => x.id === id);
    if (!o?.shipment?.tracking_code) mockFail('GNE-ORD-4041');
    return map({
      carrier: o.shipment.carrier,
      tracking_code: o.shipment.tracking_code,
      recipient_name: o.customer.name,
      ship_to: o.ship_to,
      item_count: o.items.reduce((n, i) => n + i.quantity, 0),
      cod_amount: o.payment_method === 'COD' ? o.grand_total : 0,
      is_prepaid: o.payment_method !== 'COD',
    });
  }
  return (await requestBlob(`/seller/orders/${id}/shipping-label`)).blob;
}
