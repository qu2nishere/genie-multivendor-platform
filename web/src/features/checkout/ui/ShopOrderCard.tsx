// Một đơn con theo shop ở trang Thanh toán (prototype Checkout.jsx "sub-orders") — plan G10.18–G10.19:
// dòng hàng (dòng hết hàng: gạch, nhãn, Bỏ món / sửa số lượng ở giỏ), voucher shop, lời nhắn,
// voucher sàn phân bổ, phí ship + freeship, tổng đơn. Màn hẹp gập còn 1 dòng + "Xem thêm".
import { useState } from 'react';
import type { CartGroup, CartLine } from '@/features/cart';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { formatVND } from '@/shared/lib/format';
import { Badge, Icon, Seal, StatusBadge } from '@/shared/ui';
import { NOTE_MAX } from '../domain/checkout.types';
import type { CarrierOption } from '../domain/discount.types';

const CARRIER_LABELS: Record<string, string> = {
  GHN: 'Giao Hàng Nhanh (GHN)',
  GHTK: 'Giao Hàng Tiết Kiệm (GHTK)',
  VIETTEL_POST: 'Viettel Post',
  JNT_EXPRESS: 'J&T Express',
  GENIE_EXPRESS: 'Genie Express',
};

export interface ShopOrderCardProps {
  group: CartGroup;
  index: number;
  count: number;
  /** Khóa dòng bị loại khi đặt: vừa hết hàng (GNE-INV-4090) hoặc không còn bán (GNE-CAT-4042). */
  dead: ReadonlySet<string>;
  /** Id dòng giỏ không còn bán — đổi câu giải thích so với hết hàng. */
  closed?: ReadonlySet<number>;
  perLine: Record<string, number>;
  shopCut: number;
  shipCut: number;
  shipFee: number;
  freeByShop: boolean;
  /** Tiền hàng còn thiếu để shop miễn ship; 0 = không gợi ý. */
  freeShipGap?: number;
  /** Phí ship tạm tính (bảng dự phòng — API 6.8 `is_estimated_fee`). */
  estimatedShip?: boolean;
  /** Danh sách đơn vị vận chuyển khả dụng cho shop này để khách so sánh & chọn. */
  carriers?: CarrierOption[];
  selectedCarrier?: string | null;
  onSelectCarrier?: (carrier: string) => void;
  /** Hiện nút "Chọn Voucher của Shop" (ẩn khi chưa có voucher thật — plan C2 D2). */
  vouchersOn?: boolean;
  /** Thành tiền dòng do server tính (đã gồm 1 đơn vị giá Flash Sale) — `null` khi bộ tính chạy ở client. */
  lineTotals?: Record<string, number> | null;
  /** Giá Flash Sale (1 đơn vị) theo `line.key` (plan C6 X09.01). */
  flashPrices?: Record<string, number>;
  note: string;
  onNote: (v: string) => void;
  onShopVoucher: () => void;
  onDrop: (l: CartLine) => void;
}

