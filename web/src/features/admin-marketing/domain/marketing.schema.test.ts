import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { ZodTypeAny } from 'zod';
import { bannerSchemaFor, flashSchema, notificationSchema, sendAtLimits } from './marketing.schema';

// 10:00 ngày 24/12/2026 giờ Việt Nam
const NOW = new Date('2026-12-24T03:00:00Z');
beforeEach(() => {
  vi.useFakeTimers();
  vi.setSystemTime(NOW);
});
afterEach(() => vi.useRealTimers());

const issues = (s: ZodTypeAny, v: object) => {
  const r = s.safeParse(v);
  return r.success ? [] : r.error.issues.map((i) => [i.path[0], i.message]);
};

describe('Flash Sale', () => {
  const ok = {
    name: 'Sale cuối năm',
    startsAt: '2026-12-25T00:00',
    endsAt: '2026-12-26T00:00',
    maxItemsPerShop: 20,
    registrationDeadline: '2026-12-24',
  };
  it('khung giờ đúng 24 giờ, hạn đăng ký hôm nay thì hợp lệ', () =>
    expect(issues(flashSchema, ok)).toEqual([]));
  it.each([
    [
      'bắt đầu đúng lúc này',
      { startsAt: '2026-12-24T10:00', endsAt: '2026-12-24T12:00' },
      'startsAt',
      'ui.date.past',
    ],
    [
      'kết thúc trước bắt đầu',
      { endsAt: '2026-12-24T23:00' },
      'endsAt',
      'admin-marketing.flash.err.order',
    ],
    ['quá 24 giờ', { endsAt: '2026-12-26T00:01' }, 'endsAt', 'admin-marketing.flash.err.too_long'],
    [
      'hạn đăng ký hôm qua',
      { registrationDeadline: '2026-12-23' },
      'registrationDeadline',
      'ui.date.past',
    ],
    [
      'hạn sau ngày mở bán',
      { registrationDeadline: '2026-12-26' },
      'registrationDeadline',
      'admin-marketing.flash.err.deadline_after',
    ],
  ])('%s', (_, v, field, msg) =>
    expect(issues(flashSchema, { ...ok, ...v })).toEqual([[field, msg]]),
  );
});

describe('banner', () => {
  const ok = {
    title: 'Banner',
    hasImage: true,
    targetUrl: '/flash-sale',
    position: 'HOME_TOP_CAROUSEL',
    categoryId: null,
    sortOrder: 1,
    startsAt: '2026-12-24',
    endsAt: '2026-12-31',
    active: true,
  };
  it('tạo mới: bắt đầu hôm nay được, hôm qua thì không', () => {
    expect(issues(bannerSchemaFor(null), ok)).toEqual([]);
    expect(issues(bannerSchemaFor(null), { ...ok, startsAt: '2026-12-23' })).toEqual([
      ['startsAt', 'ui.date.past'],
    ]);
  });
  it('sửa banner đang chạy hoặc hết hạn: ngày cũ giữ nguyên được, đổi thì không nhận ngày đã qua', () => {
    const old = { startsAt: '2026-12-01', endsAt: '2026-12-20' };
    const s = bannerSchemaFor(old);
    expect(issues(s, { ...ok, ...old })).toEqual([]);
    expect(issues(s, { ...ok, ...old, endsAt: '2026-12-22' })).toEqual([
      ['endsAt', 'ui.date.past'],
    ]);
    expect(issues(s, { ...ok, ...old, endsAt: '2026-12-30' })).toEqual([]);
  });
});

describe('hẹn giờ gửi thông báo', () => {
  const ok = { target: 'ALL', emailsText: '', title: 'T', contentHtml: '<p>N</p>', sendAt: '' };
  it('để trống = gửi ngay; giới hạn của ô luôn qua được schema', () => {
    expect(issues(notificationSchema, ok)).toEqual([]);
    const l = sendAtLimits();
    expect(l.min).toBe('2026-12-24T10:01');
    expect(issues(notificationSchema, { ...ok, sendAt: l.min })).toEqual([]);
    expect(issues(notificationSchema, { ...ok, sendAt: l.max })).toEqual([]);
  });
  it('quá sớm, quá xa', () => {
    expect(issues(notificationSchema, { ...ok, sendAt: '2026-12-24T10:00' })).toEqual([
      ['sendAt', 'ui.date.too_soon'],
    ]);
    expect(issues(notificationSchema, { ...ok, sendAt: '2027-03-25T10:00' })).toEqual([
      ['sendAt', 'admin-marketing.notif.err.send_too_late'],
    ]);
  });
});
