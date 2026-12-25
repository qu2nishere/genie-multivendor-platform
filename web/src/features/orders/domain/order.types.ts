// Miền đơn mua (plan G10.30; API_SPEC 7.1–7.4, 16.3; prototype data.jsx ORDERS, Account.jsx, OrderTracking.jsx).

/** Trạng thái đơn — đúng enum backend (ENTITY orders.status). */
export type OrderStatus =
  | 'PENDING_PAYMENT'
  | 'PAID'
  | 'CONFIRMED'
  | 'PREPARING'
  | 'READY_FOR_PICKUP'
  | 'DELIVERING'
  | 'DELIVERY_FAILED'
  | 'DELIVERED'
  | 'COMPLETED'
  | 'RETURN_REQUESTED'
  | 'RETURN_APPROVED'
  | 'RETURN_REJECTED'
  | 'RETURNING'
  | 'RETURNED_AWAITING_ACTION'
  | 'RETURNED_TO_VENDOR'
  | 'PARTIALLY_REFUNDED'
  | 'REFUNDED'
  | 'CANCELLED'
  | 'CANCELLED_BY_VENDOR'
  | 'AUTO_CANCELLED';

export type PaymentMethod = 'VNPAY' | 'VIETQR' | 'COD';

/** Tab "Đơn mua" (status_group). */
export type StatusGroup =
  'TO_PAY' | 'SHIPPING' | 'TO_RECEIVE' | 'COMPLETED' | 'RETURN' | 'CANCELLED';

/** Nút được phép trên đơn (allowed_actions do server trả). */
export type OrderAction =
  | 'PAY'
  | 'CANCEL'
  | 'TRACK'
  | 'CHAT'
  | 'CONFIRM_RECEIPT'
  | 'REQUEST_RETURN'
  | 'VIEW_RETURN'
  | 'REVIEW'
  | 'BUY_AGAIN'
  /** Hàng bị hãng hoàn về shop, shop chưa giao lại — khách hủy và nhận lại tiền (API 7.5). */
  | 'REFUND_RETURNED';

/** Lý do hủy của khách (API_SPEC 16.4). */
export type CancelReason =
  'CHANGE_OF_MIND' | 'CHANGE_ADDRESS' | 'CHANGE_VARIANT' | 'FOUND_BETTER_PRICE' | 'OTHER';

export interface OrderShop {
  id: number;
  name: string;
  authentic: boolean;
}

export interface OrderItem {
  id: number;
  productId: number;
  variantId: number;
  productSlug: string;
  title: string;
  image: string;
  variantLabel: string;
  qty: number;
  price: number;
  /** Đơn giá sau giảm giá đã phân bổ (trang chi tiết) — tính tiền hoàn dự kiến. */
  paidUnitPrice: number | null;
}

/** Thẻ đơn trong danh sách (7.1). */
export interface OrderSummary {
  id: number;
  code: string;
  sessionId: number | null;
  status: OrderStatus;
  paymentMethod: PaymentMethod;
  shop: OrderShop;
  items: OrderItem[];
  subtotal: number;
  shippingFee: number;
  discountTotal: number;
  grandTotal: number;
  paymentExpiresAt: string | null;
  /** ĐVVC đã báo giao thành công (hiện "Giao thành công", tính tab Chờ giao hàng cho COD). */
  deliveredAt: string | null;
  /** Khách đã bấm "Đã nhận hàng" (đơn COD chờ đối soát vẫn ở DELIVERED) — plan C5 Q12. */
  customerConfirmedAt?: string | null;
  reviewed: boolean;
  actions: OrderAction[];
}

export type Carrier = 'GHN' | 'GHTK' | 'VIETTEL_POST' | 'JNT_EXPRESS' | 'GENIE_EXPRESS';

/** Một dòng hành trình: sự kiện hãng (CARRIER, có mô tả) hoặc mốc của đơn trên sàn (ORDER, client dịch theo status). */
export interface ShipmentEvent {
  status: string;
  source?: 'ORDER' | 'CARRIER';
  description: string | null;
  location: string | null;
  occurredAt: string;
}

export interface Shipment {
  carrier: Carrier;
  trackingCode: string;
  estimatedDeliveryAt: string | null;
  deliveredAt: string | null;
  /** Mới nhất trước. */
  events: ShipmentEvent[];
}

/** Tóm tắt yêu cầu trả hàng gắn với đơn (7.2 refund_request). */
export interface OrderRefund {
  id: number;
  code: string;
  status: string;
  requestType: 'RETURN_AND_REFUND' | 'REFUND_ONLY';
  reasonCode: string;
  refundAmount: number;
  shopMessage: string | null;
  messageFrom?: 'SHOP' | 'PLATFORM' | null;
  closeReason?: string | null;
  deadlineAt: string | null;
  refundBankMasked: string | null;
  resolvedAt: string | null;
}

/** Trang theo dõi đơn (7.2). */
export interface OrderDetail extends OrderSummary {
  placedAt: string;
  shopDiscount: number;
  platformDiscount: number;
  freeshipDiscount: number;
  coinDiscount: number;
  /** Phần giảm chưa rõ của voucher nào (dữ liệu chỉ có tổng). */
  otherDiscount: number;
  address: { recipient: string; phone: string; full: string };
  shipment: Shipment | null;
  escrowReleaseAt: string | null;
  /** Hạn shop / khách xử lý hàng hoàn về (RETURNED_AWAITING_ACTION) — quá hạn Genie tự hoàn tiền. */
  returnDecisionDueAt: string | null;
  /** Shop trễ hạn bàn giao và lúc đơn tự hủy (policy 10.7). */
  handover: { overdue: boolean; autoCancelAt: string } | null;
  returnWindowClosed: boolean;
  refund: OrderRefund | null;
  cancelReason: string | null;
  note: string | null;
  /** Mốc của đơn trên sàn, mới nhất trước (7.2 milestones) — dùng khi chưa có vận đơn. */
  milestones: ShipmentEvent[];
  cancelledBy: 'CUSTOMER' | 'VENDOR' | 'SYSTEM' | null;
  cancelledAt: string | null;
  completedAt: string | null;
  /** Hãng báo thất lạc kiện chiều đi (policy 10.6): Genie đang xác minh / đã xác nhận. */
  lostParcel: { status: 'VERIFYING' | 'CONFIRMED'; reportedAt: string } | null;
}

/** Một trang "Đơn mua" (7.1 cursor) + số đơn theo tab do server đếm. */
export interface OrderPage {
  items: OrderSummary[];
  counts: Record<StatusGroup, number>;
  nextCursor: string | null;
}

/** Kết quả "Đã nhận hàng" (7.4): COD chưa đối soát → chỉ ghi nhận, chưa hoàn tất. */
export interface ConfirmReceiptResult {
  status: OrderStatus;
  completedAt: string | null;
  escrowReleased: boolean;
  message: 'COD_AWAITING_REMITTANCE' | 'ESCROW_ON_HOLD' | null;
}

/** Nhiều đơn cùng phiên chờ thanh toán / đã hủy → hiện thành một "Nhóm đơn hàng". */
export type OrderRow =
  | { kind: 'single'; order: OrderSummary }
  | { kind: 'group'; sessionId: number; orders: OrderSummary[] };
