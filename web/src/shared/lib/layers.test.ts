import { describe, expect, it, vi } from 'vitest';
import { escapeTarget, isInLayerAbove, outsideTargets, type Layer } from './layers';

/** Lớp giả: `inside` là các phần tử thuộc lớp. */
const layer = (inside: unknown[], floating = true): Layer => ({
  contains: (n) => inside.includes(n),
  onEscape: vi.fn(),
  ...(floating ? { onOutside: vi.fn() } : {}),
});
const node = (name: string) => ({ name }) as unknown as Node;

describe('ngăn xếp lớp nổi', () => {
  const inDialog = node('ô nhập');
  const inList = node('mục');
  const page = node('nền trang');
  const dialog = layer([inDialog], false);
  const list = layer([inList]);

  it('Esc chỉ tới lớp trên cùng', () => {
    expect(escapeTarget([dialog, list], false)).toBe(list);
    expect(escapeTarget([dialog], false)).toBe(dialog);
    expect(escapeTarget([], false)).toBeNull();
  });

  it('phím đã được xử lý thì không đóng gì thêm', () => {
    expect(escapeTarget([dialog, list], true)).toBeNull();
  });

  it('bấm vào mục trong danh sách không bị coi là bấm ra ngoài', () => {
    expect(outsideTargets([dialog, list], inList)).toEqual([]);
  });

  it('bấm ra ngoài danh sách chỉ đóng danh sách, không đụng tới hộp thoại', () => {
    expect(outsideTargets([dialog, list], inDialog)).toEqual([list]);
    expect(outsideTargets([dialog, list], page)).toEqual([list]);
  });

  it('danh sách mở từ trong bảng nhỏ: bấm vào bảng chỉ đóng danh sách, bấm ra trang thì đóng cả hai', () => {
    const inPanel = node('bảng');
    const panel = layer([inPanel]);
    expect(outsideTargets([panel, list], inPanel)).toEqual([list]);
    expect(outsideTargets([panel, list], page)).toEqual([list, panel]);
  });
});

describe('isInLayerAbove', () => {
  const inPage = node('trang');
  const inDialog = node('hộp dưới');
  const inConfirm = node('hộp hỏi lại');
  const inList = node('mục');
  const stack = [layer([inDialog], false), layer([inConfirm], false), layer([inList])];

  it('hộp dưới nhường cho hộp và danh sách mở sau nó', () => {
    expect(isInLayerAbove(inDialog, inConfirm, stack)).toBe(true);
    expect(isInLayerAbove(inDialog, inList, stack)).toBe(true);
  });

  it('hộp trên cùng không nhường cho hộp dưới hay cho trang', () => {
    expect(isInLayerAbove(inConfirm, inDialog, stack)).toBe(false);
    expect(isInLayerAbove(inConfirm, inPage, stack)).toBe(false);
    expect(isInLayerAbove(inDialog, null, stack)).toBe(false);
  });
});
