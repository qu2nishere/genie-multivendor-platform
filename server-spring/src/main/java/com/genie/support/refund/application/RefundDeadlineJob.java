// Hạn chót trả hàng — cron 15 phút (UC-SUP-01, 02; API 12.2; plan C8 D8, N5, U04.03)
package com.genie.support.refund.application;

import com.genie.common.security.ClientInfo;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.order.order.application.OrderReturnService;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Bốn mốc (ENTITY 8.1): shop im lặng 48 giờ → tự đồng ý theo phương án khách chọn (lý do lỗi hãng → chuyển sàn xác nhận); khách không bổ sung 48 giờ → đóng; khách
 * không khiếu nại 48 giờ sau khi shop từ chối → đóng; quá 7 ngày chưa gửi hàng hoàn → {@code RETURN_FAILED}. Mỗi yêu cầu một
 * transaction, khóa {@code FOR UPDATE SKIP LOCKED} (thao tác tay đang giữ → để lượt sau) và kiểm lại trong entity.
 */
@Component
public class RefundDeadlineJob {

    private static final Logger log = LoggerFactory.getLogger(RefundDeadlineJob.class);
    static final int BATCH_SIZE = 200;

    /** Số yêu cầu đã xử lý của một lượt. */
    public record Result(int autoApproved, int evidenceClosed, int rejectionClosed, int returnFailed) {
        public int total() {
            return autoApproved + evidenceClosed + rejectionClosed + returnFailed;
        }
    }

    private final RefundRequestRepository requests;
    private final RefundWorkflow workflow;
    private final OrderRefundFacade orders;
    private final RefundNotifier notifier;
    private final TransactionTemplate tx;
    private final Clock clock;

    public RefundDeadlineJob(RefundRequestRepository requests, RefundWorkflow workflow, OrderRefundFacade orders,
                             RefundNotifier notifier, PlatformTransactionManager txManager, Clock clock) {
        this.requests = requests;
        this.workflow = workflow;
        this.orders = orders;
        this.notifier = notifier;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    @Scheduled(cron = "${genie.refund.deadline-cron:0 */15 * * * *}", zone = "Asia/Ho_Chi_Minh")
    public void scheduled() {
        Result r = run();
        if (r.total() > 0) {
            log.info("Hạn chót trả hàng: tự đồng ý {}, đóng vì thiếu bằng chứng {}, đóng vì không khiếu nại {}, "
                    + "khách không gửi hàng {}", r.autoApproved(), r.evidenceClosed(), r.rejectionClosed(), r.returnFailed());
        }
    }

    /** Một lượt — công khai để test / công cụ dev gọi trực tiếp. */
    public Result run() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        int approved = each(requests.dueShopSilent(now, BATCH_SIZE), RefundStatus.REQUESTED, r -> {
            if (r.needsPlatformConfirmation()) {
                if (r.getShopResponseDueAt().isAfter(now)) {
                    return false;
                }
                workflow.askPlatformToConfirm(r, "SYSTEM");
                return true;
            }
            if (!r.autoApproveIfShopSilent(now)) {
                return false;
            }
            workflow.afterApproval(r, OrderReturnService.Actor.SYSTEM, null, ClientInfo.system());
            notifyCustomer(r, "APPROVED", "Yêu cầu trả hàng được tự động chấp thuận",
                    "Shop không phản hồi trong 48 giờ — yêu cầu " + r.displayCode() + " được chấp thuận.");
            return true;
        });
        int evidence = each(requests.dueEvidence(now.minusHours(48), BATCH_SIZE), RefundStatus.AWAITING_EVIDENCE,
                r -> close(r, r.closeIfEvidenceNotProvided(now), "EVIDENCE_TIMEOUT",
                        "Yêu cầu " + r.displayCode() + " đã đóng vì không bổ sung bằng chứng trong 48 giờ."));
        int rejection = each(requests.dueCustomerSilent(now.minusHours(48), BATCH_SIZE), RefundStatus.SHOP_REJECTED,
                r -> close(r, r.closeIfCustomerSilent(now), "REJECTION_ACCEPTED_BY_TIMEOUT",
                        "Yêu cầu " + r.displayCode() + " đã đóng vì không khiếu nại trong 48 giờ sau khi shop từ chối."));
        int failed = each(requests.dueReturnShipment(now, BATCH_SIZE), RefundStatus.AWAITING_RETURN_SHIPMENT,
                r -> close(r, r.failReturnIfOverdue(now), "RETURN_NOT_SHIPPED",
                        "Yêu cầu " + r.displayCode() + " đã đóng vì hàng hoàn chưa được gửi trong 7 ngày."));
        return new Result(approved, evidence, rejection, failed);
    }

    private boolean close(RefundRequest r, boolean changed, String reason, String body) {
        if (!changed) {
            return false;
        }
        workflow.closeWithoutRefund(r, OrderReturnService.Actor.SYSTEM, null, reason, ClientInfo.system());
        notifyCustomer(r, "CLOSED", "Yêu cầu trả hàng đã đóng", body);
        return true;
    }

    private void notifyCustomer(RefundRequest r, String action, String title, String body) {
        orders.find(r.getOrderId()).ifPresent(o -> notifier.updated(r, o, action, title, body));
    }

    private int each(List<Long> ids, RefundStatus expected, Function<RefundRequest, Boolean> step) {
        int done = 0;
        for (Long id : ids) {
            try {
                Boolean ok = tx.execute(s -> requests.lockIfFree(id, expected.name()).map(step).orElse(false));
                if (Boolean.TRUE.equals(ok)) {
                    done++;
                }
            } catch (RuntimeException e) {
                log.error("Hạn chót yêu cầu trả hàng {} lỗi, bỏ qua lượt này: {}", id, e.toString());
            }
        }
        return done;
    }
}
