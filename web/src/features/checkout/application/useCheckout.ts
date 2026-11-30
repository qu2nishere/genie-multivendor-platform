// Đặt hàng & theo dõi phiên thanh toán (plan G10.17, G10.24–G10.29).
import { useEffect } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { realtimeEnabled, subscribe } from '@/shared/realtime/realtimeHub';
import {
  checkoutIdempotencyKey,
  clearCheckoutIdempotencyKey,
  newIdempotencyKey,
} from '@/shared/api/idempotency';
import type { CheckoutQuote, PaymentMethod, PlaceOrderInput } from '../domain/checkout.types';
import {
  DEV_SIMULATOR,
  HOLD_TIMER_BEFORE_ORDER,
  MOCK_VNPAY_URL,
  PAYMENT_LIVE,
  createCheckout,
  getCheckoutSession,
  retryPayment,
  settleMockPayment,
  simulateBankTransfer,
} from '../infrastructure/checkout.api';
import { clearDraft } from '../infrastructure/draft.storage';

/**
 * Đặt hàng: dùng lại Idempotency-Key của lần đặt dở (bấm lại / tải lại không tạo đơn trùng); thành
 * công thì xóa key và nháp checkout.
 */
export function usePlaceOrder() {
  return useMutation({
    mutationFn: ({ input, quote }: { input: PlaceOrderInput; quote: CheckoutQuote }) =>
      createCheckout(input, checkoutIdempotencyKey(), quote),
    onSuccess: () => {
      clearCheckoutIdempotencyKey();
      clearDraft();
    },
  });
}

/** Kênh realtime báo trạng thái thanh toán của người mua (API 13; plan C3 D17). */
export const PAYMENTS_QUEUE = '/user/queue/payments';

/**
 * Phiên thanh toán; `poll` = hỏi lại mỗi 3 giây khi còn chờ (VietQR chờ SePay báo nhận tiền) + nghe
 * `/user/queue/payments` để chuyển trang ngay khi server báo (vẫn hỏi lại phòng mất kết nối). Lượt trả tiền đã thất
 * bại → thôi hỏi (khách chọn thanh toán lại).
 */
export function useCheckoutSession(id: number | null, poll = false) {
  const qc = useQueryClient();
  useEffect(() => {
    if (!poll || id == null || !PAYMENT_LIVE || !realtimeEnabled()) return;
    return subscribe(PAYMENTS_QUEUE, (body) => {
      const sid = (body as { checkout_session_id?: number } | null)?.checkout_session_id;
      if (sid === id) void qc.invalidateQueries({ queryKey: ['checkout', 'session', id] });
    });
  }, [poll, id, qc]);
  return useQuery({
    queryKey: ['checkout', 'session', id],
    queryFn: () => getCheckoutSession(id ?? 0),
    enabled: id != null,
    refetchInterval: (q) =>
      poll && q.state.data?.status === 'PAYMENT_PENDING' && q.state.data.paymentStatus !== 'FAILED'
        ? 3000
        : false,
  });
}

export function useRetryPayment() {
  return useMutation({
    mutationFn: ({ id, method }: { id: number; method: PaymentMethod }) =>
      retryPayment(id, method, newIdempotencyKey()),
  });
}

/** Chỉ mock: cổng giả lập báo kết quả thanh toán. */
export function useSettleMockPayment() {
  return useMutation({
    mutationFn: ({ id, ok }: { id: number; ok: boolean }) => settleMockPayment(id, ok),
  });
}

/** Chỉ máy dev + backend stub: giả lập SePay báo đã nhận chuyển khoản (đi qua webhook thật). */
export function useSimulateTransfer() {
  return useMutation({
    mutationFn: ({ content, amount }: { content: string; amount: number }) =>
      simulateBankTransfer(content, amount),
  });
}

export { DEV_SIMULATOR };

/** URL cổng VNPAY giả lập của mock (UI mở cổng mô phỏng thay vì chuyển trang). */
export { MOCK_VNPAY_URL };

export { HOLD_TIMER_BEFORE_ORDER };
