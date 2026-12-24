import { keepPreviousData, useQuery, type UseQueryResult } from '@tanstack/react-query';
import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import type { PageRequest } from '@/shared/api/types';
import {
  clearedFilters,
  isFiltered,
  readFilters,
  readPage,
  stepBack,
  withFilters,
  withPage,
  type FilterSpec,
  type FilterValues,
} from '@/shared/lib/pageParams';

/** Số dòng một trang của bảng quản trị và bảng của shop (plan 2026-12-23 mục 3.4). */
export const TABLE_PAGE_SIZE = 20;

interface PagedData {
  items: unknown[];
  size: number;
  total_items: number;
  total_pages: number;
}

/** Đưa thẳng vào `<TablePager {...pager} unit=… />`. */
export interface PagerState {
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  onChange: (page: number) => void;
}

export interface PagedQuery<R, S extends FilterSpec> {
  query: UseQueryResult<R>;
  filters: FilterValues<S>;
  /** Đổi bộ lọc — luôn về trang 1. */
  setFilters: (patch: Partial<FilterValues<S>>) => void;
  /** Đang có bộ lọc khác mặc định (không tính tab, cách sắp xếp). */
  filtered: boolean;
  clearFilters: () => void;
  /** `null` khi chưa có dữ liệu hoặc danh sách trống. */
  pager: PagerState | null;
}

/** Bộ lọc nằm trên URL cho danh sách không có số trang ("Tải thêm" theo con trỏ). */
export function useUrlFilters<const S extends FilterSpec>(spec: S, pageKey = 'page') {
  const [params, setParams] = useSearchParams();
  const filters = readFilters(params, spec);
  const setFilters = (patch: Partial<FilterValues<S>>) =>
    setParams((p) => withFilters(p, spec, patch, pageKey), { replace: true });
  return {
    filters,
    setFilters,
    filtered: isFiltered(filters, spec),
    clearFilters: () => setFilters(clearedFilters(spec)),
  };
}

/**
 * Danh sách có số trang, trang và bộ lọc nằm trên URL (plan 2026-12-23 U04.01). Giữ dòng cũ trong lúc tải trang mới; trang
 * đang xem không còn dữ liệu (vừa duyệt xong dòng cuối) thì lùi về trang cuối còn dữ liệu.
 */
export function usePagedQuery<
  R extends PagedData,
  const S extends FilterSpec = Record<never, never>,
>(o: {
  queryKey: readonly unknown[];
  queryFn: (req: PageRequest & { filters: FilterValues<S> }) => Promise<R>;
  filters?: S;
  size?: number;
  /** `false` = khoan gọi API (bộ lọc đang sai). */
  enabled?: boolean;
  /** Tên tham số trang trên URL — đổi khi một màn có hai danh sách. */
  pageKey?: string;
}): PagedQuery<R, S> {
  const { size = TABLE_PAGE_SIZE, pageKey = 'page' } = o;
  const spec = (o.filters ?? {}) as S;
  const [params, setParams] = useSearchParams();
  const page = readPage(params, pageKey);
  const { filters, setFilters, filtered, clearFilters } = useUrlFilters(spec, pageKey);
  const query = useQuery({
    enabled: o.enabled,
    queryKey: [...o.queryKey, { page, size, ...filters }],
    queryFn: () => o.queryFn({ page, size, filters }),
    placeholderData: keepPreviousData,
  });

  const totalPages = query.isPlaceholderData ? null : (query.data?.total_pages ?? null);
  const back = totalPages === null ? null : stepBack(page, totalPages);
  useEffect(() => {
    if (back !== null) setParams((p) => withPage(p, back, pageKey), { replace: true });
  }, [back, pageKey, setParams]);

  const data = query.data;
  return {
    query,
    filters,
    setFilters,
    filtered,
    clearFilters,
    pager: data?.total_items
      ? {
          page,
          size: data.size,
          totalItems: data.total_items,
          totalPages: data.total_pages,
          onChange: (n) => {
            setParams((p) => withPage(p, n, pageKey), { replace: true });
            document.querySelector('main')?.scrollIntoView({ block: 'start' });
          },
        }
      : null,
  };
}

/** Ô tìm kiếm ghi lên URL sau khi ngừng gõ 250 ms; URL đổi từ nơi khác thì ô đổi theo. */
export function useSearchText(
  value: string,
  commit: (text: string) => void,
): [string, (text: string) => void] {
  const [text, setText] = useState(value);
  const sent = useRef(value);
  const latest = useRef(commit);
  useEffect(() => {
    latest.current = commit;
  });
  useEffect(() => {
    if (value === sent.current) return;
    sent.current = value;
    setText(value);
  }, [value]);
  useEffect(() => {
    const q = text.trim();
    if (q === sent.current) return;
    const id = setTimeout(() => {
      sent.current = q;
      latest.current(q);
    }, 250);
    return () => clearTimeout(id);
  }, [text]);
  return [text, setText];
}