export function ShopOrderCard({
  group,
  index,
  count,
  dead,
  closed,
  perLine,
  shopCut,
  shipCut,
  shipFee,
  freeByShop,
  freeShipGap = 0,
  estimatedShip = false,
  carriers = [],
  selectedCarrier = null,
  onSelectCarrier,
  vouchersOn = true,
  lineTotals = null,
  flashPrices = {},
  note,
  onNote,
  onShopVoucher,
  onDrop,
}: ShopOrderCardProps) {
  const { t, locale } = useT();
  const vnd = (n: number) => formatVND(n, { locale });
  const [open, setOpen] = useState(false);
  const live = group.lines.filter((l) => !dead.has(l.key));
  const sub = live.reduce((n, l) => n + (lineTotals?.[l.key] ?? l.price * l.qty), 0);
  const platformCut = live.reduce((n, l) => n + (perLine[l.key] ?? 0), 0);
  const fee = live.length ? shipFee : 0;
  const total = Math.max(0, sub + fee - shopCut - shipCut - platformCut);
  const activeCarrier =
    selectedCarrier ?? carriers.find((c) => c.selected)?.carrier ?? carriers[0]?.carrier ?? null;
  const minFee = carriers.length > 1 ? Math.min(...carriers.map((c) => c.fee)) : null;
  const maxFee = carriers.length > 1 ? Math.max(...carriers.map((c) => c.fee)) : null;
  const hasFeeDiff = minFee !== null && maxFee !== null && minFee < maxFee;
  const minDays = carriers.length > 1 ? Math.min(...carriers.map((c) => c.estimatedDays)) : null;
  const maxDays = carriers.length > 1 ? Math.max(...carriers.map((c) => c.estimatedDays)) : null;
  const hasDayDiff = minDays !== null && maxDays !== null && minDays < maxDays;

  return (
    <section
      className="bg-surface-card rounded-lg px-[18px] py-4 mb-3.5 shadow-sm"
      aria-label={group.shop.name}
    >
      <div className="flex items-center gap-2.5 pb-3 mb-1 border-0 border-b border-solid border-line-subtle">
        <Seal id={group.shop.id} name={group.shop.name} size={28} />
        <span className="font-bold text-base text-strong">{group.shop.name}</span>
        {group.shop.authentic && <Badge variant="primary">{t('common.authentic')}</Badge>}
        <span className="ml-auto inline-flex items-center gap-1.5">
          <span className="text-xs text-muted">{t('checkout.order.separate')}</span>
          <span className="font-semibold text-xs text-body bg-gray-100 px-[7px] py-0.5 rounded-sm">
            {t('checkout.order.index', { n: index, count })}
          </span>
        </span>
      </div>

      <ul className="tr-lines list-none m-0 p-0" data-open={open ? 1 : 0}>
        {group.lines.map((l) => {
          const gone = dead.has(l.key);
          return (
            <li
              key={l.key}
              className={cn(
                'flex gap-3 py-3 border-0 border-b border-solid border-line-subtle',
                gone && 'opacity-70',
              )}
            >
              <img
                src={l.image}
                alt=""
                width={56}
                height={56}
                loading="lazy"
                className={cn('w-14 h-14 rounded-md object-cover flex-none', gone && 'grayscale')}
              />
              <div className="flex-1 min-w-0">
                <p className="m-0 text-sm text-body line-clamp-1">{l.title}</p>
                <p className="m-0 mt-[3px] text-xs text-muted">
                  {t('cart.line.variant', { variant: l.variantLabel })}
                </p>
                {!gone && flashPrices[l.key] != null && (
                  <span className="inline-flex items-center gap-1 mt-1 px-1.5 py-px rounded-sm bg-flash-50 text-flash-600 text-[11px] font-semibold">
                    <Icon name="zap" size={11} />
                    {t('checkout.order.flash', { price: vnd(flashPrices[l.key]) })}
                  </span>
                )}
                {gone && (
                  <div className="mt-1.5 flex items-center gap-2 flex-wrap">
                    <StatusBadge
                      status="ERROR"
                      label={t(
                        closed?.has(l.id)
                          ? 'cart.line.unavailable.PRODUCT_UNAVAILABLE'
                          : 'common.state.out_of_stock',
                      )}
                      dot={false}
                    />
                    <span className="text-xs text-red-600">
                      {t(closed?.has(l.id) ? 'checkout.order.not_sold' : 'checkout.order.oos')}
                    </span>
                    <button
                      type="button"
                      onClick={() => onDrop(l)}
                      className="border-0 bg-transparent p-0 text-xs font-semibold text-link cursor-pointer hover:underline"
                    >
                      {t('checkout.order.drop')}
                    </button>
                    <a href="/cart" className="text-xs font-semibold text-link">
                      {t('checkout.order.edit_qty')}
                    </a>
                  </div>
                )}
              </div>
              <div className="text-right flex-none">
                <div
                  className={cn(
                    'font-semibold text-sm tabular-nums',
                    gone ? 'text-disabled line-through' : 'text-body',
                  )}
                >
                  {vnd(l.price)}
                </div>
                <div className="text-xs text-muted">x{l.qty}</div>
                {!gone && (perLine[l.key] ?? 0) > 0 && (
                  <div className="text-xs text-mint-600 mt-0.5 tabular-nums">
                    −{vnd(perLine[l.key])}
                  </div>
                )}
              </div>
            </li>
          );
        })}
      </ul>
      {group.lines.length > 1 && !open && (
        <button type="button" className="tr-lines__more min-h-11" onClick={() => setOpen(true)}>
          {t('checkout.order.more', { count: group.lines.length - 1 })}
          <Icon name="chevron-down" size={15} />
        </button>
      )}

      <div className="grid grid-cols-2 gap-2.5 py-3 border-0 border-b border-solid border-line-subtle max-sm:grid-cols-1">
        {vouchersOn && (
          <button
            type="button"
            onClick={onShopVoucher}
            className="flex items-center gap-2 bg-gray-25 rounded-md px-3 py-[9px] text-sm text-body cursor-pointer border-0 text-left min-h-11"
          >
            <Icon name="ticket" size={15} className="text-flash-500" />
            <span>
              {shopCut
                ? t('checkout.order.shop_voucher_on', { amount: vnd(shopCut) })
                : t('checkout.order.shop_voucher')}
            </span>
            <Icon name="chevron-right" size={14} className="ml-auto text-subtle" />
          </button>
        )}
        <label className="flex items-center gap-2 bg-gray-25 rounded-md px-3 py-[9px] cursor-text min-h-11">
          <Icon name="message-square" size={15} className="text-muted" />
          <input
            value={note}
            maxLength={NOTE_MAX}
            onChange={(e) => onNote(e.target.value)}
            placeholder={t('checkout.order.note')}
            aria-label={t('checkout.order.note_label', { shop: group.shop.name })}
            className="border-0 outline-none text-sm flex-1 min-w-0 bg-transparent"
          />
        </label>
      </div>

      {platformCut > 0 && (
        <div className="flex justify-between items-center pt-3 text-sm text-body">
          <span className="flex items-center gap-1.5">
            <Icon name="ticket" size={14} className="text-blue-600" />
            {t('checkout.order.platform_cut')}
          </span>
          <span className="text-blue-600 font-semibold tabular-nums">−{vnd(platformCut)}</span>
        </div>
      )}
      {carriers.length > 0 && live.length > 0 && (
        <div className="py-3 border-0 border-b border-solid border-line-subtle">
          <div className="flex items-center gap-2 mb-2 text-xs font-semibold uppercase tracking-[0.04em] text-muted">
            <Icon name="truck" size={14} className="text-mint-600" />
            <span>{t('checkout.order.carrier_title')}</span>
          </div>
          <div
            role="radiogroup"
            aria-label={t('checkout.order.carrier_label', { shop: group.shop.name })}
            className="grid grid-cols-1 gap-2"
          >
            {carriers.map((c) => {
              const checked = c.carrier === activeCarrier;
              const isCheapest = hasFeeDiff && c.fee === minFee;
              const isFastest = hasDayDiff && c.estimatedDays === minDays && !isCheapest;
              const label = CARRIER_LABELS[c.carrier] ?? c.carrier;
              return (
                <button
                  key={c.carrier}
                  type="button"
                  role="radio"
                  aria-checked={checked}
                  onClick={() => onSelectCarrier?.(c.carrier)}
                  className={cn(
                    'flex items-center gap-3 px-3 py-2.5 rounded-md border-[1.5px] border-solid text-left cursor-pointer transition-colors',
                    checked
                      ? 'border-primary bg-primary-tint/60'
                      : 'border-line-subtle bg-surface-card hover:border-line-strong',
                  )}
                >
                  <span
                    aria-hidden="true"
                    className={cn(
                      'w-4 h-4 rounded-full border-2 border-solid grid place-items-center flex-none',
                      checked ? 'border-primary' : 'border-line-strong',
                    )}
                  >
                    {checked && <span className="w-2 h-2 rounded-full bg-primary" />}
                  </span>
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-1.5 flex-wrap">
                      <span className="text-sm font-semibold text-strong">{label}</span>
                      {isCheapest && (
                        <Badge variant="mint">{t('checkout.order.carrier_cheapest')}</Badge>
                      )}
                      {isFastest && (
                        <Badge variant="primary">{t('checkout.order.carrier_fastest')}</Badge>
                      )}
                    </div>
                    <div className="text-xs text-muted mt-0.5">
                      {t('checkout.order.carrier_eta', { count: c.estimatedDays })}
                      {c.estimated && !(c.fee === 0 && freeByShop) && (
                        <span> · {t('checkout.order.ship_estimated')}</span>
                      )}
                    </div>
                  </div>
                  <div className="text-right flex-none tabular-nums">
                    {c.fee === 0 && freeByShop ? (
                      <div className="flex flex-col items-end">
                        <span className="text-sm font-semibold text-mint-600">
                          {t('cart.group.ship_free')}
                        </span>
                        {c.baseFee > 0 && (
                          <span className="text-[11px] text-subtle line-through">
                            {vnd(c.baseFee)}
                          </span>
                        )}
                      </div>
                    ) : (
                      <span className="text-sm font-semibold text-strong">{vnd(c.fee)}</span>
                    )}
                  </div>
                </button>
              );
            })}
          </div>
        </div>
      )}

      <div className="flex items-center gap-2.5 pt-3 flex-wrap">
        <Icon name="truck" size={16} className="text-mint-600" />
        <span className="text-sm text-body">
          {(activeCarrier && CARRIER_LABELS[activeCarrier]) || t('checkout.order.ship')} ·{' '}
          {fee === 0 && freeByShop ? t('cart.group.ship_free') : vnd(fee)}
          {estimatedShip && !(fee === 0 && freeByShop) && carriers.length === 0 && (
            <span className="text-muted ml-1.5">({t('checkout.order.ship_estimated')})</span>
          )}
          {shipCut > 0 && (
            <span className="text-mint-600 ml-1.5">
              ({t('checkout.order.freeship', { amount: vnd(shipCut) })})
            </span>
          )}
          {freeShipGap > 0 && live.length > 0 && (
            <span className="block text-xs text-muted mt-0.5">
              {t('checkout.order.free_ship_gap', { amount: vnd(freeShipGap) })}
            </span>
          )}
        </span>
        <span className="ml-auto text-sm text-muted">
          {t('checkout.order.total', { count: live.length })}{' '}
          <b className="text-price text-base tabular-nums">{vnd(total)}</b>
        </span>
      </div>
    </section>
  );
}

/** Tổng của một đơn con — cùng công thức với thẻ (dùng dựng bảng giá khi đặt hàng). */
export function orderTotal(
  lines: CartLine[],
  perLine: Record<string, number>,
  fee: number,
  shopCut: number,
  shipCut: number,
  lineTotals: Record<string, number> | null = null,
): { subtotal: number; discount: number; total: number } {
  const subtotal = lines.reduce((n, l) => n + (lineTotals?.[l.key] ?? l.price * l.qty), 0);
  const discount = shopCut + shipCut + lines.reduce((n, l) => n + (perLine[l.key] ?? 0), 0);
  return { subtotal, discount, total: Math.max(0, subtotal + fee - discount) };
}
