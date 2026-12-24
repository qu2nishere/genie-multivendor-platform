import { expect, it, vi } from 'vitest';
import { ApiError } from './errors';
import { showFieldErrors } from './formErrors';

const err = (...errors: { field: string; code: string; message: string }[]) =>
  new ApiError({ code: 'GNE-VAL-4220', status: 422, message: 'x', errors });
const map: Record<string, 'startsAt' | 'name'> = { starts_at: 'startsAt', name: 'name' };
const fieldOf = (f: string) => map[f];

it('IN_PAST hiện câu dịch riêng ngay dưới ô ngày, mã khác giữ câu của server', () => {
  const set = vi.fn();
  const e = err(
    { field: 'starts_at', code: 'IN_PAST', message: 'server' },
    { field: 'name', code: 'TAKEN', message: 'Tên đã dùng' },
  );
  expect(showFieldErrors<{ startsAt: string; name: string }>(e, set, fieldOf)).toBe(true);
  expect(set.mock.calls).toEqual([
    ['startsAt', { message: 'ui.date.past' }],
    ['name', { message: 'Tên đã dùng' }],
  ]);
});

it('không có ô nào khớp → false để nơi gọi báo toast', () => {
  const set = vi.fn();
  const e = err({ field: 'la', code: 'IN_PAST', message: 'x' });
  expect(showFieldErrors<{ startsAt: string; name: string }>(e, set, fieldOf)).toBe(false);
  expect(set).not.toHaveBeenCalled();
});
