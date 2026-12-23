// Chọn nhiều ngành trong cây 3 cấp (plan 2026-12-23 rà soát F03): ngành cha được chọn thì ngành con hiện "đã gồm" và khóa lại.
// Dùng cho cả ô áp dụng và ô ngoại trừ của form voucher shop / voucher sàn.
import { useId, useMemo, useState } from 'react';
import { useT } from '@/shared/hooks/useT';
import { Checkbox, Icon, Input } from '@/shared/ui';
import {
  coveredBy,
  hiddenIds,
  searchCategories,
  toggleCategory,
  type CategoryRow,
} from '../domain/category.rules';

/** Thụt lề theo cấp (lớp Tailwind phải có sẵn dạng chữ để không bị lược). */
const INDENT = ['pl-0', 'pl-6', 'pl-12'];

export interface CategoryTreePickerProps {
  /** Tên nhóm cho trình đọc màn hình. */
  label: string;
  /** Các dòng chọn được. */
  rows: CategoryRow[];
  /** Cả cây — để biết ngành nào đã lưu nhưng đang ẩn. */
  allRows: CategoryRow[];
  selected: number[];
  onChange: (ids: number[]) => void;
  max: number;
}

export function CategoryTreePicker({
  label,
  rows,
  allRows,
  selected,
  onChange,
  max,
}: CategoryTreePickerProps) {
  const { t } = useT();
  const [q, setQ] = useState('');
  const hintId = useId();
  const shown = useMemo(() => searchCategories(rows, q), [rows, q]);
  const hidden = hiddenIds(allRows, selected);
  const full = selected.length >= max;
  const nameOf = (id: number) => allRows.find((r) => r.id === id)?.name ?? '';
  return (
    <div
      role="group"
      aria-label={label}
      aria-describedby={hintId}
      className="flex flex-col gap-1.5 px-3 py-2.5 border border-solid border-line-subtle rounded-md"
    >
      <Input
        type="search"
        aria-label={t('seller-promotions.form.cat_search')}
        placeholder={t('seller-promotions.form.cat_search')}
        value={q}
        onChange={(e) => setQ(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter') e.preventDefault(); // Enter ở ô tìm không gửi form
        }}
      />
      {hidden.length > 0 && (
        <ul className="list-none m-0 p-0 flex flex-wrap gap-1.5">
          {hidden.map((id) => (
            <li
              key={id}
              className="inline-flex items-center gap-1 pl-2.5 pr-1 py-0.5 rounded-pill bg-surface-sunken text-sm text-muted"
            >
              {t('seller-promotions.form.cat_hidden', { id })}
              <button
                type="button"
                aria-label={t('seller-promotions.form.cat_hidden_remove', { id })}
                onClick={() => onChange(selected.filter((x) => x !== id))}
                className="w-6 h-6 grid place-items-center border-0 bg-transparent text-muted cursor-pointer rounded-pill hover:text-strong"
              >
                <Icon name="x" size={13} />
              </button>
            </li>
          ))}
        </ul>
      )}
      <ul className="list-none -mx-1 my-0 px-1 py-0 max-h-[264px] overflow-y-auto">
        {shown.map((r) => {
          const cover = coveredBy(r, selected);
          const on = selected.includes(r.id);
          return (
            <li key={r.id} className={INDENT[Math.min(r.depth, INDENT.length - 1)]}>
              <Checkbox
                className="text-sm"
                checked={on || cover !== undefined}
                disabled={cover !== undefined || (full && !on)}
                aria-label={r.path}
                onChange={() => onChange(toggleCategory(allRows, selected, r.id))}
              >
                {r.name}
                {cover !== undefined && (
                  <span className="text-xs text-muted ml-1.5">
                    {t('seller-promotions.form.cat_covered', { name: nameOf(cover) })}
                  </span>
                )}
              </Checkbox>
            </li>
          );
        })}
        {shown.length === 0 && (
          <li className="py-3 text-sm text-muted">{t('seller-promotions.form.cat_none')}</li>
        )}
      </ul>
      <p id={hintId} className="m-0 text-xs text-muted">
        {t('seller-promotions.form.cat_count', { n: selected.length, max })}
      </p>
    </div>
  );
}
