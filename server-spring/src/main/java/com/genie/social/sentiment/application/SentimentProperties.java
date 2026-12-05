// Cấu hình genie.sentiment.* (UC-AI-07 ngoại lệ; plan 2026-11-28 C7 D16, D17)
package com.genie.social.sentiment.application;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param retryDelays   chờ trước mỗi lần thử lại khi gửi AI Worker lỗi (mặc định 2 / 8 / 30 giây — UC-AI-07)
 * @param minScore      độ tin cậy tối thiểu để tính vào thống kê của shop (0,6 — LLD 9.8)
 * @param rescanWindow  đánh giá tạo trong khoảng này mới được quét lại (24 giờ)
 * @param rescanMinAge  bỏ qua đánh giá quá mới — lần gửi đầu còn đang chạy (2 phút)
 * @param rescanBatch   số đánh giá mỗi lượt quét
 * @param statsTtl      thời gian cache thống kê cảm xúc của shop (10 phút)
 */
@ConfigurationProperties(prefix = "genie.sentiment")
public record SentimentProperties(
        @DefaultValue({"PT2S", "PT8S", "PT30S"}) List<Duration> retryDelays,
        @DefaultValue("0.6") double minScore,
        @DefaultValue("PT24H") Duration rescanWindow,
        @DefaultValue("PT2M") Duration rescanMinAge,
        @DefaultValue("50") int rescanBatch,
        @DefaultValue("PT10M") Duration statsTtl) {
}
