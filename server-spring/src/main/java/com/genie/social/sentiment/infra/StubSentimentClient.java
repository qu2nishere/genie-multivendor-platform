// Giả lập PhoBERT khi chưa chạy AI Worker (AI_WORKER_MODE=stub — máy dev / test; plan 2026-11-28 C7 D15)
package com.genie.social.sentiment.infra;

import com.genie.social.sentiment.application.SentimentClient;
import com.genie.social.sentiment.application.SentimentResultService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

/**
 * Chấm theo từ khóa (đếm từ tích cực / tiêu cực) rồi lưu qua {@link SentimentResultService} — cùng đường với callback thật,
 * chạy ngay trong luồng async của {@code SentimentDispatcher}. Model ghi {@value #MODEL} để phân biệt với PhoBERT.
 */
@Component
@ConditionalOnProperty(prefix = "genie.ai-worker", name = "mode", havingValue = "stub")
public class StubSentimentClient implements SentimentClient {

    public static final String MODEL = "stub-keyword-v1";
    private static final Logger log = LoggerFactory.getLogger(StubSentimentClient.class);

    static final List<String> NEGATIVE = List.of("tệ", "lỗi", "chậm", "hỏng", "kém", "thất vọng", "lừa", "vỡ", "kẹt",
            "không hài lòng", "dở", "chán", "giả", "rách", "bể", "hoàn tiền");
    static final List<String> POSITIVE = List.of("tốt", "đẹp", "hài lòng", "tuyệt", "nhanh", "ưng", "chất lượng", "xịn",
            "đáng tiền", "thích", "ổn", "hay", "chuẩn", "cảm ơn");

    private final SentimentResultService results;

    public StubSentimentClient(@Lazy SentimentResultService results) {
        this.results = results;
    }

    @Override
    public void analyze(long reviewId, String text) {
        Result r = classify(text);
        try {
            results.apply(reviewId, r.label(), r.score(), MODEL);
        } catch (RuntimeException e) {
            log.warn("Giả lập PhoBERT lỗi cho đánh giá {}: {}", reviewId, e.getMessage());
        }
    }

    public record Result(String label, BigDecimal score) {
    }

    /** Hàm thuần: âm > dương → NEGATIVE, dương > âm → POSITIVE, hòa → NEUTRAL; điểm tăng theo độ chênh. */
    public static Result classify(String text) {
        String t = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        int neg = count(t, NEGATIVE);
        int pos = count(t, POSITIVE);
        if (neg == pos) {
            return new Result("NEUTRAL", new BigDecimal("0.6500"));
        }
        int diff = Math.abs(neg - pos);
        BigDecimal score = BigDecimal.valueOf(Math.min(0.97, 0.7 + 0.1 * diff)).setScale(4, RoundingMode.HALF_UP);
        return new Result(neg > pos ? "NEGATIVE" : "POSITIVE", score);
    }

    private static int count(String t, List<String> words) {
        int n = 0;
        for (String w : words) {
            if (t.contains(w)) {
                n++;
            }
        }
        return n;
    }
}
