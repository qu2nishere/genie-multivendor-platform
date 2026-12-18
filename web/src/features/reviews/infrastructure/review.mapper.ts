import type { Review, ReviewFilter, ReviewSummary } from '../domain/review.types';
import { REVIEW_FILTERS } from '../domain/review.types';
import type { PublicReviewDto, PublicSummaryDto, ReviewDto, ReviewSummaryDto } from './review.dto';

export function toReview(d: ReviewDto): Review {
  return {
    id: d.id,
    productId: d.product_id,
    authorName: d.author_name,
    anonymous: d.is_anonymous,
    rating: d.rating,
    createdAt: d.created_at,
    variantLabel: d.variant_label,
    text: d.content,
    images: d.images,
    reply: d.seller_reply ? { text: d.seller_reply.content } : null,
    helpfulCount: d.helpful_count,
    helpfulByMe: d.helpful_by_me,
    verifiedPurchase: d.verified_purchase,
  };
}

export function toSummary(d: ReviewSummaryDto): ReviewSummary {
  const counts = Object.fromEntries(REVIEW_FILTERS.map((f) => [f, d.counts[f] ?? 0])) as Record<
    ReviewFilter,
    number
  >;
  return { average: d.average, total: d.total, counts };
}

/** API thật (5.8) → domain. Tên ẩn danh server đã che sẵn ("L***g") — maskName() ở UI giữ nguyên chuỗi này. */
export function fromApi(d: PublicReviewDto, productId: number): Review {
  return {
    id: String(d.id),
    productId,
    authorName: d.reviewer.display_name,
    anonymous: d.is_anonymous,
    rating: d.rating,
    createdAt: d.created_at,
    variantLabel: d.variant_name ?? '',
    text: d.content ?? '',
    images: d.media.filter((m) => m.type === 'IMAGE').map((m) => m.url),
    reply: d.shop_reply ? { text: d.shop_reply.content } : null,
    helpfulCount: d.helpful_count,
    helpfulByMe: d.is_helpful_by_me ?? false,
    verifiedPurchase: true,
  };
}

/** `summary` 5.8 → bộ đếm theo chip lọc (chip "Đã mua hàng" = ALL — mọi đánh giá đều từ đơn đã mua). */
export function summaryFromApi(d: PublicSummaryDto): ReviewSummary {
  const c = (k: string) => d.counts[k] ?? 0;
  return {
    average: d.rating_avg,
    total: d.rating_count,
    counts: {
      all: c('ALL'),
      '5': c('5'),
      '4': c('4'),
      '3': c('3'),
      img: c('WITH_MEDIA'),
      buy: c('ALL'),
    },
  };
}

/** Chip lọc → query của 5.8 (`rating`, `has_media`). */
export function filterQuery(f: ReviewFilter): { rating?: number; has_media?: boolean } {
  if (f === 'img') return { has_media: true };
  if (f === 'all' || f === 'buy') return {};
  return { rating: Number(f) };
}
