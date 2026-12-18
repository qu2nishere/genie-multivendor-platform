package com.genie.support;

import com.genie.social.sentiment.application.SentimentClient;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thay PhoBERT / AI Worker trong test (plan 2026-11-28 C7 R06.05 — tiền lệ {@link FakeKycVerificationClient}): ghi lại yêu cầu,
 * không tự trả kết quả — test gọi callback {@code PATCH /internal/reviews/{id}/sentiment}. {@link #failTimes(int)} giả lập AI
 * Worker lỗi n lần đầu.
 */
public class FakeSentimentClient implements SentimentClient {

    public record Request(long reviewId, String text) {
    }

    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private final AtomicInteger failures = new AtomicInteger();
    private final AtomicInteger attempts = new AtomicInteger();

    @Override
    public void analyze(long reviewId, String text) {
        attempts.incrementAndGet();
        if (failures.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new IllegalStateException("AI Worker giả lập đang lỗi");
        }
        requests.add(new Request(reviewId, text));
    }

    public void failTimes(int n) {
        failures.set(n);
    }

    public List<Request> requests() {
        return requests;
    }

    public int attempts() {
        return attempts.get();
    }

    public void clear() {
        requests.clear();
        failures.set(0);
        attempts.set(0);
    }
}
