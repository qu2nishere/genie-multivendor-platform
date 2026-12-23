// "Tạo / Chỉnh sửa / Nhân bản voucher" (prototype VendorPages.jsx VoucherFormModal) — plan G11.40:
// react-hook-form + zod; mã (Tự tạo), loại Giảm % / Giảm ₫ (Freeship chỉ có ở voucher sàn), giá trị + giảm tối đa, đơn tối thiểu,
// số lượng, giới hạn / người, ngân sách, thời gian, phạm vi (tất cả / danh mục / sản phẩm + ngoại trừ).
// `VoucherEditor` là phần form dùng chung: Seller (voucher shop) và Admin (voucher sàn — plan G12.33,
// prototype admin/Vouchers.jsx PlatformVoucherModal: thêm tên chương trình, loại Freeship
// có trần bắt buộc; phạm vi chỉ Toàn sàn / Danh mục). Nơi gọi cấp dữ liệu và hàm lưu.
import { useMemo } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { errorMessage, isApiError } from '@/shared/api/errors';
import { lockedKeys, voucherFieldOf } from '../domain/promo.rules';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { isoDateVN } from '@/shared/lib/format';
import { zodResolver } from '@/shared/lib/zodResolver';
import {
  Button,
  Checkbox,
  Icon,
  Input,
  Modal,
  Radio,
  Skeleton,
  toast,
  type IconName,
} from '@/shared/ui';
import { useSaveVoucher, useVoucher, useVoucherTargets } from '../application/usePromotions';
import {
  categoryRows,
  excludableRows,
  MAX_CATEGORIES,
  MAX_EXCLUDED_CATEGORIES,
  pruneExcluded,
  scopeSummary,
  type PickCategory,
} from '../domain/category.rules';
import { genCode, normalizeCode } from '../domain/promo.rules';
import { voucherSchemaFor, type VoucherFormMode, type VoucherValues } from '../domain/promo.schema';
import type { DiscountType, ShopRef, VoucherInput } from '../domain/promo.types';
import { CategoryTreePicker } from './CategoryTreePicker';
import { ShopScopePicker } from './ShopScopePicker';

const KINDS: [DiscountType, IconName][] = [
  ['PERCENTAGE', 'percent'],
  ['FIXED', 'banknote'],
  ['FREESHIP', 'truck'],
];

/** Giá trị trống của form (voucher shop bỏ qua `title`). */
export const EMPTY_VOUCHER: VoucherValues = {
  code: '',
  discountType: 'PERCENTAGE',
  discountValue: null,
  maxDiscount: null,
  minOrderValue: null,
  usageLimit: null,
  usagePerUser: 1,
  budget: null,
  validFrom: '',
  validTo: '',
  scope: 'ALL',
  categoryIds: [],
  productIds: [],
  excludedCategoryIds: [],
  vendorScope: 'ALL',
  vendors: [],
  excludedVendors: [],
  title: '',
};

const int = (s: string): number | null => {
  const d = s.replace(/\D/g, '');
  return d ? Number(d) : null;
};
const dateCls =
  'flex-1 min-w-0 h-11 border-[1.5px] border-solid rounded-md px-3 text-base text-strong bg-surface-card outline-none focus:border-primary';
const labCls = 'block font-semibold text-sm text-strong';

export interface VoucherEditorProps {
  mode: VoucherFormMode;
  /** true = sửa (mã khóa lại); false = tạo mới / nhân bản. */
  editing: boolean;
  initial: VoucherValues;
  /** Cả cây ngành đang hiển thị (danh sách phẳng, đủ 3 cấp) cho phạm vi / ngoại trừ; undefined = đang tải. */
  categories: PickCategory[] | undefined;
  /** Sản phẩm của shop (chỉ chế độ shop). */
  products?: { id: number; name: string }[];
  /** Tìm shop cho phạm vi của voucher freeship sàn (chỉ chế độ platform). */
  searchShops?: (q: string) => Promise<ShopRef[]>;
  saving: boolean;
  /** Lưu; ném ApiError GNE-VCH-4092 thì form báo trùng mã dưới ô. Trả mã đã lưu để báo thành công. */
  onSave: (v: VoucherValues) => Promise<{ code: string }>;
  onClose: () => void;
  /** Trường server khóa (voucher đang chạy / đã có người lưu — API 10.7, snake_case). */
  lockedFields?: string[];
}

