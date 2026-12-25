// Quy tắc phân tích: tỉ lệ client tự tính (API 10.2, 10.9), thứ tự / màu kết quả đơn, nhãn mốc biểu đồ.
import { formatMonthShort } from '@/shared/lib/format';
import type { Granularity, Outcome, Outcomes, Sentiment } from './analytics.types';

/** Thứ tự + sắc độ thanh "Đơn kết thúc thế nào" (prototype OUTCOMES). */
export const OUTCOME_ORDER: readonly [Outcome, 'ok' | 'wait' | 'bad' | 'held' | 'info'][] = [
  ['COMPLETED', 'ok'],
  ['CANCELLED_BY_CUSTOMER', 'wait'],
  ['REJECTED_BY_SHOP', 'bad'],
  ['REFUNDED', 'held'],
  ['IN_PROGRESS', 'info'],
];

/**
 * Tỉ lệ chuyển đổi (%) = đơn / lượt truy cập. Có đơn mà lượt xem ghi nhận được ít hơn (khách chặn đếm, mua lại từ trang đơn)
 * thì trả `null`: con số trên 100% không có nghĩa, màn hình hiện "—" kèm lời giải thích.
 */
export const conversion = (orders: number, visits: number): number | null =>
  orders > visits ? null : visits > 0 ? (orders / visits) * 100 : 0;

/** Tỉ lệ server tính sẵn: quá 100% thì coi như không tính được. */
export const saneRate = (rate: number | null): number | null =>
  rate !== null && rate <= 100 ? rate : null;

/** Tỉ lệ shop tự hủy hoặc từ chối (%). */
export const shopCancelRate = (o: Outcomes, orders: number): number =>
  orders > 0 ? (o.REJECTED_BY_SHOP / orders) * 100 : 0;

/** Tỉ lệ tích cực (%) trên số đánh giá đã phân loại. */
export function positiveRate(s: Pick<Sentiment, 'positive' | 'neutral' | 'negative'>): number {
  const total = s.positive + s.neutral + s.negative;
  return total > 0 ? (s.positive / total) * 100 : 0;
}

export const sumPoints = (points: { value: number }[]): number =>
  points.reduce((n, p) => n + p.value, 0);

/** Nhãn trục: DAY "08/06", MONTH "T6" / "Jun", HOUR "6h". */
export function pointLabel(label: string, g: Granularity, locale: 'vi' | 'en'): string {
  if (g === 'HOUR') return `${Number(label.slice(0, 2))}h`;
  if (g === 'MONTH') {
    const m = Number(label.slice(5, 7));
    return formatMonthShort(m, { locale });
  }
  return `${label.slice(8, 10)}/${label.slice(5, 7)}`;
}

/** Khoảng tháng của dữ liệu trả về: `2025-06 … 2026-05` → `{ from: "06/2025", to: "05/2026" }`; không có mốc → `null`. */
export function monthSpan(
  points: readonly { label: string }[],
): { from: string; to: string } | null {
  const show = (s: string) => `${s.slice(5, 7)}/${s.slice(0, 4)}`;
  const first = points[0];
  const last = points[points.length - 1];
  return first && last ? { from: show(first.label), to: show(last.label) } : null;
}

/** "2026-06-08" → "08/06/2026". */
export const isoToVnDate = (iso: string): string =>
  `${iso.slice(8, 10)}/${iso.slice(5, 7)}/${iso.slice(0, 4)}`;
