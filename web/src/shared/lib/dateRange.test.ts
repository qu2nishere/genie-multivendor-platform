import { describe, expect, it } from 'vitest';
import { spanIssue, spanOf } from './dateRange';

const today = '2026-03-02';
const f = (range: '' | 'TODAY' | '7D' | '30D' | 'CUSTOM', from = '', to = '') => ({
  range,
  from,
  to,
});

describe('khoảng ngày của bộ lọc', () => {
  it('đếm cả hôm nay và lùi đúng qua tháng', () => {
    expect(spanOf(f('TODAY'), today)).toEqual({ from: today, to: today });
    expect(spanOf(f('7D'), today)).toEqual({ from: '2026-02-24', to: today });
    expect(spanOf(f('30D'), today)).toEqual({ from: '2026-02-01', to: today });
  });
  it('không chọn khoảng thì bỏ qua hai ngày còn sót trên URL', () => {
    expect(spanOf(f('', '2026-01-01', '2026-01-02'), today)).toEqual({ from: '', to: '' });
  });
  it('tự chọn: một đầu trống là không giới hạn, ngày hỏng coi như trống', () => {
    expect(spanOf(f('CUSTOM', '2026-01-05'), today)).toEqual({ from: '2026-01-05', to: '' });
    expect(spanOf(f('CUSTOM', '2026-02-31', 'abc'), today)).toEqual({ from: '', to: '' });
  });
  it('báo lỗi khi đảo ngược hoặc ở tương lai, chỉ với khoảng tự chọn', () => {
    expect(spanIssue(f('CUSTOM', '2026-02-03', '2026-02-01'), today)).toBe('range');
    expect(spanIssue(f('CUSTOM', '', '2026-03-03'), today)).toBe('future');
    expect(spanIssue(f('CUSTOM', '2026-02-01', '2026-02-01'), today)).toBeNull();
    expect(spanIssue(f('7D', '2026-02-03', '2026-02-01'), today)).toBeNull();
  });
});
