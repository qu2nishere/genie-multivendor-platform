// Đánh giá phía shop (API_SPEC 10.8; prototype VendorPages.jsx Reviews, ReviewCard, DIST).
export type ReviewTab = 'ALL' | 'UNREPLIED' | 'LOW_RATING';

export interface ShopReview {
  id: number;
  reviewer: { name: string; avatarUrl: string | null };
  rating: number;
  productName: string;
  variantName: string | null;
  content: string;
  images: string[];
  createdAt: string;
  reply: { content: string; repliedAt: string } | null;
  reportedByMe: boolean;
  /** false = đã bị kiểm duyệt viên ẩn (vẫn hiện ở Seller, không hiện trên trang sản phẩm). */
  isVisible: boolean;
  /** Cảm xúc PhoBERT (UC-AI-07) — chỉ shop / kiểm duyệt thấy; null = chưa phân tích. */
  sentiment: { label: 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE'; score: number } | null;
}

export interface ReviewStats {
  avg: number;
  count: number;
  distribution: Record<1 | 2 | 3 | 4 | 5, number>;
  counts: Record<ReviewTab, number>;
}
