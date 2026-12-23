// Khối "Shop có mức riêng" ở /admin/commission (API 11.8; plan 2026-12-23 rà soát F05): xem shop đang có thỏa thuận,
// tìm shop để đặt mức mới, bỏ mức riêng. Luôn phải ghi lý do; chỉ áp dụng cho đơn đặt sau đó.
import { useState } from 'react';
import { errorMessage } from '@/shared/api/errors';
import { useDebouncedValue } from '@/shared/hooks/useDebouncedValue';
import { useT } from '@/shared/hooks/useT';
import { formatNumber } from '@/shared/lib/format';
import { Badge, Button, Input, Modal, Skeleton, Textarea, toast } from '@/shared/ui';
import { useChangeShopCommission, useShopCommissions } from '../application/useShopCommissions';
import {
  MAX_REASON,
  MAX_SHOP_RATE,
  parseShopRate,
  shopQuery,
  type ShopCommission,
} from '../domain/shop-commission.rules';

interface Target {
  shop: ShopCommission;
  mode: 'set' | 'clear';
}

export function ShopCommissionSection() {
  const { t, locale } = useT();
  const [text, setText] = useState('');
  const [page, setPage] = useState(1);
  const [target, setTarget] = useState<Target | null>(null);
  const q = shopQuery(useDebouncedValue(text, 250));
  const list = useShopCommissions(q, page);
  const pct = (n: number) => `${formatNumber(n, { locale })}%`;
  return (
    <section
      className="bg-surface-card rounded-lg shadow-sm overflow-hidden mt-4"
      aria-labelledby="cm-shop"
    >
      <div className="px-5 py-3.5 border-0 border-b border-solid border-line-subtle flex flex-wrap items-end gap-x-4 gap-y-2.5">
        <div className="flex-1 min-w-[220px]">
          <h2 id="cm-shop" className="m-0 mb-1 text-base font-bold text-strong">
            {t('admin-finance.shop_commission.title')}
          </h2>
          <p className="m-0 text-sm text-muted">{t('admin-finance.shop_commission.desc')}</p>
        </div>
        <Input
          type="search"
          wrapperClassName="w-[260px] max-sm:w-full"
          aria-label={t('admin-finance.shop_commission.search')}
          placeholder={t('admin-finance.shop_commission.search')}
          iconLeft="search"
          value={text}
          onChange={(e) => {
            setText(e.target.value);
            setPage(1);
          }}
        />
      </div>
      {list.isPending ? (
        <Skeleton lines={3} className="p-5" />
      ) : list.isError ? (
        <p className="m-0 p-5 text-sm text-red-600" role="alert">
          {errorMessage(list.error, t)}
        </p>
      ) : list.data.items.length === 0 ? (
        <p className="m-0 p-5 text-sm text-muted">
          {t(`admin-finance.shop_commission.${q ? 'not_found' : 'empty'}`)}
        </p>
      ) : (
        <ul className="list-none m-0 p-0">
          {list.data.items.map((s) => (
            <li
              key={s.shopId}
              className="flex flex-wrap items-center gap-x-3.5 gap-y-2 px-5 py-3 border-0 border-b border-solid border-line-subtle"
            >
              <span className="flex-1 min-w-[160px] text-base text-body break-words">
                {s.shopName}
              </span>
              {s.rate === null ? (
                <span className="text-sm text-muted">
                  {t('admin-finance.shop_commission.by_category')}
                </span>
              ) : (
                <Badge variant={s.rate > MAX_SHOP_RATE ? 'warning' : 'primary'}>
                  {pct(s.rate)}
                </Badge>
              )}
              <span className="flex gap-2">
                <Button
                  size="sm"
                  variant="secondary"
                  aria-label={t('admin-finance.shop_commission.set_for', { name: s.shopName })}
                  onClick={() => setTarget({ shop: s, mode: 'set' })}
                >
                  {t(`admin-finance.shop_commission.${s.rate === null ? 'set' : 'edit'}`)}
                </Button>
                {s.rate !== null && (
                  <Button
                    size="sm"
                    variant="ghost"
                    aria-label={t('admin-finance.shop_commission.clear_for', { name: s.shopName })}
                    onClick={() => setTarget({ shop: s, mode: 'clear' })}
                  >
                    {t('admin-finance.shop_commission.clear')}
                  </Button>
                )}
              </span>
            </li>
          ))}
        </ul>
      )}
      {(list.data?.totalPages ?? 1) > 1 && (
        <div className="p-4 flex items-center justify-end gap-3 text-sm text-muted">
          <Button size="sm" variant="ghost" disabled={page <= 1} onClick={() => setPage(page - 1)}>
            {t('admin-finance.shop_commission.prev')}
          </Button>
          <span>
            {page} / {list.data?.totalPages}
          </span>
          <Button
            size="sm"
            variant="ghost"
            disabled={page >= (list.data?.totalPages ?? 1)}
            onClick={() => setPage(page + 1)}
          >
            {t('admin-finance.shop_commission.next')}
          </Button>
        </div>
      )}
      {target && (
        <ShopCommissionModal
          key={`${target.shop.shopId}-${target.mode}`}
          target={target}
          onClose={() => setTarget(null)}
        />
      )}
    </section>
  );
}

function ShopCommissionModal({ target, onClose }: { target: Target; onClose: () => void }) {
  const { t, locale } = useT();
  const change = useChangeShopCommission();
  const { shop, mode } = target;
  const [raw, setRaw] = useState(shop.rate === null ? '' : formatNumber(shop.rate, { locale }));
  const [reason, setReason] = useState('');
  const rate = parseShopRate(raw);
  const bad = raw.trim() !== '' && rate === null;
  const ready = reason.trim() !== '' && (mode === 'clear' || rate !== null);
  const submit = () =>
    change.mutate(
      { shopId: shop.shopId, rate: mode === 'clear' ? null : rate, reason: reason.trim() },
      {
        onSuccess: () => {
          toast.success(t('admin-finance.shop_commission.saved', { name: shop.shopName }));
          onClose();
        },
        onError: (e) => toast.error(errorMessage(e, t)),
      },
    );
  return (
    <Modal
      open
      onClose={onClose}
      title={t(`admin-finance.shop_commission.${mode}_title`, { name: shop.shopName })}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            {t('common.action.cancel')}
          </Button>
          <Button disabled={!ready} loading={change.isPending} onClick={submit}>
            {t(`admin-finance.shop_commission.${mode === 'clear' ? 'clear' : 'save'}`)}
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <p className="m-0 text-sm text-body">{t(`admin-finance.shop_commission.${mode}_note`)}</p>
        {mode === 'set' && (
          <Input
            label={t('admin-finance.shop_commission.rate')}
            inputMode="decimal"
            iconRight="percent"
            value={raw}
            invalid={bad}
            error={bad ? t('admin-finance.shop_commission.rate_err') : undefined}
            onChange={(e) => setRaw(e.target.value.replace(/[^\d.,]/g, ''))}
          />
        )}
        <Textarea
          label={t('admin-finance.shop_commission.reason')}
          required
          maxLength={MAX_REASON}
          rows={3}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
        />
      </div>
    </Modal>
  );
}
