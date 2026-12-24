import { describe, expect, it } from 'vitest';
import {
  clearedFilters,
  isFiltered,
  readFilters,
  readPage,
  stepBack,
  withFilters,
  withPage,
} from './pageParams';

const spec = { tab: ['PENDING', 'DONE'], q: null } as const;
const url = (s: string) => new URLSearchParams(s);

describe('đọc URL', () => {
  it.each([
    ['', 1],
    ['page=3', 3],
    ['page=0', 1],
    ['page=-2', 1],
    ['page=1.5', 1],
    ['page=abc', 1],
  ])('%s → trang %s', (s, n) => expect(readPage(url(s))).toBe(n));
  it('giá trị lạ hoặc thiếu dùng mặc định, chữ tự do giữ nguyên', () => {
    expect(readFilters(url('tab=DONE&q=an%20nguyen'), spec)).toEqual({
      tab: 'DONE',
      q: 'an nguyen',
    });
    expect(readFilters(url('tab=HACK'), spec)).toEqual({ tab: 'PENDING', q: '' });
  });
});

describe('ghi URL', () => {
  it('sang trang giữ bộ lọc và tham số khác, trang 1 không ghi', () => {
    expect(withPage(url('tab=DONE&id=7'), 2).toString()).toBe('tab=DONE&id=7&page=2');
    expect(withPage(url('tab=DONE&page=2'), 1).toString()).toBe('tab=DONE');
  });
  it('đổi bộ lọc về trang 1, mặc định thì bỏ khỏi URL', () => {
    expect(withFilters(url('page=5&id=7'), spec, { tab: 'DONE' }).toString()).toBe('id=7&tab=DONE');
    expect(withFilters(url('tab=DONE&q=x'), spec, { tab: 'PENDING', q: '' }).toString()).toBe('');
  });
  it('hai danh sách trên một trang dùng khóa trang riêng', () => {
    expect(withPage(url('page=2'), 3, 'rpage').toString()).toBe('page=2&rpage=3');
    expect(withFilters(url('page=2&rpage=3'), spec, { q: 'a' }, 'rpage').toString()).toBe(
      'page=2&q=a',
    );
  });
  it('không sửa URL gốc', () => {
    const p = url('page=2');
    withPage(p, 1);
    expect(p.toString()).toBe('page=2');
  });
});

it('xóa bộ lọc giữ nguyên tab và cách sắp xếp', () => {
  const s = { ...spec, sort: ['NEWEST', 'OLDEST'], kind: ['', 'A'] } as const;
  const p = url('tab=DONE&sort=OLDEST&q=x&kind=A&page=3&id=7');
  expect(isFiltered(readFilters(p, s), s)).toBe(true);
  const cleared = withFilters(p, s, clearedFilters(s));
  expect(cleared.toString()).toBe('tab=DONE&sort=OLDEST&id=7');
  expect(isFiltered(readFilters(cleared, s), s)).toBe(false);
});

it('duyệt xong dòng cuối của trang cuối thì lùi về trang trước', () => {
  expect(stepBack(3, 2)).toBe(2);
  expect(stepBack(2, 0)).toBe(1);
  expect(stepBack(2, 2)).toBeNull();
  expect(stepBack(1, 0)).toBeNull();
});
