// Miền thanh toán (plan G10.16; API_SPEC 6.10–6.13; prototype Checkout.jsx PAYMENTS, OrderDone).

/** Phương thức thanh toán trong phạm vi (TS 3.5): VNPay, VietQR (SePay xác nhận), COD. */
export type PaymentMethod = 'VNPAY' | 'VIETQR' | 'COD';
export const PAYMENT_METHODS: PaymentMethod[] = ['VNPAY', 'VIETQR', 'COD'];

/** Phương thức thanh toán ở mức tiền hiện tại (API 6.8, 6.11 `payment_methods` — policy thanh toán tối thiểu mục 5.2). */
export interface PaymentOption {
  method: PaymentMethod;
  available: boolean;
  /** Số tiền nhỏ nhất phương thức nhận; `null` = không đặt mức. */
  minAmount: number | null;
  /** Số Điểm cần dùng bớt để phương thức mở lại; `null` = không cần hoặc bớt hết vẫn không đủ. */
  coinReduction: number | null;
}

/** Giữ chỗ tồn kho 15 phút sau khi đặt (soft-lock). */
export const HOLD_MINUTES = 15;
/** Lời nhắn cho shop tối đa 500 ký tự. */
export const NOTE_MAX = 500;

/** `CANCELLED`: khách hủy cả nhóm đơn chưa thanh toán (API 6.13 — plan 2026-11-30 C5 Q8). */
export type CheckoutStatus =
  'INITIATED' | 'PAYMENT_PENDING' | 'COMPLETED' | 'FAILED' | 'EXPIRED' | 'CANCELLED';

/**
 * Trạng thái giao dịch thanh toán mới nhất của phiên (API 6.11 `payment.status`, plan C3). Thanh toán thất bại giữ
 * phiên `PAYMENT_PENDING` (hàng còn giữ tới hết 15 phút — khách thanh toán lại được), nên trang kết quả đọc thêm trường này.
 */
export type PaymentState =
  | 'PENDING'
  | 'REQUIRES_ACTION'
  | 'SUCCESS'
  | 'FAILED'
  | 'EXPIRED'
  | 'REFUNDED'
  | 'PARTIALLY_REFUNDED'
  | 'CANCELLED';

export interface VietQrInfo {
  bankName: string;
  accountNumber: string;
  accountName: string;
  amount: number;
  /** Nội dung chuyển khoản `TR{mã}` để SePay đối soát. */
  transferContent: string;
  qrPayload: string;
  /** Ảnh QR do SePay vẽ (`qr.sepay.vn`); không có → vẽ từ `qrPayload`. */
  qrImageUrl?: string;
  /** Chuyển khoản giả lập: không hiện mã ngân hàng. */
  simulated?: boolean;
  expiresAt: string;
}

export type PaymentInstruction =
  | { method: 'VNPAY'; paymentUrl: string }
  | { method: 'VIETQR'; vietqr: VietQrInfo }
  | { method: 'COD' };

export interface CheckoutOrderRef {
  id: number;
  /** Mã đơn TR-yyyyMMdd-NNNNNN (R11). */
  code: string;
  shop: { id: number; name: string };
  grandTotal: number;
}

/** Phiên đặt hàng = một lần bấm "Đặt hàng", tách N đơn con theo shop ($CheckoutSession). */
export interface CheckoutSession {
  id: number;
  code: string;
  status: CheckoutStatus;
  paymentMethod: PaymentMethod;
  createdAt: string;
  reservationExpiresAt: string;
  orders: CheckoutOrderRef[];
  summary: {
    subtotal: number;
    shippingTotal: number;
    discountTotal: number;
    coinDiscount: number;
    grandTotal: number;
  };
  payment: PaymentInstruction | null;
  /** `null` = COD / chưa có giao dịch. */
  paymentStatus: PaymentState | null;
  /** Phương thức chọn được khi thanh toán lại. */
  paymentMethods: PaymentOption[];
}

/** Yêu cầu đặt hàng (6.10). Server tính lại giá — client không gửi tiền. */
export interface PlaceOrderInput {
  cartItemIds: number[];
  addressId: number;
  vouchers: {
    platformId: string | null;
    freeshipId: string | null;
    shop: { shopId: number; voucherId: string }[];
  };
  useCoins: boolean;
  /** Chỉ dùng tối đa chừng này Điểm (`null` = dùng hết mức cho phép). */
  coinLimit?: number | null;
  notes: { shopId: number; note: string }[];
  carriers?: { shopId: number; carrier: string }[];
  paymentMethod: PaymentMethod;
  returnUrl: string;
}

/**
 * Bảng giá phía client đã hiển thị (giỏ + trang thanh toán). Khi chạy mock không có engine giá phía
 * server nên lớp mock dựng đơn từ bảng này; API thật bỏ qua (server tự tính lại — 6.8 / 6.10).
 */
export interface CheckoutQuote {
  orders: {
    shop: { id: number; name: string };
    items: {
      cartItemId: number;
      productId: number;
      variantId: number;
      productSlug: string;
      title: string;
      image: string;
      variantLabel: string;
      price: number;
      qty: number;
    }[];
    subtotal: number;
    shipping: number;
    discount: number;
    total: number;
  }[];
  summary: CheckoutSession['summary'];
  address: { recipient: string; phone: string; full: string };
}
