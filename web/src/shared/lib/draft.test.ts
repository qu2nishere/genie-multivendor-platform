import { describe, expect, it } from 'vitest';
import { Draft, type FieldState } from './draft';

const field = (over: Partial<FieldState> = {}): FieldState => ({
  type: 'text',
  value: '',
  isConnected: true,
  ...over,
});

describe('Draft', () => {
  it('chỉ mở ra xem thì chưa sửa', () => {
    const d = new Draft();
    d.remember(field({ value: 'có sẵn' }));
    expect(d.dirty).toBe(false);
  });

  it('gõ thêm là đã sửa, xóa về như cũ là chưa sửa', () => {
    const d = new Draft();
    const f = field({ value: 'abc' });
    d.remember(f);
    f.value = 'abcd';
    expect(d.dirty).toBe(true);
    d.remember(f); // quay lại ô lần nữa không làm quên giá trị gốc
    f.value = 'abc';
    expect(d.dirty).toBe(false);
  });

  it('đánh dấu rồi bỏ đánh dấu là chưa sửa', () => {
    const d = new Draft();
    const f = field({ type: 'checkbox', checked: false });
    d.remember(f);
    f.checked = true;
    expect(d.dirty).toBe(true);
    f.checked = false;
    expect(d.dirty).toBe(false);
  });

  it('chọn ô khác trong nhóm rồi chọn lại ô cũ là chưa sửa', () => {
    const d = new Draft();
    const a = field({ type: 'radio', checked: true });
    const b = field({ type: 'radio', checked: false });
    [a, b].forEach((f) => d.remember(f));
    a.checked = false;
    b.checked = true;
    expect(d.dirty).toBe(true);
    a.checked = true;
    b.checked = false;
    expect(d.dirty).toBe(false);
  });

  it('ô tìm kiếm, ô chỉ đọc và ô chọn tệp không tính', () => {
    const d = new Draft();
    for (const f of [
      field({ type: 'search' }),
      field({ readOnly: true }),
      field({ type: 'file' }),
    ]) {
      d.remember(f);
      f.value = 'x';
    }
    expect(d.dirty).toBe(false);
  });

  it('gửi xong chuyển sang màn kết quả thì các ô cũ không còn tính', () => {
    const d = new Draft();
    const f = field();
    d.remember(f);
    f.value = 'x';
    d.setCustom('select', true);
    f.isConnected = false;
    expect(d.dirty).toBe(true);
    d.removeCustom('select');
    expect(d.dirty).toBe(false);
  });
});
