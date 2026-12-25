// DTO snake_case — GET /seller/orders (API_SPEC 10.3).
export interface SellerOrderDto {
  id: number;
  code: string;
  status:
    | 'NEW'
    | 'CONFIRMED'
    | 'PREPARING'
    | 'DELIVERING'
    | 'DELIVERED'
    | 'RETURNS'
    | 'RETURN_PENDING'
    | 'CANCELLED';
  payment_method: 'VNPAY' | 'VIETQR' | 'COD';
  shipping_carrier?: 'GHN' | 'GHTK' | 'VIETTEL_POST' | 'JNT_EXPRESS' | 'GENIE_EXPRESS' | null;
  customer: { id: number; name: string; avatar_url: string | null };
  ship_to: string;
  items: {
    product_name: string;
    variant_name: string | null;
    sku?: string | null;
    quantity: number;
    unit_price: number;
  }[];
  grand_total: number;
  buyer_note: string | null;
  auto_confirmed?: boolean;
  confirmed_at?: string | null;
  ready_for_pickup_at?: string | null;
  delivered_at?: string | null;
  /** RETURN_PENDING: hạn giao lại / xác nhận hoàn tiền — quá hạn sàn tự hoàn tiền cho khách. */
  return_decision_due_at?: string | null;
  lost_parcel?: { status: 'VERIFYING' | 'CONFIRMED'; reported_at: string } | null;
  /** Đơn đã hủy: ai hủy, mã lý do (16.4), ghi chú. */
  cancelled_by?: 'CUSTOMER' | 'VENDOR' | 'SYSTEM' | null;
  cancel_reason?: string | null;
  cancel_note?: string | null;
  /** Đơn đang chờ shop bàn giao: hạn, đã trễ chưa, lúc tự hủy (policy 10.7). */
  handover?: { due_at: string; overdue: boolean; auto_cancel_at: string } | null;
  shipment: {
    carrier: 'GHN' | 'GHTK' | 'VIETTEL_POST' | 'JNT_EXPRESS' | 'GENIE_EXPRESS';
    tracking_code: string | null;
    status:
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
    carrier_status_text: string;
  } | null;
  created_at: string;
}

/** summary.counts theo tab (badge "Mới", "Chờ chuẩn bị"…). */
export type OrderCountsDto = Record<
  'ALL' | 'NEW' | 'TO_PREPARE' | 'DELIVERING' | 'DELIVERED' | 'RETURNS' | 'CANCELLED',
  number
>;
