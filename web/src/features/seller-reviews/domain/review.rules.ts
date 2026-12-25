// Quy tắc đánh giá phía shop: phản hồi ≤ 500 ký tự, không chứa số điện thoại (422 GNE-SOC-4221), lọc tab,
// phần trăm thanh phân bố sao.
import type { ReviewStats, ReviewTab, ShopReview } from './review.types';

export const REPLY_MAX = 500;
const CANDIDATE = /(?<!\d)\+?\d(?:[ .-]?\d){8,12}(?!\d)/g;
const VN_PHONE = /^(?:0|84)(?:[35789]\d{8}|2\d{9})$/;
/**
 * Số điện thoại Việt Nam trong phản hồi — chép đúng luật của backend `PhoneNumberGuard` (plan C7 D11): cụm 9–13 chữ số
 * (có thể ngăn bởi một khoảng trắng / . / -, không dính chữ số khác), chuẩn hóa thành 0[35789]… / 02… / 84… / +84….
 * Mã đơn TR-20260608-000141, giá 1.500.000 không bị chặn.
 */
export const hasPhone = (s: string): boolean =>
  Array.from(s.matchAll(CANDIDATE)).some((m) => VN_PHONE.test(m[0].replace(/\D/g, '')));

export type ReplyIssue = 'empty' | 'long' | 'phone';
export function replyIssue(s: string): ReplyIssue | null {
  const v = s.trim();
  if (!v) return 'empty';
  if (v.length > REPLY_MAX) return 'long';
  if (hasPhone(v)) return 'phone';
  return null;
}

/** Độ tin cậy tối thiểu để tin nhãn "tiêu cực" của AI (backend `ReviewModerationService.PRIORITY_NEGATIVE_SCORE`). */
export const NEGATIVE_SCORE = 0.85;

/** AI báo tiêu cực dù khách chấm trên 3 sao — lý do đánh giá nằm ở "Cần chú ý" mà nhìn số sao không thấy. */
export const flaggedByAi = (r: Pick<ShopReview, 'rating' | 'sentiment'>): boolean =>
  r.rating > 3 && r.sentiment?.label === 'NEGATIVE' && r.sentiment.score >= NEGATIVE_SCORE;

/** "Cần chú ý" (API 10.8): từ 3 sao trở xuống hoặc AI báo tiêu cực. */
export const inTab = (
  r: Pick<ShopReview, 'reply' | 'rating' | 'sentiment'>,
  tab: ReviewTab,
): boolean => tab === 'ALL' || (tab === 'UNREPLIED' ? !r.reply : r.rating <= 3 || flaggedByAi(r));

export const distPercent = (
  s: Pick<ReviewStats, 'distribution' | 'count'>,
  star: 1 | 2 | 3 | 4 | 5,
): number => (s.count > 0 ? (s.distribution[star] / s.count) * 100 : 0);