export function VoucherEditor({
  mode,
  editing,
  initial,
  categories,
  products = [],
  searchShops,
  saving,
  onSave,
  onClose,
  lockedFields = [],
}: VoucherEditorProps) {
  const { t } = useT();
  const platform = mode === 'platform';
  const locked = lockedKeys(lockedFields);
  const lk = (k: keyof VoucherValues) => locked.has(k);
  const schema = useMemo(
    () => voucherSchemaFor(mode, { isNew: !editing, today: isoDateVN() }),
    [mode, editing],
  );
  const form = useForm<VoucherValues>({ resolver: zodResolver(schema), defaultValues: initial });
  const { errors } = form.formState;
  const v = useWatch({ control: form.control });
  const err = (m?: string) => (m ? t(m) : undefined);
  const set = <K extends keyof VoucherValues>(k: K, val: VoucherValues[K]) =>
    // Kiểu đường dẫn của rhf không suy được cho khóa tổng quát K — giá trị đã đúng kiểu VoucherValues[K]
    form.setValue(k, val as never, {
      shouldDirty: true,
      shouldValidate: form.formState.isSubmitted,
    });

  const submit = form.handleSubmit(async (vals) => {
    try {
      const r = await onSave(vals);
      toast.success(
        t(editing ? 'seller-promotions.form.saved' : 'seller-promotions.form.created', {
          code: r.code,
        }),
      );
      onClose();
    } catch (e) {
      if (isApiError(e) && e.code === 'GNE-VCH-4092')
        form.setError('code', { message: 'errors.GNE-VCH-4092' });
      else if (isApiError(e) && e.fieldErrors.length) {
        // lỗi theo trường của server (422) → hiện dưới đúng ô
        let placed = false;
        for (const fe of e.fieldErrors) {
          const k = voucherFieldOf(fe.field);
          if (k) {
            form.setError(k, { message: fe.message });
            placed = true;
          }
        }
        if (!placed) toast.error(errorMessage(e, t));
      } else if (isApiError(e) && e.code === 'GNE-VCH-4094') {
        const fields = (e.details.locked_fields as string[] | undefined) ?? [];
        toast.error(
          t('seller-promotions.form.locked_error', {
            fields: fields.map((f) => t(`seller-promotions.field.${f}`)).join(', '),
          }),
        );
      } else toast.error(errorMessage(e, t));
    }
  });

  const toggleProduct = (id: number) => {
    const cur = form.getValues('productIds');
    set('productIds', cur.includes(id) ? cur.filter((x) => x !== id) : [...cur, id]);
  };

  const rows = useMemo(() => categoryRows(categories ?? []), [categories]);
  const chosen = v.categoryIds ?? [];
  const excluded = v.excludedCategoryIds ?? [];
  const excludable = excludableRows(rows, v.scope ?? 'ALL', chosen);
  const summary = scopeSummary(rows, chosen);
  // Đổi phạm vi / ngành áp dụng → bỏ ngành loại trừ không còn nằm dưới ngành áp dụng (server trả 422 OVERLAP)
  const prune = (scope: VoucherValues['scope'], ids: number[]) => {
    const kept = pruneExcluded(rows, scope, ids, excluded);
    if (kept.length !== excluded.length) set('excludedCategoryIds', kept);
  };
  const setCategories = (ids: number[]) => {
    set('categoryIds', ids);
    prune('CATEGORY', ids);
  };
  const setScope = (scope: VoucherValues['scope']) => {
    set('scope', scope);
    if (scope !== 'PRODUCT') prune(scope, chosen);
  };

  const titleKey = editing
    ? 'seller-promotions.form.title_edit'
    : platform
      ? 'seller-promotions.form.title_new_platform'
      : 'seller-promotions.form.title_new';

  return (
    <Modal
      open
      onClose={onClose}
      width={580}
      dismissible={!form.formState.isDirty}
      title={
        <span className="inline-flex items-center gap-2">
          <Icon name="ticket" size={18} className="text-primary" />
          {t(titleKey, { code: initial.code })}
        </span>
      }
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            {t('common.action.cancel')}
          </Button>
          <Button iconLeft="check" loading={saving} onClick={() => void submit()}>
            {editing ? t('seller-promotions.form.save') : t('seller-promotions.form.create')}
          </Button>
        </>
      }
    >
      <form className="flex flex-col gap-[15px]" onSubmit={(e) => void submit(e)} noValidate>
        {locked.size > 0 && (
          <p
            className="m-0 flex gap-2 items-start bg-amber-50 text-amber-800 rounded-md px-3 py-2.5 text-[13px]"
            role="note"
          >
            <Icon name="lock" size={15} className="mt-0.5 flex-none" />
            {t('seller-promotions.form.locked_note')}
          </p>
        )}
        {platform && (
          <Input
            label={t('seller-promotions.form.title')}
            placeholder={t('seller-promotions.form.title_placeholder')}
            required
            maxLength={100}
            disabled={lk('title')}
            value={v.title ?? ''}
            onChange={(e) => set('title', e.target.value)}
            error={err(errors.title?.message)}
          />
        )}
        <div>
          <div className="flex items-center gap-2 mb-1.5">
            <label htmlFor="v-code" className={labCls}>
              {t('seller-promotions.form.code')}
            </label>
            {!editing && !lk('code') && (
              <button
                type="button"
                onClick={() => set('code', genCode())}
                className="ml-auto inline-flex items-center gap-1 border-0 bg-transparent text-brand-600 font-semibold text-xs cursor-pointer"
              >
                <Icon name="refresh-cw" size={13} />
                {t('seller-promotions.form.gen')}
              </button>
            )}
          </div>
          <Input
            id="v-code"
            value={v.code ?? ''}
            disabled={editing || lk('code')}
            onChange={(e) => set('code', normalizeCode(e.target.value))}
            placeholder={platform ? 'VD: GENIE50' : 'VD: SUMMER2026'}
            error={err(errors.code?.message)}
            hint={errors.code ? undefined : t('seller-promotions.form.code_hint')}
          />
        </div>
        <fieldset className="border-0 p-0 m-0 min-w-0">
          <legend className={labCls}>{t('seller-promotions.form.kind')}</legend>
          <div className="flex gap-2 mt-2 max-sm:flex-col">
            {KINDS.filter(([id]) => platform || id !== 'FREESHIP').map(([id, icon]) => {
              const on = v.discountType === id;
              return (
                <button
                  key={id}
                  type="button"
                  aria-pressed={on}
                  disabled={lk('discountType')}
                  onClick={() => set('discountType', id)}
                  className={cn(
                    'flex-1 inline-flex items-center justify-center gap-1.5 h-10 rounded-md border-[1.5px] border-solid font-semibold text-[13px] cursor-pointer',
                    on
                      ? 'border-primary bg-primary text-white'
                      : 'border-line bg-surface-card text-body',
                  )}
                >
                  <Icon name={icon} size={15} />
                  {t(`seller-promotions.kind.${id}`)}
                </button>
              );
            })}
          </div>
          {errors.discountType && (
            <p className="m-0 mt-1.5 text-xs text-red-600" role="alert">
              {err(errors.discountType.message)}
            </p>
          )}
          {!platform && (
            <p className="m-0 mt-2 text-[13px] text-muted">
              {t('seller-promotions.form.shop_ship_hint')}{' '}
              <a href="/seller/settings" className="text-brand-600 font-semibold">
                {t('seller-promotions.form.shop_ship_link')}
              </a>
            </p>
          )}
        </fieldset>
        {v.discountType === 'FREESHIP' ? (
          <Input
            label={t('seller-promotions.form.ship_cap')}
            required
            inputMode="numeric"
            iconRight="truck"
            placeholder="30000"
            value={v.maxDiscount ?? ''}
            disabled={lk('maxDiscount')}
            onChange={(e) => set('maxDiscount', int(e.target.value))}
            error={err(errors.maxDiscount?.message)}
            hint={errors.maxDiscount ? undefined : t('seller-promotions.form.freeship_note')}
          />
        ) : (
          <div className="flex gap-3.5 max-sm:flex-col">
            <div className="flex-1">
              <Input
                label={t('seller-promotions.form.value')}
                inputMode="numeric"
                iconRight={v.discountType === 'PERCENTAGE' ? 'percent' : 'banknote'}
                value={v.discountValue ?? ''}
                disabled={lk('discountValue')}
                onChange={(e) => set('discountValue', int(e.target.value))}
                error={err(errors.discountValue?.message)}
              />
            </div>
            {v.discountType === 'PERCENTAGE' && (
              <div className="flex-1">
                <Input
                  label={t('seller-promotions.form.cap')}
                  inputMode="numeric"
                  iconRight="banknote"
                  placeholder={platform ? '100000' : '50000'}
                  value={v.maxDiscount ?? ''}
                  disabled={lk('maxDiscount')}
                  onChange={(e) => set('maxDiscount', int(e.target.value))}
                  error={err(errors.maxDiscount?.message)}
                />
              </div>
            )}
          </div>
        )}
        <div className="flex gap-3.5 max-sm:flex-col">
          <div className="flex-1">
            <Input
              label={t('seller-promotions.form.min')}
              inputMode="numeric"
              iconRight="banknote"
              placeholder={platform ? '500000' : '200000'}
              value={v.minOrderValue ?? ''}
              disabled={lk('minOrderValue')}
              onChange={(e) => set('minOrderValue', int(e.target.value))}
              error={err(errors.minOrderValue?.message)}
            />
          </div>
          <div className="flex-1">
            <Input
              label={t('seller-promotions.form.total')}
              inputMode="numeric"
              placeholder={platform ? '10000' : '500'}
              value={v.usageLimit ?? ''}
              onChange={(e) => set('usageLimit', int(e.target.value))}
              error={err(errors.usageLimit?.message)}
            />
          </div>
        </div>
        <div className="flex gap-3.5 max-sm:flex-col">
          <div className="w-[150px] max-sm:w-full">
            <Input
              label={t('seller-promotions.form.per_user')}
              inputMode="numeric"
              value={v.usagePerUser ?? ''}
              disabled={lk('usagePerUser')}
              onChange={(e) => set('usagePerUser', int(e.target.value))}
              error={err(errors.usagePerUser?.message)}
            />
          </div>
          <div className="flex-1">
            <Input
              label={t('seller-promotions.form.budget')}
              inputMode="numeric"
              iconRight="banknote"
              placeholder={platform ? '500000000' : '5000000'}
              value={v.budget ?? ''}
              onChange={(e) => set('budget', int(e.target.value))}
              error={err(errors.budget?.message)}
            />
          </div>
        </div>
        <fieldset className="border-0 p-0 m-0 min-w-0">
          <legend className={labCls}>{t('seller-promotions.form.period')}</legend>
          <div className="flex gap-2.5 items-center mt-1.5">
            <input
              type="date"
              aria-label={t('seller-promotions.form.from')}
              value={v.validFrom ?? ''}
              disabled={lk('validFrom')}
              onChange={(e) => set('validFrom', e.target.value)}
              className={cn(dateCls, errors.validFrom ? 'border-red-500' : 'border-line')}
            />
            <Icon name="arrow-right" size={16} className="text-subtle flex-none" />
            <input
              type="date"
              aria-label={t('seller-promotions.form.to')}
              value={v.validTo ?? ''}
              min={v.validFrom || undefined}
              onChange={(e) => set('validTo', e.target.value)}
              className={cn(dateCls, errors.validTo ? 'border-red-500' : 'border-line')}
            />
          </div>
          {(errors.validFrom || errors.validTo) && (
            <p className="m-0 mt-1.5 flex items-center gap-1 text-xs text-red-600" role="alert">
              <Icon name="circle-alert" size={13} />
              {err(errors.validTo?.message ?? errors.validFrom?.message)}
            </p>
          )}
        </fieldset>
        <fieldset className="border-0 p-0 m-0 min-w-0">
          <legend className={labCls}>{t('seller-promotions.form.scope')}</legend>
          {!categories ? (
            <Skeleton lines={3} className="mt-2" />
          ) : (
            <fieldset
              disabled={lk('scope')}
              className="flex flex-col gap-1 mt-2 border-0 p-0 m-0 min-w-0"
            >
              <Radio name="vscope" checked={v.scope === 'ALL'} onChange={() => setScope('ALL')}>
                {t(
                  platform
                    ? 'seller-promotions.form.scope_platform'
                    : 'seller-promotions.form.scope_all',
                )}
              </Radio>
              <Radio
                name="vscope"
                checked={v.scope === 'CATEGORY'}
                onChange={() => setScope('CATEGORY')}
              >
                {t('seller-promotions.form.scope_cat')}
              </Radio>
              {v.scope === 'CATEGORY' && (
                <>
                  <CategoryTreePicker
                    label={t('seller-promotions.form.scope_cat')}
                    rows={rows}
                    allRows={rows}
                    selected={chosen}
                    onChange={setCategories}
                    max={MAX_CATEGORIES}
                  />
                  {summary.names.length > 0 && (
                    <p className="m-0 text-sm text-body" role="status">
                      {t('seller-promotions.form.cat_summary', { names: summary.names.join(', ') })}{' '}
                      {summary.parents.length > 0 &&
                        t('seller-promotions.form.cat_summary_not', {
                          names: summary.parents.join(', '),
                        })}
                    </p>
                  )}
                </>
              )}
              {!platform && (
                <Radio
                  name="vscope"
                  checked={v.scope === 'PRODUCT'}
                  onChange={() => setScope('PRODUCT')}
                >
                  {t('seller-promotions.form.scope_product')}
                </Radio>
              )}
              {!platform && v.scope === 'PRODUCT' && (
                <div className="flex flex-col gap-0.5 px-3 py-2 border border-solid border-line-subtle rounded-md">
                  {products.map((p) => (
                    <Checkbox
                      key={p.id}
                      checked={(v.productIds ?? []).includes(p.id)}
                      onChange={() => toggleProduct(p.id)}
                      className="text-sm"
                    >
                      {p.name}
                    </Checkbox>
                  ))}
                </div>
              )}
              {(errors.categoryIds || errors.productIds || errors.scope) && (
                <p className="m-0 text-xs text-red-600" role="alert">
                  {err(
                    errors.categoryIds?.message ??
                      errors.productIds?.message ??
                      errors.scope?.message,
                  )}
                </p>
              )}
              {v.scope !== 'PRODUCT' && (
                <div className="flex flex-col gap-1.5 mt-2">
                  <span className={labCls}>{t('seller-promotions.form.exclude')}</span>
                  {excludable.length > 0 || excluded.length > 0 ? (
                    <CategoryTreePicker
                      label={t('seller-promotions.form.exclude')}
                      rows={excludable}
                      allRows={rows}
                      selected={excluded}
                      onChange={(ids) => set('excludedCategoryIds', ids)}
                      max={MAX_EXCLUDED_CATEGORIES}
                    />
                  ) : (
                    <p className="m-0 text-sm text-muted">
                      {t('seller-promotions.form.exclude_unavailable')}
                    </p>
                  )}
                  {errors.excludedCategoryIds && (
                    <p className="m-0 text-xs text-red-600" role="alert">
                      {err(errors.excludedCategoryIds.message)}
                    </p>
                  )}
                </div>
              )}
            </fieldset>
          )}
        </fieldset>
        {platform && searchShops && v.discountType === 'FREESHIP' && (
          <ShopScopePicker
            scope={v.vendorScope ?? 'ALL'}
            onScope={(s) => set('vendorScope', s)}
            shops={(v.vendorScope === 'EXCLUDED'
              ? form.getValues('excludedVendors')
              : form.getValues('vendors')
            ).slice()}
            onShops={(list) =>
              set(v.vendorScope === 'EXCLUDED' ? 'excludedVendors' : 'vendors', list)
            }
            search={searchShops}
            disabled={lk('vendorScope')}
            error={err(
              errors.vendorScope?.message ??
                errors.vendors?.message ??
                errors.excludedVendors?.message,
            )}
          />
        )}
      </form>
    </Modal>
  );
}

