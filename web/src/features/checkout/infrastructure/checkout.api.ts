// Đặt hàng & thanh toán (API_SPEC 6.10–6.12). Mọi lệnh tạo tiền gửi Idempotency-Key (TS 8).
// Đặt hàng / xem phiên nối API thật khi `PUBLIC_REAL_API` có `checkout` (plan C2 O07.08); khối thanh toán VNPay / VietQR,
// thanh toán lại (6.12), giả lập chuyển khoản dev nối thật khi có thêm `payment` (plan C3 D20, E08.01).
import { api } from '@/shared/api/http';
import { mockDelay, mockFail } from '@/shared/api/mock';
import { isMocked } from '@/shared/config/env';
import { placedStore } from '@/shared/api/mock/placed';
import type {
  CheckoutQuote,
  CheckoutSession,
  PaymentMethod,
  PlaceOrderInput,
} from '../domain/checkout.types';
import { keepMethod, paymentOptions } from '../domain/checkout.rules';
import type { CheckoutSessionDto, PaymentDto } from './checkout.dto';
import { DISCOUNTS_ENABLED, SERVER_DISCOUNTS } from './shipping.api';
import { toCheckoutSession, toPayment, toPlaceOrderDto } from './checkout.mapper';
import {
  MOCK_SEPAY_MS,
  MOCK_VNPAY_URL,
  mockPlace,
  mockRepay,
  mockSettle,
  sessionDto,
} from './checkout.mock';

export { MOCK_VNPAY_URL };

const USE_MOCK = isMocked('checkout');
/**
 * Thanh toán online thật (C3). Đặt hàng thật mà chưa bật `payment` → bỏ khối payment như trước C3 (UI đưa sang trang kết
 * quả "chờ thanh toán"); `payment` không có nghĩa khi `checkout` còn mock (cổng giả lập của mock lo phần thanh toán).
 */
export const PAYMENT_LIVE = !USE_MOCK && !isMocked('payment');

const live = (s: CheckoutSession): CheckoutSession =>
  PAYMENT_LIVE ? s : { ...s, payment: null, paymentStatus: null };

/**
 * Đồng hồ giữ hàng ở trang Thanh toán (trước khi đặt) chỉ là mô phỏng của chế độ mock (G10.19). Nối API thật thì server
 * chỉ giữ hàng sau khi đặt (15 phút cố định, UC-ORD-07) → trang Thanh toán hiện dòng thông báo tĩnh (plan O11.03).
 */
export const HOLD_TIMER_BEFORE_ORDER = USE_MOCK;

/**
 * POST /me/checkout-sessions — đặt hàng: server tính lại giá, giữ chỗ 15 phút, tách đơn theo shop,
 * xóa dòng đã đặt khỏi giỏ. Lỗi: 409 GNE-INV-4090 (hết hàng — details.out_of_stock_cart_item_ids),
 * 404 GNE-CAT-4042 (không còn bán — details.unavailable_cart_item_ids), GNE-ORD-4093 (shop nghỉ), 422 GNE-VCH-4221 (voucher hết hiệu lực — details.voucher_id), 409 GNE-INV-4091 (hết suất
 * Flash Sale), 422 GNE-PRO-4222 / 4225 (Điểm), 422 GNE-PAY-4221 (dưới mức tối thiểu của phương thức), 503 GNE-SYS-5030 (thử lại cùng key).
 * `quote` chỉ dùng khi chạy mock (xem CheckoutQuote).
 */
export async function createCheckout(
  input: PlaceOrderInput,
  idempotencyKey: string,
  quote: CheckoutQuote,
): Promise<CheckoutSession> {
  if (USE_MOCK) {
    await mockDelay(700);
    if (!input.cartItemIds.length) mockFail('GNE-VAL-4220');
    if (!keepMethod(input.paymentMethod, paymentOptions(quote.summary.grandTotal, 0)))
      mockFail('GNE-PAY-4221');
    // Cùng key → trả lại phiên cũ, không tạo đơn trùng
    const again = placedStore.get().sessions.find((s) => s.idempotency_key === idempotencyKey);
    if (again) return toCheckoutSession(sessionDto(again, true));
    return toCheckoutSession(sessionDto(mockPlace(input, quote, new Date(), idempotencyKey), true));
  }
  return live(
    toCheckoutSession(
      await api.post<CheckoutSessionDto>(
        '/me/checkout-sessions',
        toPlaceOrderDto(input, DISCOUNTS_ENABLED, SERVER_DISCOUNTS),
        {
          idempotencyKey,
        },
      ),
    ),
  );
}

