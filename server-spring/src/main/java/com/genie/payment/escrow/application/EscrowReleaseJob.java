// Cron giải ngân ký quỹ mỗi 15 phút (UC-PAY-07; API 12.2; LLD 10; plan C3 D15, E07.01)
package com.genie.payment.escrow.application;

import com.genie.payment.escrow.domain.EscrowLedger;
import com.genie.payment.escrow.domain.EscrowLedgerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Chọn ký quỹ {@code HELD}, {@code release_eligible_at <= now}, đơn {@code COMPLETED} (lô {@value #BATCH_SIZE}); MỖI ký quỹ một
 * transaction, khóa {@code FOR UPDATE SKIP LOCKED} — {@link EscrowFacade#releaseNow} / instance khác đang giữ → để lượt sau,
 * nên hai lượt song song không cộng ví hai lần (N10). {@code FROZEN / DISPUTED / PENDING_FUNDING} không bao giờ được chọn.
 * Lỗi một ký quỹ (ví sai hash, sổ lệch) chỉ ghi log + để nguyên {@code HELD}.
 */
@Component
public class EscrowReleaseJob {

    private static final Logger log = LoggerFactory.getLogger(EscrowReleaseJob.class);
    static final int BATCH_SIZE = 100;
    static final int MAX_PER_RUN = 1000;
    public static final String TRIGGER = "CRON";

    private final EscrowLedgerRepository escrows;
    private final EscrowReleaser releaser;
    private final TransactionTemplate tx;
    private final Clock clock;

    public EscrowReleaseJob(EscrowLedgerRepository escrows, EscrowReleaser releaser, PlatformTransactionManager txManager,
                            Clock clock) {
        this.escrows = escrows;
        this.releaser = releaser;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${genie.payment.escrow-release-interval:PT15M}", initialDelayString = "PT2M")
    public void scheduled() {
        int done = run();
        if (done > 0) {
            log.info("Đã giải ngân {} ký quỹ vào ví shop", done);
        }
    }

    /** Giải ngân mọi ký quỹ tới hạn (tối đa {@value #MAX_PER_RUN} / lượt); trả số ký quỹ đã giải ngân. */
    public int run() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        int done = 0;
        int seen = 0;
        while (seen < MAX_PER_RUN) {
            List<Long> ids = escrows.findReleasableIds(now, BATCH_SIZE);
            if (ids.isEmpty()) {
                break;
            }
            int releasedInBatch = 0;
            for (Long id : ids) {
                seen++;
                try {
                    if (Boolean.TRUE.equals(tx.execute(s -> releaseOne(id, now)))) {
                        done++;
                        releasedInBatch++;
                    }
                } catch (RuntimeException e) {
                    log.error("Giải ngân ký quỹ {} lỗi, để lượt sau: {}", id, e.toString());
                }
            }
            if (ids.size() < BATCH_SIZE || releasedInBatch == 0) {
                break;   // hết ký quỹ tới hạn, hoặc cả lô đang bị khóa / lỗi
            }
        }
        return done;
    }

    boolean releaseOne(long escrowId, OffsetDateTime now) {
        EscrowLedger e = escrows.lockHeldSkipLocked(escrowId).orElse(null);
        if (e == null || !e.isReleasable(now)
                || (e.getVendorEntitledAt() == null && !escrows.isOrderCompleted(e.getOrderId()))) {
            return false;   // đang bị khóa / đã đổi trạng thái giữa lúc chọn và lúc khóa
        }
        releaser.release(e, now, TRIGGER);
        return true;
    }
}
