// Dạng dữ liệu đánh giá: ReviewDto = bản mock (prototype); PublicReviewDto = API thật (API_SPEC 5.8 — plan C7 R07.01).
export interface ReviewDto {
  id: string;
  product_id: number;
  author_name: string;
  is_anonymous: boolean;
  rating: number;
  created_at: string;
  variant_label: string;
  content: string;
  images: string[];
  seller_reply: { content: string } | null;
  helpful_count: number;
  helpful_by_me: boolean;
  verified_purchase: boolean;
}

export interface ReviewSummaryDto {
  average: number;
  total: number;
  counts: Record<string, number>;
}

/** Một đánh giá của `GET /public/products/{id}/reviews` (API_SPEC 5.8). */
export interface PublicReviewDto {
  id: number;
  reviewer: { display_name: string; avatar_url: string | null };
  is_anonymous: boolean;
  rating: number;
  variant_name: string | null;
  content: string | null;
  media: { type: 'IMAGE' | 'VIDEO'; url: string }[];
  created_at: string;
  helpful_count: number;
  is_helpful_by_me: boolean | null;
  shop_reply: { content: string; replied_at: string } | null;
}

/** `summary` của 5.8 — `counts` gồm ALL, 5..1, WITH_MEDIA. */
export interface PublicSummaryDto {
  rating_avg: number;
  rating_count: number;
  counts: Record<string, number>;
}

/** `PUT / DELETE /reviews/{id}/helpful-vote`. */
export interface HelpfulStateDto {
  helpful_count: number;
  is_helpful_by_me: boolean;
}
