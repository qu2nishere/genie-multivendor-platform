// "Shop áp dụng" của voucher freeship sàn: Toàn sàn / Chỉ một số shop / Trừ một số shop (policy 5.3; API 11.14
// vendor_scope). Ô tìm shop chọn nhiều, shop đã chọn hiện thành thẻ bỏ được. Nơi gọi cấp hàm tìm shop.
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useDebouncedValue } from '@/shared/hooks/useDebouncedValue';
import { useT } from '@/shared/hooks/useT';
import { Icon, Input, Radio } from '@/shared/ui';
import type { ShopRef, VendorScope } from '../domain/promo.types';

const SCOPES: VendorScope[] = ['ALL', 'SELECTED', 'EXCLUDED'];

export interface ShopScopePickerProps {
  scope: VendorScope;
  onScope: (s: VendorScope) => void;
  /** Shop đang chọn của phạm vi hiện tại (được áp dụng hoặc bị loại trừ). */
  shops: ShopRef[];
  onShops: (shops: ShopRef[]) => void;
  search: (q: string) => Promise<ShopRef[]>;
  disabled?: boolean;
  error?: string;
}

export function ShopScopePicker({
  scope,
  onScope,
  shops,
  onShops,
  search,
  disabled,
  error,
}: ShopScopePickerProps) {
  const { t } = useT();
  const [text, setText] = useState('');
  const q = useDebouncedValue(text.trim(), 250);
  const found = useQuery({
    queryKey: ['admin', 'shop-search', q],
    queryFn: () => search(q),
    enabled: scope !== 'ALL' && !disabled,
  });
  const chosen = new Set(shops.map((s) => s.id));
  const options = (found.data ?? []).filter((s) => !chosen.has(s.id));
  return (
    <fieldset className="border-0 p-0 m-0" disabled={disabled}>
      <legend className="block font-semibold text-sm text-strong">
        {t('seller-promotions.form.vendor_scope')}
      </legend>
      <div className="flex flex-col gap-1 mt-2">
        {SCOPES.map((s) => (
          <Radio key={s} name="vvendor" checked={scope === s} onChange={() => onScope(s)}>
            {t(`seller-promotions.form.vendor_${s}`)}
          </Radio>
        ))}
      </div>
      {scope !== 'ALL' && (
        <div className="mt-2 px-3 py-2.5 border border-solid border-line-subtle rounded-md flex flex-col gap-2">
          {shops.length > 0 && (
            <ul className="list-none m-0 p-0 flex flex-wrap gap-1.5">
              {shops.map((s) => (
                <li
                  key={s.id}
                  className="inline-flex items-center gap-1 pl-2.5 pr-1 py-0.5 rounded-pill bg-primary-tint text-sm text-strong"
                >
                  {s.name}
                  <button
                    type="button"
                    aria-label={t('seller-promotions.form.vendor_remove', { name: s.name })}
                    onClick={() => onShops(shops.filter((x) => x.id !== s.id))}
                    className="w-6 h-6 grid place-items-center border-0 bg-transparent text-muted cursor-pointer rounded-pill hover:text-strong"
                  >
                    <Icon name="x" size={13} />
                  </button>
                </li>
              ))}
            </ul>
          )}
          <Input
            aria-label={t('seller-promotions.form.vendor_search')}
            placeholder={t('seller-promotions.form.vendor_search')}
            iconLeft="search"
            value={text}
            onChange={(e) => setText(e.target.value)}
          />
          <div className="max-h-44 overflow-y-auto flex flex-col">
            {options.map((s) => (
              <button
                key={s.id}
                type="button"
                onClick={() => onShops([...shops, s])}
                className="flex items-center gap-2 min-h-9 px-2 border-0 bg-transparent text-left text-sm text-body cursor-pointer rounded-md hover:bg-gray-50"
              >
                <Icon name="plus" size={14} className="text-brand-600 flex-none" />
                {s.name}
              </button>
            ))}
            {found.isSuccess && options.length === 0 && (
              <p className="m-0 px-2 py-1.5 text-sm text-muted">{t('common.state.no_results')}</p>
            )}
            {found.isError && (
              <p className="m-0 px-2 py-1.5 text-sm text-red-600">{t('common.state.error')}</p>
            )}
          </div>
        </div>
      )}
      {error && (
        <p className="m-0 mt-1.5 text-xs text-red-600" role="alert">
          {error}
        </p>
      )}
    </fieldset>
  );
}
