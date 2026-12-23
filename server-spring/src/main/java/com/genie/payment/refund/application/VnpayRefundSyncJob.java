// Đồng bộ lệnh hoàn VNPay còn chờ mỗi 15 phút (UC-SUP-04 ngoại lệ 1d; plan sửa sổ cái L02.05)
package com.genie.payment.refund.application;

import com.genie.payment.vnpay.domain.PaymentRefund;
import com.genie.payment.vnpay.domain.PaymentRefundRepository;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Lệnh VNPay {@code PENDING} tạo quá {@code genie.payment.vnpay.refund-sync-after} (mặc định 10 phút):
 * <ul>
 *   <li>đã gọi cổng ({@code attempts > 0}) mà chưa có kết quả → hỏi {@code querydr}, VNPay báo đã hoàn thì ghi nhận qua
 *   {@link RefundPaymentFacade#sync} (ghi đúng một lần — lệnh khóa dòng, đã {@code SUCCESS} thì bỏ qua);</li>
 *   <li>chưa gọi cổng lần nào (lượt gọi sau commit bị mất, vd máy chủ khởi động lại) → gọi cổng.</li>
 * </ul>
 * {@code created_at} là giờ hệ thống nên mốc tuổi tính theo giờ hệ thống.
 */
@Component
public class VnpayRefundSyncJob {

    private static final Logger log = LoggerFactory.getLogger(VnpayRefundSyncJob.class);
    static final int BATCH = 100;

    private final PaymentRefundRepository refunds;
    private final RefundPaymentFacade facade;
    private final Duration minAge;

    public VnpayRefundSyncJob(PaymentRefundRepository refunds, RefundPaymentFacade facade,
                              @Value("${genie.payment.vnpay.refund-sync-after:PT10M}") Duration minAge) {
        this.refunds = refunds;
        this.facade = facade;
        this.minAge = minAge;
    }

    @Scheduled(fixedDelayString = "${genie.payment.vnpay.refund-sync-interval:PT15M}", initialDelayString = "PT4M")
    public void scheduled() {
        int done = run(minAge);
        if (done > 0) {
            log.info("Đồng bộ được {} lệnh hoàn VNPay", done);
        }
    }

    /** Một lượt; trả số lệnh đã thành công sau lượt này. */
    public int run(Duration age) {
        int done = 0;
        for (Long id : refunds.findPendingGatewayIds(OffsetDateTime.now().minus(age), PageRequest.of(0, BATCH))) {
            try {
                PaymentRefund pr = refunds.findById(id).orElse(null);
                if (pr == null) {
                    continue;
                }
                boolean called = pr.getAttempts() != null && pr.getAttempts() > 0;
                if (!called && !Boolean.TRUE.equals(pr.getAutoExecute())) {
                    continue;   // lệnh cho dữ liệu cũ — chờ nhân viên bấm (S7)
                }
                RefundPaymentFacade.RefundView v = called ? facade.sync(id) : facade.executeGateway(id);
                if ("SUCCESS".equals(v.status())) {
                    done++;
                }
            } catch (RuntimeException e) {
                log.warn("Đồng bộ lệnh hoàn VNPay {} lỗi, để lượt sau: {}", id, e.toString());
            }
        }
        return done;
    }
}
