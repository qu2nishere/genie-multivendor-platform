import { describe, expect, it } from 'vitest';
import { filterQuery, fromApi, summaryFromApi } from './review.mapper';

describe('review.mapper (API 5.8 — plan C7 R07.05)', () => {
  it('đổi đánh giá API sang domain, chỉ lấy ảnh vào images', () => {
    const r = fromApi(
      {
        id: 5512,
        reviewer: { display_name: 'L***g', avatar_url: null },
        is_anonymous: true,
        rating: 5,
        variant_name: 'Đen / Tiêu chuẩn',
        content: 'Chống ồn tốt',
        media: [
          { type: 'IMAGE', url: 'https://cdn/x.jpg' },
          { type: 'VIDEO', url: 'https://cdn/v.mp4' },
        ],
        created_at: '2026-05-15T20:11:00+07:00',
        helpful_count: 21,
        is_helpful_by_me: null,
        shop_reply: { content: 'Cảm ơn', replied_at: '2026-05-16T09:00:00+07:00' },
      },
      18,
    );
    expect(r).toMatchObject({
      id: '5512',
      productId: 18,
      authorName: 'L***g',
      anonymous: true,
      images: ['https://cdn/x.jpg'],
      reply: { text: 'Cảm ơn' },
      helpfulByMe: false,
      verifiedPurchase: true,
    });
  });

  it('summary → bộ đếm theo chip lọc', () => {
    const s = summaryFromApi({
      rating_avg: 4.8,
      rating_count: 10,
      counts: { ALL: 10, '5': 7, '4': 2, '3': 1, '2': 0, '1': 0, WITH_MEDIA: 3 },
    });
    expect(s).toEqual({
      average: 4.8,
      total: 10,
      counts: { all: 10, '5': 7, '4': 2, '3': 1, img: 3, buy: 10 },
    });
  });

  it('chip lọc → query', () => {
    expect(filterQuery('all')).toEqual({});
    expect(filterQuery('buy')).toEqual({});
    expect(filterQuery('img')).toEqual({ has_media: true });
    expect(filterQuery('4')).toEqual({ rating: 4 });
  });
});
