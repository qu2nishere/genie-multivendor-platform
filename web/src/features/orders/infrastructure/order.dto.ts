// GET /me/orders (7.1), GET /me/orders/{id} (7.2) — snake_case.
import type {
  CancelReason,
  Carrier,
  OrderAction,
  OrderStatus,
  PaymentMethod,
} from '../domain/order.types';

export interface OrderItemDto {
  id: number;
  product_id: number;
  variant_id: number;
  /** Chưa có trong $OrderItem — client cần để dựng liên kết /p/{slug}-{id} (ghi G13.20). */
  product_slug: string;
  product_name: string;
  image_url: string;
  variant_name: string;
  quantity: number;
  unit_price: number;
  paid_unit_price?: number;
}

export interface ShopMiniDto {
  id: number;
  name: string;
  is_mall: boolean;
}

export interface OrderSummaryDto {
  id: number;
  code: string;
  checkout_session_id: number | null;
  status: OrderStatus;
  payment_method: PaymentMethod;
  shop: ShopMiniDto;
  items: OrderItemDto[];
  subtotal: number;
  shipping_fee: number;
  discount_total: number;
  grand_total: number;
  payment_expires_at: string | null;
  delivered_at: string | null;
  customer_confirmed_at?: string | null;
  is_reviewed: boolean;
  allowed_actions: OrderAction[];
}

/** Dòng hành trình (7.2): `source` = ORDER (mốc của đơn, description null) | CARRIER. */
export interface TimelineEventDto {
  status: string;
  source?: 'ORDER' | 'CARRIER';
  description: string | null;
  location: string | null;
  occurred_at: string;
}

export interface ShipmentDto {
  carrier: Carrier;
  tracking_code: string;
  estimated_delivery_at: string | null;
  delivered_at: string | null;
  events: TimelineEventDto[];
}

export interface RefundSummaryDto {
  id: number;
  code: string;
  status: string;
  request_type: 'RETURN_AND_REFUND' | 'REFUND_ONLY';
  reason_code: string;
  refund_amount: number;
  shop_message: string | null;
  /** Ai viết `shop_message`: shop hay nhân viên Genie. */
  message_from?: 'SHOP' | 'PLATFORM' | null;
  /** Vì sao yêu cầu bị đóng (chỉ khi REJECTED). */
  close_reason?: string | null;
  deadline_at: string | null;
  refund_bank_masked: string | null;
  resolved_at: string | null;
}

export interface OrderDetailDto extends OrderSummaryDto {
  placed_at: string;
  money: {
    subtotal: number;
    shipping_fee: number;
    /** Tổng mọi khoản giảm (gồm cả Điểm). Bốn dòng dưới tách riêng; đơn mock cũ chỉ có tổng. */
    discount_total: number;
    shop_discount?: number;
    platform_discount?: number;
    freeship_discount?: number;
    coin_discount: number;
    grand_total: number;
  };
  shipping_address: { recipient_name: string; phone_number: string; full_address: string };
  shipment: ShipmentDto | null;
  escrow_release_at: string | null;
  return_decision_due_at?: string | null;
  /** Hạn shop bàn giao (policy 10.7) — chỉ khi đơn CONFIRMED / PREPARING. */
  handover?: { due_at: string; overdue: boolean; auto_cancel_at: string } | null;
  /** API 11.19 — hãng báo thất lạc kiện chiều đi. */
  lost_parcel?: { status: 'VERIFYING' | 'CONFIRMED'; reported_at: string; cod?: boolean } | null;
  return_window_closed: boolean;
  refund_request: RefundSummaryDto | null;
  cancel_reason: CancelReason | string | null;
  note: string | null;
  milestones?: TimelineEventDto[];
  cancelled_by?: 'CUSTOMER' | 'VENDOR' | 'SYSTEM' | null;
  cancelled_at?: string | null;
  completed_at?: string | null;
}

/** 7.3 */
export interface CancelResultDto {
  status: string;
  refund_initiated: boolean;
  cancelled_order_ids?: number[];
}

/** 6.13 */
export interface CancelSessionResultDto {
  cancelled_order_ids: number[];
}

/** 7.4 */
export interface ConfirmReceiptDto {
  status: OrderStatus;
  completed_at: string | null;
  escrow_released?: boolean;
  message?: 'COD_AWAITING_REMITTANCE' | 'ESCROW_ON_HOLD' | null;
}