/** GET /me/checkout-sessions/{id} — kết quả đặt hàng / trạng thái thanh toán (trang kết quả, poll VietQR). */
export async function getCheckoutSession(id: number): Promise<CheckoutSession> {
  if (USE_MOCK) {
    await mockDelay(150);
    let s = placedStore.get().sessions.find((x) => x.id === id);
    if (!s) mockFail('GNE-ORD-4041');
    // Mô phỏng SePay báo đã nhận tiền chuyển khoản sau ~12 giây (thật: webhook SePay → server)
    if (
      s.payment_method === 'VIETQR' &&
      s.status === 'PAYMENT_PENDING' &&
      Date.now() - Date.parse(s.updated_at ?? s.created_at) > MOCK_SEPAY_MS
    )
      s = mockSettle(id, true) ?? s;
    return toCheckoutSession(sessionDto(s, s.status === 'PAYMENT_PENDING'));
  }
  return live(toCheckoutSession(await api.get<CheckoutSessionDto>(`/me/checkout-sessions/${id}`)));
}

/**
 * POST /me/checkout-sessions/{id}/payments — thanh toán lại / đổi phương thức (trả lại cả phiên như 6.11). Lỗi: 404
 * GNE-PAY-4041, 409 GNE-PAY-4094 (phiên không còn chờ), 409 GNE-INV-4093 (hết 15 phút giữ hàng), 422 GNE-PAY-4221.
 */
export async function retryPayment(
  id: number,
  method: PaymentMethod,
  idempotencyKey: string,
): Promise<CheckoutSession> {
  if (USE_MOCK || !PAYMENT_LIVE) {
    await mockDelay(400);
    const s = mockRepay(id, method);
    if (!s) mockFail('GNE-ORD-4041');
    if (Date.parse(s.reservation_expires_at) < Date.now()) mockFail('GNE-INV-4093');
    if (!keepMethod(method, paymentOptions(s.summary.grand_total, 0))) mockFail('GNE-PAY-4221');
    return toCheckoutSession(sessionDto(s, true));
  }
  const r = await api.post<CheckoutSessionDto & { payment?: PaymentDto }>(
    `/me/checkout-sessions/${id}/payments`,
    { payment_method: method, return_url: `${window.location.origin}/checkout/result` },
    { idempotencyKey },
  );
  // Bản cũ của spec chỉ trả `{ payment }` → đọc lại phiên
  if (r.id == null && r.payment)
    return { ...(await getCheckoutSession(id)), payment: toPayment(r.payment) };
  return toCheckoutSession(r);
}

/**
 * Chỉ máy dev (backend `PAYMENT_MODE=stub`): giả lập SePay báo "đã nhận chuyển khoản" — đi qua đúng webhook thật
 * (`POST /dev/payments/sepay/transfers`, plan C3 D3). Môi trường thật không có endpoint này (404).
 */
export const DEV_SIMULATOR = PAYMENT_LIVE && import.meta.env.DEV;

export async function simulateBankTransfer(content: string, amount: number): Promise<void> {
  await api.post('/dev/payments/sepay/transfers', { content, amount, transfer_type: 'in' });
}

/**
 * Chỉ mock: cổng VNPay / SePay giả lập báo kết quả (thật do cổng gọi IPN về server — client không
 * tự đổi trạng thái).
 */
export async function settleMockPayment(id: number, ok: boolean): Promise<void> {
  if (!USE_MOCK) return;
  await mockDelay(300);
  mockSettle(id, ok);
}
