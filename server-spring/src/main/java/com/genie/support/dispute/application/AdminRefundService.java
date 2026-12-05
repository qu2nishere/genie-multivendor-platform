// Admin thao tác lệnh hoàn: đồng bộ VNPay, thử lại 🔁, xác nhận chuyển khoản tay (UC-SUP-04; API 11.4; plan C8 D10, D11)
package com.genie.support.dispute.application;

import com.genie.common.idempotency.IdempotencyStore;
import com.genie.payment.refund.application.RefundPaymentFacade;
import com.genie.support.refund.application.RefundQueries;
import com.genie.support.refund.application.RefundViews;
import org.springframework.stereotype.Service;

/**
 * Gọi cổng ngoài transaction (N4) — {@link RefundPaymentFacade} tự mở transaction ngắn trước / sau khi gọi. Hoàn xong →
 * support ghi nhận yêu cầu / đơn / ký quỹ trong cùng transaction ghi lệnh (sự kiện đồng bộ).
 */
@Service
public class AdminRefundService {

    static final String RETRY_SCOPE = "refund-retry";

    private final RefundPaymentFacade payments;
    private final RefundQueries queries;
    private final IdempotencyStore idempotency;

    public AdminRefundService(RefundPaymentFacade payments, RefundQueries queries, IdempotencyStore idempotency) {
        this.payments = payments;
        this.queries = queries;
        this.idempotency = idempotency;
    }

    public RefundViews.RefundBlock sync(long paymentRefundId) {
        payments.sync(paymentRefundId);
        return queries.refundBlock(paymentRefundId);
    }

    /** 🔁 — cùng {@code Idempotency-Key} → không gọi cổng lần hai, trả trạng thái hiện tại. */
    public RefundViews.RefundBlock retry(long staffId, long paymentRefundId, String key) {
        if (idempotency.begin(RETRY_SCOPE, staffId, key).isPresent()) {
            return queries.refundBlock(paymentRefundId);
        }
        try {
            payments.retry(paymentRefundId);
            idempotency.complete(RETRY_SCOPE, staffId, key, String.valueOf(paymentRefundId));
        } catch (RuntimeException e) {
            idempotency.abort(RETRY_SCOPE, staffId, key);
            throw e;
        }
        return queries.refundBlock(paymentRefundId);
    }

    public RefundViews.RefundBlock markTransferred(long paymentRefundId, String bankReference) {
        payments.confirmManual(paymentRefundId, bankReference);
        return queries.refundBlock(paymentRefundId);
    }
}
