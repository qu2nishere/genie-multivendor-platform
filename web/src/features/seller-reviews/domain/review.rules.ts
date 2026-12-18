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

export const inTab = (r: Pick<ShopReview, 'reply' | 'rating'>, tab: ReviewTab): boolean =>
  tab === 'ALL' || (tab === 'UNREPLIED' ? !r.reply : r.rating <= 3);

export const distPercent = (
  s: Pick<ReviewStats, 'distribution' | 'count'>,
  star: 1 | 2 | 3 | 4 | 5,
): number => (s.count > 0 ? (s.distribution[star] / s.count) * 100 : 0);
