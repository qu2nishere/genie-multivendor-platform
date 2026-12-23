import { describe, expect, it } from 'vitest';
import { distPercent, flaggedByAi, hasPhone, inTab, replyIssue } from './review.rules';

describe('seller review rules', () => {
  it('phản hồi không chứa SĐT, ≤ 500 ký tự', () => {
    expect(hasPhone('Gọi shop 0901 234 567 nhé')).toBe(true);
    expect(hasPhone('Liên hệ +84.901.234.567')).toBe(true);
    expect(hasPhone('Cảm ơn bạn đã ủng hộ shop 🧡')).toBe(false);
    expect(hasPhone('zalo:0912.345.678')).toBe(true);
    expect(hasPhone('Hotline 028 3822 1234')).toBe(true);
    expect(hasPhone('Đơn TR-20260608-000141 đã đổi')).toBe(false);
    expect(hasPhone('Giá chỉ 1.500.000đ')).toBe(false);
    expect(hasPhone('Mã vận đơn 1234567890123')).toBe(false);
    expect(replyIssue('   ')).toBe('empty');
    expect(replyIssue('x'.repeat(501))).toBe('long');
    expect(replyIssue('zalo 0912345678')).toBe('phone');
    expect(replyIssue('Shop sẽ đổi phím mới cho bạn ạ')).toBeNull();
  });
  it('cần chú ý gồm đánh giá sao cao nhưng AI báo tiêu cực đủ tin cậy', () => {
    const five = (label: 'NEGATIVE' | 'POSITIVE', score: number) => ({
      reply: null,
      rating: 5,
      sentiment: { label, score },
    });
    expect(inTab(five('NEGATIVE', 0.9), 'LOW_RATING')).toBe(true);
    expect(inTab(five('NEGATIVE', 0.85), 'LOW_RATING')).toBe(true);
    expect(inTab(five('NEGATIVE', 0.6), 'LOW_RATING')).toBe(false);
    expect(inTab(five('POSITIVE', 0.99), 'LOW_RATING')).toBe(false);
    // sao thấp: số sao đã nói lên lý do, không gắn nhãn AI
    expect(flaggedByAi({ rating: 2, sentiment: { label: 'NEGATIVE', score: 0.9 } })).toBe(false);
  });
  it('tab + phân bố', () => {
    const none = { reply: null, sentiment: null };
    expect(inTab({ ...none, rating: 5 }, 'UNREPLIED')).toBe(true);
    expect(inTab({ ...none, rating: 4 }, 'LOW_RATING')).toBe(false);
    expect(
      inTab({ ...none, reply: { content: 'a', repliedAt: '' }, rating: 2 }, 'LOW_RATING'),
    ).toBe(true);
    expect(
      distPercent({ count: 1109, distribution: { 5: 842, 4: 196, 3: 48, 2: 14, 1: 9 } }, 5).toFixed(
        1,
      ),
    ).toBe('75.9');
  });
});
