// Thanh tổng dính đáy của giỏ (prototype Cart.jsx .tr-cartbar) — plan G10.06:
// Hàng 1: Voucher Genie, công tắc Điểm, cam kết "Genie giữ … đến khi bạn nhận hàng".
// Hàng 2: chọn tất cả, xóa nhiều, tổng thanh toán (gạch giá gốc + giá mới), nút Mua hàng.
// Màn hẹp: .tr-cartbar thành display:contents — công cụ thành thẻ riêng, phần trả tiền dính đáy.
import type { ReactNode } from 'react';
import { useT } from '@/shared/hooks/useT';
import { formatNumber, formatVND } from '@/shared/lib/format';
import { Button, Checkbox, Icon } from '@/shared/ui';
import type { CheckState } from '../domain/cart.rules';

export interface CartBarProps {
  lineCount: number;
  selectedCount: number;
  allState: CheckState;
  total: number;
  /** Tổng tiền hàng trước giảm giá (để gạch giá gốc ngay tại tổng thanh toán). */
  subtotal?: number;
  /** Tổng giảm — có khi đã tính giá đầy đủ (voucher, Điểm). */
  discount?: number;
  /** Nút Voucher Genie, công tắc Điểm (nhóm B). */
  tools?: ReactNode;
  busy?: boolean;
  onToggleAll: () => void;
  onRemoveSelected: () => void;
  onCheckout: () => void;
}

export function CartBar({
  lineCount,
  selectedCount,
  allState,
  total,
  subtotal,
  discount = 0,
  tools,
  busy,
  onToggleAll,
  onRemoveSelected,
  onCheckout,
}: CartBarProps) {
  const { t, locale } = useT();
  const vnd = (n: number) => formatVND(n, { locale });
  const originalTotal = subtotal ?? total + discount;
  const hasDiscount = discount > 0 && originalTotal > total;
  const discountInfo = hasDiscount ? t('cart.bar.discount_only', { amount: vnd(discount) }) : null;

  return (
    <div className="tr-cartbar">
      <div className="tr-cart-top">
        <div className="tr-cart-tools">
          {tools}
          <div className="tr-cart-info--phone gap-[5px] text-brand-700 font-semibold">
            <Icon name="shield-check" size={14} />
            {t('cart.bar.hold_short')}
          </div>
          {discountInfo && (
            <div className="tr-cart-info--phone text-mint-600 font-medium">{discountInfo}</div>
          )}
        </div>
        <div className="tr-wide-only inline-flex items-center gap-[5px] text-xs leading-tight text-brand-700 font-semibold ml-auto">
          <Icon name="shield-check" size={14} />
          {t('cart.bar.hold', { amount: vnd(total) })}
        </div>
      </div>

      <div className="tr-cart-bottom">
        <div className="tr-cart-select">
          <Checkbox
            checked={allState === 'all'}
            indeterminate={allState === 'some'}
            onChange={onToggleAll}
          >
            {t('cart.bar.select_all', { count: formatNumber(lineCount, { locale }) })}
          </Checkbox>
          {selectedCount > 0 && (
            <button
              type="button"
              className="tr-cart-tools__btn !text-red-600 font-medium hover:underline"
              onClick={onRemoveSelected}
              disabled={busy}
            >
              {t('cart.bar.remove_selected', { count: selectedCount })}
            </button>
          )}
        </div>

        <div className="tr-cart-pay">
          <div className="tr-cart-pay__text flex flex-col items-end gap-1">
            <div className="flex items-baseline justify-end gap-2 flex-wrap leading-none text-body">
              <span className="tr-cart-pay__label text-sm">
                {t('cart.bar.total')}{' '}
                <span className="tr-wide-only">
                  {t('cart.bar.total_count', { count: selectedCount })}
                </span>
              </span>
              <span className="inline-flex items-baseline gap-2">
                {hasDiscount && (
                  <span className="text-sm text-subtle line-through tabular-nums">
                    {vnd(originalTotal)}
                  </span>
                )}
                <span className="tr-cart-pay__total font-extrabold text-[26px] leading-none text-price tabular-nums">
                  {vnd(total)}
                </span>
              </span>
            </div>
            {discountInfo && (
              <div className="tr-cart-pay__info text-xs leading-tight text-mint-600 font-medium tabular-nums">
                {discountInfo}
              </div>
            )}
          </div>
          <span className="tr-cart-pay__cta">
            <Button size="lg" block disabled={selectedCount === 0 || busy} onClick={onCheckout}>
              {t('cart.bar.checkout', { count: selectedCount })}
            </Button>
          </span>
        </div>
      </div>
    </div>
  );
}
