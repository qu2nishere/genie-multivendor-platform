import { useInfiniteQuery, type InfiniteData, type QueryKey } from '@tanstack/react-query';
import { useMemo } from 'react';
import type { CursorPage } from '@/shared/api/types';

/** Đưa vào `<LoadMore more={…} />`. */
export interface MoreState {
  has: boolean;
  loading: boolean;
  load: () => void;
}

/** Danh sách của khách: tải từng đoạn bằng con trỏ, nút "Xem thêm" (plan 2026-12-23 U04.06). */
export function useCursorList<R extends CursorPage<unknown>>(o: {
  queryKey: QueryKey;
  queryFn: (cursor: string | null) => Promise<R>;
  enabled?: boolean;
  staleTime?: number;
  refetchInterval?: number | false;
  /** Giữ dòng cũ khi `queryKey` đổi. */
  keepPrevious?: boolean;
}) {
  const query = useInfiniteQuery<R, Error, InfiniteData<R>, QueryKey, string | null>({
    queryKey: o.queryKey,
    queryFn: ({ pageParam }) => o.queryFn(pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => (last.has_more ? last.next_cursor : null),
    enabled: o.enabled,
    staleTime: o.staleTime,
    refetchInterval: o.refetchInterval,
    placeholderData: o.keepPrevious ? (prev) => prev : undefined,
  });
  const pages = query.data?.pages;
  const items = useMemo(() => pages?.flatMap((p): R['items'][number][] => p.items), [pages]);
  const more: MoreState = {
    has: query.hasNextPage,
    loading: query.isFetchingNextPage,
    load: () => void query.fetchNextPage(),
  };
  return { query, items, first: pages?.[0], more };
}
