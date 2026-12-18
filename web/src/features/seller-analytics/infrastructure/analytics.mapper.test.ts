// Ánh xạ DTO Phân tích (API_SPEC 10.9; plan C10 Q05.04).
import { describe, expect, it } from 'vitest';
import { toSource } from './analytics.mapper';

describe('analytics.mapper', () => {
  it('nguồn truy cập chưa đo được tỉ lệ chuyển đổi → null (giao diện ẩn dòng)', () => {
    expect(
      toSource({ source: 'SEARCH', visits: 100, share_percent: 50, conversion_rate: null }),
    ).toEqual({ source: 'SEARCH', visits: 100, share: 50, conversion: null });
    expect(toSource({ source: 'HOME', visits: 80, share_percent: 40 }).conversion).toBeNull();
    expect(
      toSource({ source: 'EXTERNAL', visits: 20, share_percent: 10, conversion_rate: 2.5 })
        .conversion,
    ).toBe(2.5);
  });
});
