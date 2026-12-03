// Gửi đánh giá tới AI Worker thật — POST {AI_WORKER_URL}/sentiment (UC-AI-07 b1; API_SPEC 12.1; plan 2026-11-28 C7 D15)
package com.genie.social.sentiment.infra;

import com.genie.common.ai.AiWorkerHttpClient;
import com.genie.common.ai.AiWorkerProperties;
import com.genie.social.sentiment.application.SentimentClient;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Body {@code {review_id, text, callback_url}} + header {@code X-Internal-Token} (do {@link AiWorkerHttpClient} gắn); chờ
 * {@code 202} (timeout đọc 10 giây). Hợp đồng chốt cùng plan AI Worker [6] Z00.03.
 */
@Component
@ConditionalOnProperty(prefix = "genie.ai-worker", name = "mode", havingValue = "http", matchIfMissing = true)
public class HttpSentimentClient implements SentimentClient {

    private final AiWorkerHttpClient http;
    private final AiWorkerProperties aiWorker;

    public HttpSentimentClient(AiWorkerHttpClient http, AiWorkerProperties aiWorker) {
        this.http = http;
        this.aiWorker = aiWorker;
    }

    @Override
    public void analyze(long reviewId, String text) {
        http.post("/sentiment", body(reviewId, text, aiWorker.callbackBaseUrl()));
    }

    /** Chỉ {@code review_id} + chữ + địa chỉ gọi lại — không dữ liệu cá nhân của khách (N4). */
    static Map<String, Object> body(long reviewId, String text, String callbackBase) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("review_id", reviewId);
        body.put("text", text);
        body.put("callback_url", callbackBase.replaceAll("/+$", "") + "/api/v1/internal/reviews/" + reviewId + "/sentiment");
        return body;
    }
}
