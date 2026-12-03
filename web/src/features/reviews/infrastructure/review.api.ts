// Đánh giá sản phẩm (UC-SOC-03, UC-SOC-05): GET /public/products/{id}/reviews (kèm summary — API 5.8),
// PUT / DELETE /reviews/{id}/helpful-vote, POST /reviews/{id}/reports (7.10), POST /me/reviews (7.9).
// Mock khi cờ `reviews` chưa có trong PUBLIC_REAL_API (plan 2026-11-28 C7 R07.01).
import { api, request } from '@/shared/api/http';
import { mockDelay, mockFail, paginatePage } from '@/shared/api/mock';
import { activityStore } from '@/shared/api/mock/activity';
import { env, isMocked } from '@/shared/config/env';
import { isPagePagination } from '@/shared/api/types';
import { matchesFilter, summarize } from '../domain/review.rules';
import type { ReportReason, ReviewFilter, ReviewPage } from '../domain/review.types';
import type { HelpfulStateDto, PublicReviewDto, PublicSummaryDto } from './review.dto';
import { filterQuery, fromApi, summaryFromApi, toReview } from './review.mapper';
import { reported, reviewDtos, setMockHelpful } from './review.mock';

export const REVIEW_PAGE_SIZE = 5;

const MOCK = isMocked('reviews');

const onServer = () => typeof window === 'undefined';
const baseUrl = () =>
  onServer() ? (env.INTERNAL_API_URL ?? env.PUBLIC_API_URL) : env.PUBLIC_API_URL;

export async function listReviews(
  productId: number,
  opts: { filter?: ReviewFilter; page?: number; size?: number } = {},
): Promise<ReviewPage> {
  const filter = opts.filter ?? 'all';
  const size = opts.size ?? REVIEW_PAGE_SIZE;
  if (MOCK) {
    await mockDelay();
    const all = reviewDtos(productId).map(toReview);
    const page = paginatePage(
      all.filter((r) => matchesFilter(r, filter)),
      { page: opts.page, size },
    );
    return { ...page, summary: summarize(all) };
  }
  // SSR gọi không token (trang công khai, cache được); trình duyệt gửi token để có is_helpful_by_me
  const res = await request<PublicReviewDto[]>(`/public/products/${productId}/reviews`, {
    auth: !onServer(),
    baseUrl: baseUrl(),
    query: { ...filterQuery(filter), page: opts.page ?? 1, size },
  });
  const pg = isPagePagination(res.pagination)
    ? res.pagination
    : { page: 1, size, total_items: res.data.length, total_pages: 1 };
  const summary = (res as { summary?: PublicSummaryDto }).summary;
  const items = res.data.map((d) => fromApi(d, productId));
  return { items, ...pg, summary: summary ? summaryFromApi(summary) : summarize(items) };
}

/** Bật / tắt "Hữu ích" (idempotent) — trả trạng thái mới. Cần đăng nhập. */
export async function setHelpful(
  reviewId: string,
  on: boolean,
): Promise<{ helpful: boolean; count: number | null }> {
  if (MOCK) {
    await mockDelay(150);
    return { helpful: setMockHelpful(reviewId, on), count: null };
  }
  const path = `/reviews/${encodeURIComponent(reviewId)}/helpful-vote`;
  const r = on ? await api.put<HelpfulStateDto>(path) : await api.delete<HelpfulStateDto>(path);
  return { helpful: r.is_helpful_by_me, count: r.helpful_count };
}

/** Báo cáo đánh giá vi phạm (chuyển bộ phận kiểm duyệt). Cần đăng nhập; đã báo cáo → 409 GNE-SOC-4093. */
export async function reportReview(
  reviewId: string,
  reason: ReportReason,
  note?: string,
): Promise<void> {
  if (MOCK) {
    await mockDelay(250);
    if (reported.has(reviewId)) mockFail('GNE-SOC-4093');
    reported.add(reviewId);
    return;
  }
  await api.post(`/reviews/${encodeURIComponent(reviewId)}/reports`, {
    reason,
    note: note?.trim() || undefined,
  });
}

/** Dữ liệu gửi đánh giá một dòng hàng (API_SPEC 7.9). */
export interface ReviewInput {
  orderId: number;
  orderItemId: number;
  rating: number;
  content: string;
  imageKeys: string[];
  videoKey: string | null;
  anonymous: boolean;
}

/** POST /me/reviews — +50 Điểm khi có ảnh / video; đã đánh giá → 409 GNE-SOC-4091. */
export async function createReview(
  input: ReviewInput,
): Promise<{ id: number; coinsAwarded: number }> {
  if (MOCK) {
    await mockDelay(400);
    const db = activityStore.get();
    if (db.reviews.some((r) => r.order_item_id === input.orderItemId)) mockFail('GNE-SOC-4091');
    const coins = input.imageKeys.length || input.videoKey ? 50 : 0;
    const id = 5500 + db.reviews.length + 1;
    activityStore.set({
      ...db,
      reviews: [
        ...db.reviews,
        {
          id,
          order_id: input.orderId,
          order_item_id: input.orderItemId,
          rating: input.rating,
          with_media: input.imageKeys.length > 0 || !!input.videoKey,
          coins_awarded: coins,
          created_at: new Date().toISOString(),
        },
      ],
    });
    return { id, coinsAwarded: coins };
  }
  const r = await api.post<{ id: number; coins_awarded: number }>('/me/reviews', {
    order_item_id: input.orderItemId,
    rating: input.rating,
    content: input.content,
    image_object_keys: input.imageKeys,
    video_object_key: input.videoKey,
    is_anonymous: input.anonymous,
  });
  return { id: r.id, coinsAwarded: r.coins_awarded };
}
