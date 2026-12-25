// $CheckoutSession + khối payment (API_SPEC 6.10–6.12) — snake_case.
import type { PaymentState } from '../domain/checkout.types';
import type { PaymentOptionDto } from './shipping.dto';

export type PaymentDto =
  /** payment_url = null khi chưa có cổng thanh toán thật (plan C2 D3 — cổng giả lập). */
  (
    | { method: 'VNPAY'; payment_url: string | null }
    | {
        method: 'VIETQR';
        vietqr: {
          bank_name: string;
          account_number: string;
          account_name: string;
          amount: number;
          transfer_content: string;
          qr_payload: string;
          /** Ảnh QR của SePay (plan C3 E05) — bản mock không có. */
          qr_image_url?: string | null;
          /** Backend đang giả lập SePay: không có mã ngân hàng, khách bấm nút giả lập. */
          simulated?: boolean;
          expires_at: string;
        } | null;
      }
    | { method: 'COD' }
  ) & {
    /** Trạng thái giao dịch mới nhất (plan C3) — mock / COD không có. */
    status?: PaymentState | null;
  };

export interface CheckoutSessionDto {
  id: number;
  code: string;
  status: 'INITIATED' | 'PAYMENT_PENDING' | 'COMPLETED' | 'FAILED' | 'EXPIRED';
  payment_method: 'VNPAY' | 'VIETQR' | 'COD';
  created_at: string;
  reservation_expires_at: string;
  orders: { id: number; code: string; shop: { id: number; name: string }; grand_total: number }[];
  summary: {
    subtotal: number;
    shipping_total: number;
    discount_total: number;
    coin_discount: number;
    grand_total: number;
  };
  payment?: PaymentDto;
  payment_methods?: PaymentOptionDto[];
}

export interface PlaceOrderDto {
  cart_item_ids: number[];
  address_id: number;
  /** null khi backend chưa áp voucher (plan C2 D2) — mock gửi mã chuỗi, API thật nhận id số (plan C6 X08.01). */
  vouchers: {
    platform_voucher_id: string | number | null;
    freeship_voucher_id: string | number | null;
    shop_vouchers: { shop_id: number; voucher_id: string | number }[];
  } | null;
  use_coins: boolean;
  coin_limit?: number;
  notes: { shop_id: number; note: string }[];
  carriers?: { shop_id: number; carrier: string }[];
  payment_method: 'VNPAY' | 'VIETQR' | 'COD';
  return_url: string;
}
