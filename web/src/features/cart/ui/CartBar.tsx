// Thanh tổng dính đáy của giỏ (prototype Cart.jsx .tr-cartbar) — plan G10.06: chọn tất cả, xóa nhiều,
// voucher sàn + Điểm (slot), "Genie giữ … đến khi bạn nhận hàng", tổng thanh toán, nút Mua hàng.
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
  discount = 0,
  tools,
  busy,
  onToggleAll,
  onRemoveSelected,
  onCheckout,
}: CartBarProps) {
  const { t, locale } = useT();
  const vnd = (n: number) => formatVND(n, { locale });
  const discountInfo = discount > 0 ? t('cart.bar.discount_only', { amount: vnd(discount) }) : null;

  return (
    <div className="tr-cartbar">
      <div className="tr-cart-tools">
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
            className="tr-cart-tools__btn text-red-600 font-medium"
            onClick={onRemoveSelected}
            disabled={busy}
          >
            {t('cart.bar.remove_selected', { count: selectedCount })}
          </button>
        )}
        {tools}
        <div className="tr-cart-info--phone gap-[5px] text-brand-700 font-semibold">
          <Icon name="shield-check" size={14} />
          {t('cart.bar.hold_short')}
        </div>
        {discountInfo && <div className="tr-cart-info--phone">{discountInfo}</div>}
      </div>
      <div className="tr-cart-pay">
        <div className="tr-cart-pay__text flex flex-col items-end gap-1">
          <div className="tr-wide-only inline-flex items-center gap-[5px] text-xs leading-tight text-brand-700 font-semibold">
            <Icon name="shield-check" size={14} />
            {t('cart.bar.hold', { amount: vnd(total) })}
          </div>
          {discountInfo && (
            <div className="tr-cart-pay__info text-xs leading-tight text-muted">{discountInfo}</div>
          )}
          <div className="text-sm leading-none text-body">
            <span className="tr-cart-pay__label">
              {t('cart.bar.total')}{' '}
              <span className="tr-wide-only">
                {t('cart.bar.total_count', { count: selectedCount })}
              </span>
            </span>{' '}
            <span className="tr-cart-pay__total align-middle ml-1.5 font-extrabold text-[26px] leading-none text-price tabular-nums">
              {vnd(total)}
            </span>
          </div>
        </div>
        <span className="tr-cart-pay__cta">
          <Button size="lg" block disabled={selectedCount === 0 || busy} onClick={onCheckout}>
            {t('cart.bar.checkout', { count: selectedCount })}
          </Button>
        </span>
      </div>
    </div>
  );
}
