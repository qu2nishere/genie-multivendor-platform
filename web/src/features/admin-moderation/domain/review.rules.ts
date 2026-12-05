// Hàm thuần kiểm duyệt đánh giá (API_SPEC 11.5).
import type { ReportState, ReviewReport } from './review.types';

export const REPORT_STATES: ReportState[] = ['PENDING', 'HIDDEN', 'RESOLVED'];

/** Ngưỡng PhoBERT để ưu tiên (UC-AI-07) — AI chỉ xếp lên đầu, không tự ẩn. */
export const NEGATIVE_PRIORITY = 0.85;

export const isStronglyNegative = (r: Pick<ReviewReport, 'sentiment'>): boolean =>
  r.sentiment?.label === 'NEGATIVE' && r.sentiment.score >= NEGATIVE_PRIORITY;

/** Số báo cáo để lên đầu hàng chờ (UC-SOC-05 b2). */
export const REPORT_PRIORITY = 3;

/**
 * Thứ tự hàng chờ — chép luật server (UC-SOC-05 b2, UC-AI-07 b6; plan C7 D14): (1) ≥ 3 báo cáo, (2) PhoBERT tiêu cực
 * mạnh, (3) còn lại theo số báo cáo giảm dần (server: báo cáo mới nhất — bản mock không có giờ báo cáo).
 */
export function sortReports<T extends Pick<ReviewReport, 'sentiment' | 'reportCount'>>(
  rows: T[],
): T[] {
  const many = (r: T) => Number(r.reportCount >= REPORT_PRIORITY);
  return [...rows].sort(
    (a, b) =>
      many(b) - many(a) ||
      Number(isStronglyNegative(b)) - Number(isStronglyNegative(a)) ||
      b.reportCount - a.reportCount,
  );
}

/** Thao tác: đang chờ → Giữ hiển thị / Ẩn; đã ẩn → Hiện lại; đã xử lý → Ẩn (nếu báo cáo lại). */
export function reportActions(s: ReportState): ('keep' | 'hide' | 'unhide')[] {
  if (s === 'HIDDEN') return ['unhide'];
  if (s === 'PENDING') return ['keep', 'hide'];
  return ['hide'];
}
