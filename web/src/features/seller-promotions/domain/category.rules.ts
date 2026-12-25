// Ô chọn ngành dạng cây của form voucher (policy 4.2; plan 2026-12-23 rà soát F03): ngành cha gồm mọi ngành con, ngành con
// không lan lên cha. Chỉ gửi mã ngành cao nhất được chọn. Hàm thuần — không biết React.
import { slugify } from '@/shared/lib/slug';

/** Giới hạn của server (API 10.7). */
export const MAX_CATEGORIES = 20;
export const MAX_EXCLUDED_CATEGORIES = 50;

export interface PickCategory {
  id: number;
  name: string;
  parentId: number | null;
}

export interface CategoryRow {
  id: number;
  name: string;
  /** 0 = ngành gốc. */
  depth: number;
  /** Mã các ngành phía trên, từ gốc xuống. */
  ancestors: number[];
  /** "Điện tử › Điện thoại". */
  path: string;
}

/** Danh sách phẳng bất kỳ thứ tự → các dòng theo cây (cha đứng ngay trước con). Con không thấy cha thì coi như gốc. */
export function categoryRows(list: readonly PickCategory[]): CategoryRow[] {
  const known = new Set(list.map((c) => c.id));
  const children = new Map<number | null, PickCategory[]>();
  for (const c of list) {
    const parent = c.parentId !== null && known.has(c.parentId) ? c.parentId : null;
    children.set(parent, [...(children.get(parent) ?? []), c]);
  }
  const walk = (parent: number | null, up: CategoryRow | null): CategoryRow[] =>
    (children.get(parent) ?? []).flatMap((c) => {
      const row: CategoryRow = {
        id: c.id,
        name: c.name,
        depth: up ? up.depth + 1 : 0,
        ancestors: up ? [...up.ancestors, up.id] : [],
        path: up ? `${up.path} › ${c.name}` : c.name,
      };
      return [row, ...walk(c.id, row)];
    });
  return walk(null, null);
}

/** Ngành cha đang được chọn đã gồm dòng này; undefined = không có. */
export const coveredBy = (row: CategoryRow, selected: readonly number[]): number | undefined =>
  row.ancestors.find((a) => selected.includes(a));

/** Bấm một ngành: bỏ chọn, hoặc chọn và gộp các ngành con đã chọn trước đó vào nó. */
export function toggleCategory(
  rows: readonly CategoryRow[],
  selected: readonly number[],
  id: number,
): number[] {
  if (selected.includes(id)) return selected.filter((x) => x !== id);
  const under = new Set(rows.filter((r) => r.ancestors.includes(id)).map((r) => r.id));
  return [...selected.filter((x) => !under.has(x)), id];
}

/** Lọc theo tên, không phân biệt dấu và hoa thường; giữ ngành cha để còn thấy vị trí trong cây. */
export function searchCategories(rows: readonly CategoryRow[], q: string): CategoryRow[] {
  const s = slugify(q);
  if (!s) return [...rows];
  const keep = new Set<number>();
  for (const r of rows)
    if (slugify(r.name).includes(s)) [r.id, ...r.ancestors].forEach((x) => keep.add(x));
  return rows.filter((r) => keep.has(r.id));
}

/**
 * Ngành loại trừ được: phạm vi "tất cả" → mọi ngành; phạm vi theo ngành → chỉ ngành nằm dưới ngành đang chọn (loại trừ chính
 * nó hoặc cha của nó thì voucher không còn món nào — server trả 422 OVERLAP).
 */
export const excludableRows = (
  rows: readonly CategoryRow[],
  scope: 'ALL' | 'CATEGORY' | 'PRODUCT',
  chosen: readonly number[],
): CategoryRow[] =>
  scope === 'ALL'
    ? [...rows]
    : scope === 'CATEGORY'
      ? rows.filter((r) => !chosen.includes(r.id) && coveredBy(r, chosen) !== undefined)
      : [];

/** Bỏ các ngành loại trừ không còn nằm dưới ngành áp dụng. Ngành đang ẩn (không có trong cây) giữ nguyên. */
export function pruneExcluded(
  rows: readonly CategoryRow[],
  scope: 'ALL' | 'CATEGORY' | 'PRODUCT',
  chosen: readonly number[],
  excluded: readonly number[],
): number[] {
  const ok = new Set(excludableRows(rows, scope, chosen).map((r) => r.id));
  const known = new Set(rows.map((r) => r.id));
  return excluded.filter((id) => ok.has(id) || !known.has(id));
}

/** Ngành đã lưu trong voucher nhưng không còn hiện ở cây (đã ẩn hoặc đã xóa). */
export const hiddenIds = (rows: readonly CategoryRow[], selected: readonly number[]): number[] =>
  selected.filter((id) => !rows.some((r) => r.id === id));

/** Dữ liệu câu xác nhận: ngành áp dụng và ngành cha trực tiếp KHÔNG được áp dụng. */
export function scopeSummary(
  rows: readonly CategoryRow[],
  chosen: readonly number[],
): { names: string[]; parents: string[] } {
  const byId = new Map(rows.map((r) => [r.id, r]));
  const picked = chosen.map((id) => byId.get(id)).filter((r): r is CategoryRow => !!r);
  const parents = new Set<string>();
  for (const r of picked) {
    const p = byId.get(r.ancestors[r.ancestors.length - 1]);
    if (p && !chosen.includes(p.id) && coveredBy(p, chosen) === undefined) parents.add(p.name);
  }
  return { names: picked.map((r) => r.name), parents: [...parents] };
}
