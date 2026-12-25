// Đơn hàng phía shop (API_SPEC 10.3; prototype vendor/data.jsx ORDERS, Fulfillment.jsx).
/** `RETURN_PENDING`: hãng đã hoàn hàng về shop — chờ shop giao lại hoặc xác nhận hoàn tiền (plan 2026-12-18). */
export type SellerOrderStatus =
  | 'NEW'
  | 'CONFIRMED'
  | 'PREPARING'
  | 'DELIVERING'
  | 'DELIVERED'
  | 'RETURNS'
  | 'RETURN_PENDING'
  | 'CANCELLED';

export type ShipmentStatus =
  | 'AWAITING_PICKUP'
  | 'PICKED_UP'
  | 'FAILED'
  | 'RETURNING'
  | 'RETURNED'
  | 'LOST'
  | 'IN_TRANSIT'
  | 'OUT_FOR_DELIVERY'
  | 'DELIVERY_FAILED'
  | 'DELIVERED'
  | 'CANCELLED';

export type Carrier = 'GHN' | 'GHTK' | 'VIETTEL_POST' | 'JNT_EXPRESS' | 'GENIE_EXPRESS';
export type PaymentMethod = 'VNPAY' | 'VIETQR' | 'COD';

/** Tab danh sách (10.3 `tab`; "Trả hàng" là màn riêng 10.4). */
export type OrderTab =
  'ALL' | 'NEW' | 'TO_PREPARE' | 'DELIVERING' | 'DELIVERED' | 'RETURNS' | 'CANCELLED';

export interface SellerOrderItem {
  name: string;
  /** Tên biến thể chụp lúc đặt; rỗng khi sản phẩm không có phân loại. */
  variant: string;
  /** Mã SKU để tìm hàng trong kho. */
  sku: string;
  quantity: number;
  unitPrice: number;
}

/** Net Amount = Subtotal − voucher shop − phần đã hoàn − hoa hồng − ship shop chịu (policy mục 7). */
export interface SellerOrderMoney {
  subtotal: number;
  shopDiscount: number;
  refunded: number;
  gross: number;
  commission: number;
  shopShipping: number;
  returnShipping: number;
  net: number;
  /** Ký quỹ đã hoàn hết cho khách — shop không nhận tiền. */
  closed: boolean;
}

export interface SellerOrder {
  id: number;
  code: string;
  status: SellerOrderStatus;
  payment: PaymentMethod;
  /** Hãng vận chuyển khách hàng đã chọn khi thanh toán (NULL ở đơn cũ trước nâng cấp). */
  shippingCarrier?: Carrier | null;
  customer: { id: number; name: string; avatarUrl: string | null };
  shipTo: string;
  items: SellerOrderItem[];
  total: number;
  note: string | null;
  autoConfirmed?: boolean;
  confirmedAt?: string | null;
  readyForPickupAt?: string | null;
  deliveredAt?: string | null;
  returnDecisionDueAt?: string | null;
  /** Hãng báo thất lạc kiện chiều đi (policy 10.6) — shop vẫn nhận đủ tiền hàng khi Genie xác nhận. */
  lostParcel?: { status: 'VERIFYING' | 'CONFIRMED'; reportedAt: string } | null;
  /** Đơn đã hủy: ai hủy và vì sao (mã 16.4). */
  cancel?: {
    by: 'CUSTOMER' | 'VENDOR' | 'SYSTEM';
    reason: string | null;
    note: string | null;
  } | null;
  /** Hạn bàn giao cho đơn vị vận chuyển — chỉ có khi đơn đang chờ shop (policy 10.7). */
  handover?: { dueAt: string; overdue: boolean; autoCancelAt: string } | null;
  shipment: {
    carrier: Carrier;
    trackingCode: string | null;
    status: ShipmentStatus;
    statusText: string;
  } | null;
  createdAt: string;
}

/** Màu huy hiệu (trùng tên StatusBadge của shared/ui). */
export type BadgeTone = 'PENDING' | 'PAID' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED' | 'ERROR';

export interface OrderListQuery {
  tab?: OrderTab;
  q?: string;
  sort?: 'NEWEST' | 'OLDEST';
  /** Ngày đặt "YYYY-MM-DD" giờ Việt Nam, tính cả hai đầu; trống = không giới hạn. */
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}
