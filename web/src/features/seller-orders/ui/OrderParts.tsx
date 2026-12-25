// Phần dùng chung của màn Đơn hàng / Trả hàng (prototype Fulfillment.jsx): thanh tab (tab "Trả hàng" là
// route /seller/returns), mốc thời gian tương đối, dòng khóa–giá trị.
import { useEffect, useRef, type ReactNode } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { withPage } from '@/shared/lib/pageParams';
import { Tabs } from '@/shared/ui';
import { sellerNow } from '../application/useSellerOrders';
import { cancelLine, whenLabel } from '../domain/order.rules';
import type { OrderTab, SellerOrder } from '../domain/order.types';

export type TabId = OrderTab | 'RETURN';
const TABS: TabId[] = [
  'ALL',
  'NEW',
  'TO_PREPARE',
  'DELIVERING',
  'DELIVERED',
  'RETURNS',
  'RETURN',
  'CANCELLED',
];

export function OrderTabs({
  value,
  counts,
}: {
  value: TabId;
  counts?: Partial<Record<OrderTab, number>>;
}) {
  const { t } = useT();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  // Đổi tab giữ từ khóa và khoảng ngày; đi từ / tới màn Trả hàng thì bắt đầu lại
  const orderUrl = (tab: OrderTab) => {
    const p = withPage(value === 'RETURN' ? new URLSearchParams() : params, 1);
    p.delete('tab');
    if (tab !== 'ALL') p.set('tab', tab);
    return p.size ? `/orders?${p.toString()}` : '/orders';
  };
  const box = useRef<HTMLDivElement>(null);
  // Màn hẹp: dải tab cuộn ngang — đưa tab đang chọn vào khung nhìn
  useEffect(() => {
    const el = box.current?.querySelector<HTMLElement>('[aria-selected="true"]');
    const bar = el?.parentElement;
    if (el && bar && bar.scrollWidth > bar.clientWidth)
      bar.scrollLeft = el.offsetLeft - (bar.clientWidth - el.offsetWidth) / 2;
  }, [value]);
  return (
    <div ref={box}>
      <Tabs<TabId>
        aria-label={t('seller-orders.tabs.label')}
        value={value}
        onChange={(id) => navigate(id === 'RETURN' ? '/returns' : orderUrl(id))}
        items={TABS.map((id) => ({
          id,
          label: t(`seller-orders.tabs.${id}`),
          badge: (id === 'NEW' || id === 'TO_PREPARE') && counts?.[id] ? counts[id] : undefined,
        }))}
      />
    </div>
  );
}

export function When({ iso }: { iso: string }) {
  const { t } = useT();
  const w = whenLabel(iso, sellerNow());
  if (w.kind === 'today') return <>{t('seller-orders.when.today', { time: w.time })}</>;
  if (w.kind === 'yesterday') return <>{t('seller-orders.when.yesterday')}</>;
  if (w.kind === 'days') return <>{t('seller-orders.when.days', { count: w.days })}</>;
  return <>{`${iso.slice(8, 10)}/${iso.slice(5, 7)}/${iso.slice(0, 4)}`}</>;
}

export function Row({ k, v, strong }: { k: ReactNode; v: ReactNode; strong?: boolean }) {
  return (
    <div className="flex justify-between gap-3 py-1 text-sm">
      <span className="text-muted">{k}</span>
      <span
        className={cn(
          'tabular-nums text-right',
          strong ? 'text-price font-bold' : 'text-body font-medium',
        )}
      >
        {v}
      </span>
    </div>
  );
}

export const labelCls = 'block font-semibold text-sm text-strong mb-1.5';

/** Mã SKU ở dòng phụ dưới tên hàng — để tìm đúng món trong kho. */
export function SkuLine({ sku }: { sku: string }) {
  return <span className="block font-mono text-[11px] text-subtle break-all">SKU {sku}</span>;
}

/** Vì sao đơn bị hủy: khách hủy, shop từ chối hay tự hủy vì trễ bàn giao. */
export function CancelText({ cancel }: { cancel: NonNullable<SellerOrder['cancel']> }) {
  const { t } = useT();
  const c = cancelLine(cancel);
  const reason = [c.reasonKey && t(c.reasonKey), c.note].filter(Boolean).join(': ');
  return <>{t(c.key, { reason })}</>;
}
