// Bộ lọc "khoảng ngày" của các danh sách (plan 2026-12-23 U05.01): Hôm nay / 7 ngày / 30 ngày / tự chọn. Trên URL chỉ ghi
// kiểu khoảng (và hai ngày khi tự chọn) nên đường dẫn "7 ngày qua" mở ngày mai vẫn là 7 ngày gần nhất.
import { addDays, rangeIssueKey } from './vnDate';

export type DateRangeKey = '' | 'TODAY' | '7D' | '30D' | 'CUSTOM';

/** Khoảng ngày Việt Nam "YYYY-MM-DD", tính cả hai đầu; '' = không giới hạn đầu đó. */
export interface DateSpan {
  from: string;
  to: string;
}

/** Ba khóa bộ lọc trên URL; phần tử đầu của `range` là mặc định. */
export const dateRangeSpec = {
  range: ['', 'TODAY', '7D', '30D', 'CUSTOM'],
  from: null,
  to: null,
} as const;

const DAY = /^\d{4}-\d{2}-\d{2}$/;
/** Ngày lạ gõ tay trên URL coi như bỏ trống. */
const clean = (day: string): string => (DAY.test(day) && addDays(day, 0) === day ? day : '');

/** Bộ lọc → khoảng ngày gửi API. "7 ngày" gồm cả hôm nay, giống báo cáo của shop. */
export function spanOf(f: DateSpan & { range: DateRangeKey }, today: string): DateSpan {
  if (f.range === 'TODAY') return { from: today, to: today };
  if (f.range === '7D') return { from: addDays(today, -6), to: today };
  if (f.range === '30D') return { from: addDays(today, -29), to: today };
  if (f.range === 'CUSTOM') return { from: clean(f.from), to: clean(f.to) };
  return { from: '', to: '' };
}

/** Lỗi của khoảng tự chọn (đuôi khóa `ui.date.*`); `null` = gửi được. */
export const spanIssue = (f: DateSpan & { range: DateRangeKey }, today: string) =>
  f.range === 'CUSTOM' ? rangeIssueKey(clean(f.from), clean(f.to), today) : null;
