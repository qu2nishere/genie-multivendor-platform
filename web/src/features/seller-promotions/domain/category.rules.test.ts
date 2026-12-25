import { describe, expect, it } from 'vitest';
import {
  categoryRows,
  coveredBy,
  excludableRows,
  hiddenIds,
  pruneExcluded,
  scopeSummary,
  searchCategories,
  toggleCategory,
} from './category.rules';

// Điện tử (1) > Điện thoại (11) > Android (111); Điện tử > Laptop (12); Thời trang (2)
const rows = categoryRows([
  { id: 111, name: 'Android', parentId: 11 },
  { id: 1, name: 'Điện tử', parentId: null },
  { id: 2, name: 'Thời trang', parentId: null },
  { id: 11, name: 'Điện thoại', parentId: 1 },
  { id: 12, name: 'Laptop', parentId: 1 },
]);
const ids = (r: { id: number }[]) => r.map((x) => x.id);

describe('cây ngành của form voucher', () => {
  it('xếp cha trước con, đủ 3 cấp, có đường dẫn', () => {
    expect(ids(rows)).toEqual([1, 11, 111, 12, 2]);
    expect(rows[2]).toMatchObject({
      depth: 2,
      ancestors: [1, 11],
      path: 'Điện tử › Điện thoại › Android',
    });
  });

  it('con không thấy cha (cha bị ẩn) thì thành gốc, không mất', () => {
    expect(categoryRows([{ id: 5, name: 'Lạc', parentId: 99 }])[0].depth).toBe(0);
  });

  it('chọn con không chọn cha; chọn cha thì gộp con', () => {
    expect(toggleCategory(rows, [], 11)).toEqual([11]);
    expect(toggleCategory(rows, [111, 12, 2], 1)).toEqual([2, 1]);
    expect(toggleCategory(rows, [11, 2], 11)).toEqual([2]);
  });

  it('ngành con của ngành đã chọn được tính là đã gồm, cha thì không', () => {
    expect(coveredBy(rows[2], [11])).toBe(11);
    expect(coveredBy(rows[0], [11])).toBeUndefined();
  });

  it('tìm không dấu và giữ ngành cha', () => {
    expect(ids(searchCategories(rows, 'dien thoai'))).toEqual([1, 11]);
    expect(ids(searchCategories(rows, 'ANDROID'))).toEqual([1, 11, 111]);
    expect(searchCategories(rows, '  ')).toHaveLength(5);
  });

  it('chỉ loại trừ được ngành nằm dưới ngành áp dụng', () => {
    expect(ids(excludableRows(rows, 'CATEGORY', [1]))).toEqual([11, 111, 12]);
    expect(ids(excludableRows(rows, 'CATEGORY', [11]))).toEqual([111]);
    expect(excludableRows(rows, 'CATEGORY', [111])).toEqual([]);
    expect(excludableRows(rows, 'ALL', [])).toHaveLength(5);
    expect(excludableRows(rows, 'PRODUCT', [])).toEqual([]);
  });

  it('đổi ngành áp dụng thì bỏ loại trừ không còn hợp lệ, giữ ngành đang ẩn', () => {
    expect(pruneExcluded(rows, 'CATEGORY', [11], [111, 12, 777])).toEqual([111, 777]);
    expect(pruneExcluded(rows, 'ALL', [], [11, 12])).toEqual([11, 12]);
    expect(hiddenIds(rows, [11, 777])).toEqual([777]);
  });

  it('câu xác nhận nêu ngành cha không được áp dụng', () => {
    expect(scopeSummary(rows, [11])).toEqual({ names: ['Điện thoại'], parents: ['Điện tử'] });
    expect(scopeSummary(rows, [1])).toEqual({ names: ['Điện tử'], parents: [] });
    expect(scopeSummary(rows, [11, 12])).toEqual({
      names: ['Điện thoại', 'Laptop'],
      parents: ['Điện tử'],
    });
  });
});
