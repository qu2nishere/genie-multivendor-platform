// Đơn hàng của shop (TanStack Query).
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { usePagedQuery } from '@/shared/hooks/usePagedQuery';
import { dateRangeSpec, spanOf } from '@/shared/lib/dateRange';
import { todayVN } from '@/shared/lib/vnDate';
import type { OrderListQuery, OrderTab } from '../domain/order.types';
import { listSellerOrders, sellerNow } from '../infrastructure/order.api';

export const SELLER_ORDERS_KEY = ['seller', 'orders'] as const;

export const useSellerOrders = (q: OrderListQuery = {}, enabled = true) =>
  useQuery({
    queryKey: [...SELLER_ORDERS_KEY, q],
    queryFn: () => listSellerOrders(q),
    enabled,
    placeholderData: keepPreviousData,
  });

export const ORDER_TABS: OrderTab[] = [
  'ALL',
  'NEW',
  'TO_PREPARE',
  'DELIVERING',
  'DELIVERED',
  'RETURNS',
  'CANCELLED',
];

export const sellerToday = () => todayVN(new Date(sellerNow()));

/** Màn Đơn hàng: tab, từ khóa, khoảng ngày đặt, sắp xếp và trang đều nằm trên URL. */
export const useSellerOrderList = () =>
  usePagedQuery({
    queryKey: [...SELLER_ORDERS_KEY, 'list'],
    queryFn: ({ page, size, filters: { tab, q, sort, ...range } }) =>
      listSellerOrders({ tab, q, sort, page, size, ...spanOf(range, sellerToday()) }),
    filters: { ...dateRangeSpec, tab: ORDER_TABS, q: null, sort: ['NEWEST', 'OLDEST'] },
    size: 10,
  });

export { sellerNow };
