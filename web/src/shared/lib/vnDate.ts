// Ngày giờ theo giờ Việt Nam cho ô ngày của form (plan 2026-12-23 U03.02). Ô ngày của trình duyệt chỉ giữ chuỗi không
// có múi giờ ("YYYY-MM-DD", "YYYY-MM-DDTHH:mm"); mọi chỗ đổi qua lại với ISO của API dùng các hàm này để kết quả
// không phụ thuộc múi giờ của máy. Việt Nam không có giờ mùa hè nên độ lệch luôn là +07:00.
import { isoDateVN } from './format';

const OFFSET = '+07:00';
const OFFSET_MS = 7 * 3_600_000;
export const DAY_MS = 86_400_000;

/** Hôm nay ở Việt Nam, "YYYY-MM-DD". */
export const todayVN = (now: Date = new Date()): string => isoDateVN(now);

/** Thời điểm → "YYYY-MM-DDTHH:mm" giờ Việt Nam (giá trị ô `datetime-local`); giá trị hỏng → ''. */
export function localVN(at: Date | string): string {
  const ms = new Date(at).getTime();
  return Number.isNaN(ms) ? '' : new Date(ms + OFFSET_MS).toISOString().slice(0, 16);
}

/** Ngày Việt Nam của một mốc ISO. */
export const dayOfIso = (iso: string): string => localVN(iso).slice(0, 10);

/** "YYYY-MM-DDTHH:mm" giờ Việt Nam → ISO có múi giờ; chuỗi đã có múi giờ thì giữ nguyên. */
export const localToIso = (local: string): string =>
  local.length === 16 ? `${local}:00${OFFSET}` : local;

export const dayStartIso = (day: string): string => (day ? `${day}T00:00:00${OFFSET}` : '');
export const dayEndIso = (day: string): string => (day ? `${day}T23:59:59${OFFSET}` : '');

/** Bắt đầu HÔM NAY thì gửi thời điểm hiện tại (API không nhận quá khứ khi tạo), ngày khác thì đầu ngày. */
export const startIsoOf = (day: string, now: Date = new Date()): string =>
  day && day === todayVN(now) ? now.toISOString() : dayStartIso(day);

/** Cộng ngày trên lịch ("2026-12-31" + 1 → "2027-01-01"). */
export function addDays(day: string, n: number): string {
  const ms = Date.parse(`${day}T00:00:00Z`);
  return Number.isNaN(ms) ? '' : new Date(ms + n * DAY_MS).toISOString().slice(0, 10);
}

/** Phút sớm nhất chọn được khi phải cách hiện tại ít nhất `leadMs` (làm tròn lên phút). */
export const earliestLocalVN = (now: Date, leadMs: number): string =>
  localVN(new Date(Math.ceil((now.getTime() + leadMs) / 60_000) * 60_000));

/**
 * Khoảng ngày của bộ lọc báo cáo: "đến" không trước "từ", không đầu nào quá `max` (mặc định hôm nay). Đầu còn trống thì
 * bỏ qua. Trả đuôi khóa
 * i18n `ui.date.*`; `null` = hợp lệ.
 */
export function rangeIssueKey(
  from: string,
  to: string,
  max: string = todayVN(),
): 'future' | 'range' | null {
  if ((from && from > max) || (to && to > max)) return 'future';
  return from && to && from > to ? 'range' : null;
}
