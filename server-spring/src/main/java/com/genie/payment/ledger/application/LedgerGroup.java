// Một nhóm bút toán kép cân bằng (UC-PAY-06; ENTITY 6.7 f; plan C3 D13, E03.01)
package com.genie.payment.ledger.application;

import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Nhóm bút toán của một nghiệp vụ: cùng {@code referenceId}, Σ Nợ = Σ Có. Dòng số tiền 0 bị bỏ (vd đơn không dùng voucher
 * sàn); số âm bị từ chối. Tạo bằng {@link #of(String)} rồi {@link Builder#build()} — {@code build} ném
 * {@link IllegalStateException} khi lệch, nên một nhóm đã dựng được luôn cân.
 */
public final class LedgerGroup {

    /** Một dòng: đúng một trong hai {@code debit} / {@code credit} khác 0. */
    public record Line(FinancialEventType event, LedgerAccount account, BigDecimal debit, BigDecimal credit) {
    }

    private final String referenceId;
    private final Long orderId;
    private final Long vendorId;
    private final List<Line> lines;

    private LedgerGroup(String referenceId, Long orderId, Long vendorId, List<Line> lines) {
        this.referenceId = referenceId;
        this.orderId = orderId;
        this.vendorId = vendorId;
        this.lines = List.copyOf(lines);
    }

    public static Builder of(String referenceId) {
        return new Builder(referenceId);
    }

    public String referenceId() {
        return referenceId;
    }

    public Long orderId() {
        return orderId;
    }

    public Long vendorId() {
        return vendorId;
    }

    public List<Line> lines() {
        return lines;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public BigDecimal totalDebit() {
        return lines.stream().map(Line::debit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalCredit() {
        return lines.stream().map(Line::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static final class Builder {
        private final String referenceId;
        private Long orderId;
        private Long vendorId;
        private final List<Line> lines = new ArrayList<>();

        private Builder(String referenceId) {
            if (referenceId == null || referenceId.isBlank()) {
                throw new IllegalArgumentException("Bút toán phải có referenceId");
            }
            this.referenceId = referenceId;
        }

        public Builder order(Long id) {
            this.orderId = id;
            return this;
        }

        public Builder vendor(Long vendorUserId) {
            this.vendorId = vendorUserId;
            return this;
        }

        public Builder debit(FinancialEventType event, LedgerAccount account, BigDecimal amount) {
            return add(event, account, amount, true);
        }

        public Builder credit(FinancialEventType event, LedgerAccount account, BigDecimal amount) {
            return add(event, account, amount, false);
        }

        public Builder debit(FinancialEventType event, LedgerAccount account, long amount) {
            return debit(event, account, BigDecimal.valueOf(amount));
        }

        public Builder credit(FinancialEventType event, LedgerAccount account, long amount) {
            return credit(event, account, BigDecimal.valueOf(amount));
        }

        private Builder add(FinancialEventType event, LedgerAccount account, BigDecimal amount, boolean debit) {
            Objects.requireNonNull(event, "event");
            Objects.requireNonNull(account, "account");
            BigDecimal a = Objects.requireNonNull(amount, "amount").setScale(2, RoundingMode.UNNECESSARY);
            if (a.signum() < 0) {
                throw new IllegalArgumentException("Số tiền bút toán không được âm: " + account + " " + a);
            }
            if (a.signum() == 0) {
                return this;   // khoản không phát sinh (vd đơn không có voucher sàn)
            }
            BigDecimal zero = BigDecimal.ZERO.setScale(2);
            lines.add(new Line(event, account, debit ? a : zero, debit ? zero : a));
            return this;
        }

        /** Dựng nhóm; lệch Nợ / Có hoặc chỉ một vế → {@link IllegalStateException} (transaction gọi sẽ rollback). */
        public LedgerGroup build() {
            LedgerGroup g = new LedgerGroup(referenceId, orderId, vendorId, lines);
            if (g.isEmpty()) {
                return g;
            }
            if (g.totalDebit().compareTo(g.totalCredit()) != 0) {
                throw new IllegalStateException("Bút toán lệch (" + referenceId + "): Nợ " + g.totalDebit() + " ≠ Có "
                        + g.totalCredit());
            }
            return g;
        }
    }
}
