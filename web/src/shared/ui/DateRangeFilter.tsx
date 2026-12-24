import { useT } from '@/shared/hooks/useT';
import type { DateRangeKey } from '@/shared/lib/dateRange';
import { rangeIssueKey } from '@/shared/lib/vnDate';
import { DateRangeField } from './DateField';
import { Select } from './Select';

type Patch = { range?: DateRangeKey; from?: string; to?: string };

/**
 * Bộ chọn khoảng ngày của danh sách (plan 2026-12-23 U05.01): Hôm nay / 7 ngày / 30 ngày / tự chọn. Giá trị nằm trên URL
 * (`dateRangeSpec`), đổi kiểu khoảng thì xóa hai ngày cũ.
 */
export function DateRangeFilter({
  value,
  onChange,
  today,
  any = true,
  compact = false,
}: {
  value: { range: DateRangeKey; from: string; to: string };
  onChange: (patch: Patch) => void;
  /** Hôm nay "YYYY-MM-DD" — không chọn được ngày sau đó. */
  today: string;
  /** Có mục "Mọi ngày". */
  any?: boolean;
  /** Thanh công cụ không có nhãn nhìn thấy. */
  compact?: boolean;
}) {
  const { t } = useT();
  const { range, from, to } = value;
  const issue = range === 'CUSTOM' ? rangeIssueKey(from, to, today) : null;
  const keys: DateRangeKey[] = [...(any ? ['' as const] : []), 'TODAY', '7D', '30D', 'CUSTOM'];
  return (
    <>
      <Select<DateRangeKey>
        {...(compact ? { 'aria-label': t('ui.filter.range') } : { label: t('ui.filter.range') })}
        className="w-[180px] max-sm:w-full"
        value={range}
        onChange={(r) => onChange({ range: r, from: '', to: '' })}
        options={keys.map((k) => ({ value: k, label: t(`ui.filter.ranges.${k || 'ANY'}`) }))}
      />
      {range === 'CUSTOM' && (
        <DateRangeField
          className="max-sm:w-full"
          compact={compact}
          error={issue && t(`ui.date.${issue}`)}
          start={{
            label: t('ui.filter.from'),
            value: from,
            max: to && to < today ? to : today,
            onChange: (e) => onChange({ from: e.target.value }),
          }}
          end={{
            label: t('ui.filter.to'),
            value: to,
            min: from || undefined,
            max: today,
            onChange: (e) => onChange({ to: e.target.value }),
          }}
        />
      )}
    </>
  );
}
