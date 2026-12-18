// Cổng gửi đánh giá cho PhoBERT (UC-AI-07 b1; API_SPEC 12.1; plan 2026-11-28 C7 R06.01, D15)
package com.genie.social.sentiment.application;

/**
 * Cài đặt: {@code HttpSentimentClient} ({@code genie.ai-worker.mode = http}) gọi {@code POST {AI_WORKER_URL}/sentiment} và chờ
 * {@code 202} — kết quả về sau qua {@code PATCH /internal/reviews/{id}/sentiment}; {@code StubSentimentClient}
 * ({@code stub}) chấm bằng từ khóa ngay trong backend. Lỗi gửi → ném ngoại lệ để {@link SentimentDispatcher} thử lại.
 * Chỉ gửi {@code review_id} + chữ — không tên / email / SĐT khách (N4).
 */
public interface SentimentClient {

    void analyze(long reviewId, String text);
}
