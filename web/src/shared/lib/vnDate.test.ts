import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  addDays,
  dayEndIso,
  dayOfIso,
  dayStartIso,
  earliestLocalVN,
  localToIso,
  localVN,
  rangeIssueKey,
  startIsoOf,
  todayVN,
} from './vnDate';

// 23:59 ngày 24/12 ở Việt Nam = 16:59Z; một phút sau đã là 25/12.
const LATE = new Date('2026-12-24T16:59:00Z');
const AFTER = new Date('2026-12-24T17:00:00Z');

const ZONES = ['UTC', 'America/Los_Angeles', 'Pacific/Kiritimati', 'Asia/Ho_Chi_Minh'];

describe.each(ZONES)('máy đặt múi giờ %s', (zone) => {
  const old = process.env.TZ;
  beforeEach(() => {
    process.env.TZ = zone;
  });
  afterEach(() => {
    if (old === undefined) delete process.env.TZ;
    else process.env.TZ = old;
  });

  it('ngày hôm nay đổi đúng lúc 0 giờ Việt Nam', () => {
    expect(todayVN(LATE)).toBe('2026-12-24');
    expect(todayVN(AFTER)).toBe('2026-12-25');
  });

  it('mốc ISO → giá trị ô ngày giờ → ISO không lệch', () => {
    expect(localVN(LATE)).toBe('2026-12-24T23:59');
    expect(localVN('2026-12-24T16:59:00Z')).toBe('2026-12-24T23:59');
    expect(new Date(localToIso(localVN(LATE))).getTime()).toBe(LATE.getTime());
    expect(dayOfIso('2026-12-24T17:00:00Z')).toBe('2026-12-25');
    expect(dayOfIso('2026-12-24T23:59:59+07:00')).toBe('2026-12-24');
  });

  it('đầu ngày, cuối ngày, cộng ngày', () => {
    expect(new Date(dayStartIso('2026-12-25')).toISOString()).toBe('2026-12-24T17:00:00.000Z');
    expect(new Date(dayEndIso('2026-12-25')).toISOString()).toBe('2026-12-25T16:59:59.000Z');
    expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
    expect(addDays('2028-03-01', -1)).toBe('2028-02-29');
  });

  it('bắt đầu hôm nay gửi thời điểm hiện tại, kể cả lúc 23:59', () => {
    expect(startIsoOf('2026-12-24', LATE)).toBe(LATE.toISOString());
    expect(startIsoOf('2026-12-25', LATE)).toBe('2026-12-25T00:00:00+07:00');
    expect(startIsoOf('', LATE)).toBe('');
  });
});

it('phút sớm nhất làm tròn lên và sang được ngày mới', () => {
  expect(earliestLocalVN(LATE, 60_000)).toBe('2026-12-25T00:00');
  expect(earliestLocalVN(new Date('2026-12-24T03:00:01Z'), 60_000)).toBe('2026-12-24T10:02');
});

it('giá trị hỏng không ném lỗi', () => {
  expect(localVN('x')).toBe('');
  expect(addDays('', 1)).toBe('');
});

describe('rangeIssueKey', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(LATE);
  });
  afterEach(() => vi.useRealTimers());
  it.each([
    ['', '', null],
    ['2026-12-24', '2026-12-24', null],
    ['2026-12-20', '', null],
    ['2026-12-24', '2026-12-23', 'range'],
    ['2026-12-20', '2026-12-25', 'future'],
    ['2026-12-25', '', 'future'],
  ])('%s → %s: %s', (from, to, want) => {
    expect(rangeIssueKey(from, to)).toBe(want);
  });
});
