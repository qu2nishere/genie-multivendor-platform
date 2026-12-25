// Đơn mua (TanStack Query) — danh sách theo tab (cursor, "Xem thêm"), chi tiết, hủy đơn / hủy nhóm, đã nhận hàng
// (API_SPEC 6.13, 7.1–7.4; plan 2026-11-30 C5 mục 4.2).
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ApiError } from '@/shared/api/errors';
import type { CancelReason, OrderSummary, StatusGroup } from '../domain/order.types';
import {
  cancelOrder,
  cancelSession,
  confirmReceipt,
  getOrder,
  listOrders,
  refundReturned,
} from '../infrastructure/order.api';

export const ORDERS_KEY = ['me', 'orders'] as const;

export function useOrders(group?: StatusGroup) {
  const q = useInfiniteQuery({
    queryKey: [...ORDERS_KEY, 'list', group ?? 'ALL'],
    queryFn: ({ pageParam }) => listOrders(group, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
    placeholderData: (prev) => prev,
  });
  const pages = q.data?.pages ?? [];
  return {
    ...q,
    items: pages.flatMap((p) => p.items),
    /** Số đơn theo tab — server đếm trên toàn bộ đơn (7.1 summary.counts). */
    counts: pages[0]?.counts ?? null,
  };
}

export function useOrder(id: number) {
  return useQuery({ queryKey: [...ORDERS_KEY, 'detail', id], queryFn: () => getOrder(id) });
}

/** Đơn online chưa thanh toán chỉ hủy theo phiên (plan C5 Q8). */
const bySession = (orders: OrderSummary[]): number | null => {
  const first = orders[0];
  if (!first || first.sessionId == null) return null;
  const unpaidOnline = orders.every(
    (o) =>
      o.status === 'PENDING_PAYMENT' &&
      o.paymentMethod !== 'COD' &&
      o.sessionId === first.sessionId,
  );
  return unpaidOnline ? first.sessionId : null;
};

const hintOf = (e: unknown): string | null => {
  if (!(e instanceof ApiError)) return null;
  const hint = (e.details as { hint?: unknown } | undefined)?.hint;
  return typeof hint === 'string' ? hint : null;
};

export function useCancelOrders() {
  const qc = useQueryClient();
  return useMutation({
    /**
     * Một đơn hoặc cả nhóm: đơn online chưa trả → hủy phiên (6.13) một lần; còn lại hủy từng đơn (7.3). Server báo
     * CANCEL_SESSION (đơn thuộc nhóm nhiều đơn) → tự chuyển sang hủy phiên.
     */
    mutationFn: async ({
      orders,
      reason,
      note,
    }: {
      orders: OrderSummary[];
      reason: CancelReason;
      note: string | null;
    }) => {
      const session = bySession(orders);
      if (session != null) {
        const ids = await cancelSession(session, reason, note);
        return { refund: false, count: ids.length };
      }
      let refund = false;
      let count = 0;
      for (const o of orders) {
        try {
          const r = await cancelOrder(o.id, reason, note);
          refund = r.refundInitiated || refund;
          count += r.cancelledIds.length;
        } catch (e) {
          if (hintOf(e) === 'CANCEL_SESSION' && o.sessionId != null) {
            count += (await cancelSession(o.sessionId, reason, note)).length;
          } else {
            throw e;
          }
        }
      }
      return { refund, count };
    },
    onSettled: () => qc.invalidateQueries({ queryKey: ORDERS_KEY }),
  });
}

export function useConfirmReceipt() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: confirmReceipt,
    onSuccess: () => qc.invalidateQueries({ queryKey: ORDERS_KEY }),
  });
}

export function useRefundReturned() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: refundReturned,
    onSuccess: () => qc.invalidateQueries({ queryKey: ORDERS_KEY }),
  });
}

export { hintOf as cancelHintOf };