export interface VoucherFormTarget {
  /** null = tạo mới. */
  id: number | null;
  /** Nhân bản: mở dữ liệu của voucher `id` nhưng lưu thành voucher mới, mã để trống. */
  duplicate?: boolean;
}

const toValues = (v: VoucherInput): VoucherValues => ({
  ...EMPTY_VOUCHER,
  ...v,
});

/** Form voucher shop (Seller Center) — dữ liệu và lưu qua hook của seller-promotions. */
export function VoucherFormModal({
  target,
  onClose,
}: {
  target: VoucherFormTarget;
  onClose: () => void;
}) {
  const q = useVoucher(target.id);
  const targets = useVoucherTargets();
  const save = useSaveVoucher();
  if (target.id !== null && !q.data) return null;
  const editing = target.id !== null && !target.duplicate;
  const base = q.data ? toValues(q.data) : EMPTY_VOUCHER;
  // Nhân bản mã freeship cũ của shop (không còn được tạo) → đổi về giảm %
  const copy: VoucherValues =
    base.discountType === 'FREESHIP'
      ? { ...base, code: '', discountType: 'PERCENTAGE', maxDiscount: null }
      : { ...base, code: '' };
  return (
    <VoucherEditor
      mode="shop"
      editing={editing}
      initial={target.duplicate ? copy : base}
      categories={targets.data?.categories}
      products={targets.data?.products}
      saving={save.isPending}
      lockedFields={editing ? (q.data?.lockedFields ?? []) : []}
      onSave={(vals) => {
        const { title: _t, vendorScope: _s, vendors: _v, excludedVendors: _x, ...input } = vals; // các trường chỉ voucher sàn có
        // sửa: giữ mốc giờ gốc khi ngày không đổi (form chỉ có ngày)
        const times = editing
          ? { validFromIso: q.data?.validFromIso, validToIso: q.data?.validToIso }
          : {};
        return save.mutateAsync({ id: editing ? target.id : null, input: { ...input, ...times } });
      }}
      onClose={onClose}
    />
  );
}
