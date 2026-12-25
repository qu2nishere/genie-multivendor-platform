// Trang và bộ lọc của danh sách nằm trên URL (plan 2026-12-23 U04.01): tải lại hay gửi đường dẫn vẫn giữ nguyên. Giá trị
// mặc định không ghi lên URL; giá trị lạ trên URL coi như mặc định.

/** Mỗi bộ lọc: danh sách giá trị cho phép (phần tử đầu là mặc định), hoặc `null` = chữ tự do (mặc định ''). */
export type FilterSpec = Record<string, readonly string[] | null>;
export type FilterValues<S extends FilterSpec> = {
  [K in keyof S]: S[K] extends readonly (infer U)[] ? U : string;
};

const defaultOf = (allowed: readonly string[] | null): string => allowed?.[0] ?? '';

export function readPage(params: URLSearchParams, key = 'page'): number {
  const n = Number(params.get(key));
  return Number.isInteger(n) && n > 0 ? n : 1;
}

export function readFilters<S extends FilterSpec>(
  params: URLSearchParams,
  spec: S,
): FilterValues<S> {
  const out: Record<string, string> = {};
  for (const [key, allowed] of Object.entries(spec)) {
    const raw = params.get(key);
    out[key] = raw !== null && (!allowed || allowed.includes(raw)) ? raw : defaultOf(allowed);
  }
  return out as FilterValues<S>;
}

/** URL mới khi sang trang; trang 1 không ghi. Tham số khác giữ nguyên. */
export function withPage(params: URLSearchParams, page: number, key = 'page'): URLSearchParams {
  const next = new URLSearchParams(params);
  if (page > 1) next.set(key, String(page));
  else next.delete(key);
  return next;
}

/** URL mới khi đổi bộ lọc — luôn về trang 1. */
export function withFilters<S extends FilterSpec>(
  params: URLSearchParams,
  spec: S,
  patch: Partial<FilterValues<S>>,
  pageKey = 'page',
): URLSearchParams {
  const next = withPage(params, 1, pageKey);
  for (const [key, value] of Object.entries(patch) as [string, string | undefined][]) {
    if (value === undefined) continue;
    if (value === defaultOf(spec[key] ?? null)) next.delete(key);
    else next.set(key, value);
  }
  return next;
}

/** Tab và cách sắp xếp không phải bộ lọc: không tính là "đang lọc", không bị nút "Xóa bộ lọc" đụng tới. */
const VIEW_KEYS = ['tab', 'sort'];
const filterKeys = (spec: FilterSpec) => Object.keys(spec).filter((k) => !VIEW_KEYS.includes(k));

/** Có bộ lọc nào khác mặc định. */
export const isFiltered = <S extends FilterSpec>(filters: FilterValues<S>, spec: S): boolean =>
  filterKeys(spec).some((k) => filters[k] !== defaultOf(spec[k] ?? null));

/** Đưa mọi bộ lọc về mặc định (giữ tab, cách sắp xếp). */
export const clearedFilters = <S extends FilterSpec>(spec: S): Partial<FilterValues<S>> =>
  Object.fromEntries(filterKeys(spec).map((k) => [k, defaultOf(spec[k] ?? null)])) as Partial<
    FilterValues<S>
  >;

/** Trang đang xem không còn (vừa duyệt xong dòng cuối) → trang cuối còn dữ liệu; `null` = đang đúng chỗ. */
export const stepBack = (page: number, totalPages: number): number | null =>
  page > Math.max(1, totalPages) ? Math.max(1, totalPages) : null;
