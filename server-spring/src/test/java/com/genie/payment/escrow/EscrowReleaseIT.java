package com.genie.payment.escrow;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.payment.PaymentTestSupport;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.escrow.application.EscrowReleaseJob;
import com.genie.payment.wallet.application.WalletHasher;
import com.genie.payment.wallet.application.WalletPoster;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** UC-PAY-07 — giải ngân ký quỹ: ví +net, sổ ví, hash, sổ cái về 0, nhật ký, thông báo; trạng thái bị chặn (plan C3 E07.03). */
class EscrowReleaseIT extends PaymentTestSupport {

    @Autowired
    EscrowReleaseJob job;
    @Autowired
    EscrowFacade facade;
    @Autowired
    WalletHasher hasher;
    @Autowired
    PlatformTransactionManager txManager;
    @Autowired
    WalletPoster wallets;

    /** Đơn online đã trả tiền (ký quỹ HELD) — {orderId, vendorUserId, code}. */
    record Paid(long orderId, long vendor, String orderCode) {
    }

    Paid paidOrder(long price) throws Exception {
        Placed p = placeOneShop("VNPAY", price);
        ipn(vnpayCallback(latestCode(p.sessionId()), p.amount(), true));
        Map<String, Object> o = jdbc.queryForMap("SELECT id, order_code FROM orders WHERE checkout_session_id = ?",
                p.sessionId());
        return new Paid(((Number) o.get("id")).longValue(), p.a().vendorUserId(), (String) o.get("order_code"));
    }

    void complete(Paid p, OffsetDateTime eligibleAt) {
        jdbc.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", p.orderId());
        jdbc.update("UPDATE escrow_ledgers SET release_eligible_at = ? WHERE order_id = ?", eligibleAt, p.orderId());
    }

    Map<String, Object> escrow(Paid p) {
        return jdbc.queryForMap("SELECT * FROM escrow_ledgers WHERE order_id = ?", p.orderId());
    }

    BigDecimal balance(long vendor) {
        List<BigDecimal> b = jdbc.queryForList("SELECT balance FROM vendor_wallets WHERE vendor_id = ?", BigDecimal.class,
                vendor);
        return b.isEmpty() ? BigDecimal.ZERO : b.get(0);
    }

    boolean releaseNow(long orderId) {
        return Boolean.TRUE.equals(new TransactionTemplate(txManager).execute(s -> facade.releaseNow(orderId, now())));
    }

    OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    @Test
    void dueEscrowIsReleasedIntoTheWalletWithBalancedLedgerAuditAndNotification() throws Exception {
        Paid p = paidOrder(400_000);
        complete(p, now().minusMinutes(1));
        Map<String, Object> before = escrow(p);
        BigDecimal net = (BigDecimal) before.get("net_amount");
        BigDecimal commission = (BigDecimal) before.get("commission_fee");
        assertThat(commission.signum()).isPositive();
        BigDecimal start = balance(p.vendor());

        assertThat(job.run()).isGreaterThanOrEqualTo(1);

        Map<String, Object> e = escrow(p);
        assertThat(e.get("status")).isEqualTo("RELEASED");
        assertThat(e.get("released_at")).isNotNull();
        Map<String, Object> w = jdbc.queryForMap("SELECT id, balance, pending_withdrawal, balance_hash FROM vendor_wallets "
                + "WHERE vendor_id = ?", p.vendor());
        assertThat((BigDecimal) w.get("balance")).isEqualByComparingTo(start.add(net));
        assertThat(w.get("balance_hash")).isEqualTo(hasher.hash(p.vendor(), ((BigDecimal) w.get("balance")).setScale(2),
                ((BigDecimal) w.get("pending_withdrawal")).setScale(2)));
        Map<String, Object> wt = jdbc.queryForMap("SELECT type, amount, balance_before, balance_after, reference_type, "
                + "reference_id FROM wallet_transactions WHERE wallet_id = ? ORDER BY id DESC LIMIT 1", w.get("id"));
        assertThat(wt.get("type")).isEqualTo("CREDIT_ESCROW_RELEASE");
        assertThat((BigDecimal) wt.get("amount")).isEqualByComparingTo(net);
        assertThat((BigDecimal) wt.get("balance_before")).isEqualByComparingTo(start);
        assertThat((BigDecimal) wt.get("balance_after")).isEqualByComparingTo(start.add(net));
        assertThat(wt.get("reference_type")).isEqualTo("ORDER");
        assertThat(wt.get("reference_id")).isEqualTo(p.orderCode());

        // ESCROW_LIABILITY của đơn về 0; cả nhóm cân; từng vế đúng số
        BigDecimal liability = jdbc.queryForObject("SELECT sum(credit) - sum(debit) FROM financial_ledger WHERE order_id = ? "
                + "AND account = 'ESCROW_LIABILITY'", BigDecimal.class, p.orderId());
        assertThat(liability).isEqualByComparingTo("0");
        Map<String, Object> sums = jdbc.queryForMap("SELECT sum(debit) d, sum(credit) c FROM financial_ledger WHERE order_id = ?",
                p.orderId());
        assertThat((BigDecimal) sums.get("d")).isEqualByComparingTo((BigDecimal) sums.get("c"));
        assertThat(jdbc.queryForObject("SELECT credit FROM financial_ledger WHERE order_id = ? AND account = 'VENDOR_PAYABLE' "
                + "AND event_type = 'PAYOUT_ACCRUE'", BigDecimal.class, p.orderId())).isEqualByComparingTo(net);
        assertThat(jdbc.queryForObject("SELECT credit FROM financial_ledger WHERE order_id = ? AND account = "
                + "'COMMISSION_REVENUE' AND event_type = 'COMMISSION'", BigDecimal.class, p.orderId()))
                .isEqualByComparingTo(commission);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'ESCROW_RELEASED' AND "
                + "reference_id = ?", Integer.class, String.valueOf(p.orderId()))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'WALLET_CREDITED'",
                Integer.class, p.vendor())).isEqualTo(1);

        // chạy lại → không cộng ví lần hai, không thêm bút toán
        int ledger = jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE order_id = ?", Integer.class,
                p.orderId());
        job.run();
        assertThat(balance(p.vendor())).isEqualByComparingTo(start.add(net));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE order_id = ?", Integer.class,
                p.orderId())).isEqualTo(ledger);
        assertThat(releaseNow(p.orderId())).isFalse();
    }

    @Test
    void notYetDueOrNotCompletedOrdersAreLeftHeld() throws Exception {
        Paid early = paidOrder(100_000);
        complete(early, now().plusDays(3));
        Paid shipping = paidOrder(110_000);
        jdbc.update("UPDATE escrow_ledgers SET release_eligible_at = ? WHERE order_id = ?", now().minusDays(1),
                shipping.orderId());   // đơn chưa COMPLETED (vẫn PAID)

        job.run();

        assertThat(escrow(early).get("status")).isEqualTo("HELD");
        assertThat(escrow(shipping).get("status")).isEqualTo("HELD");
        assertThat(balance(early.vendor())).isEqualByComparingTo("0");
        assertThat(balance(shipping.vendor())).isEqualByComparingTo("0");
    }

    @Test
    void frozenDisputedAndPendingFundingEscrowsAreNeverReleased() throws Exception {
        for (String blocked : List.of("FROZEN", "DISPUTED")) {
            Paid p = paidOrder(120_000);
            complete(p, now().minusDays(1));
            jdbc.update("UPDATE escrow_ledgers SET status = ? WHERE order_id = ?", blocked, p.orderId());

            job.run();
            assertThat(escrow(p).get("status")).isEqualTo(blocked);
            assertThat(releaseNow(p.orderId())).isFalse();
            assertThat(escrow(p).get("status")).isEqualTo(blocked);
            assertThat(balance(p.vendor())).isEqualByComparingTo("0");
        }
        // COD chưa đối soát: PENDING_FUNDING
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        var sku = data.sku(shop, 90_000, 5);
        long line = addLine(u, sku.variantId(), 1);
        long session = Long.parseLong(json(place(u, addr, "COD", line).andReturn(), "$.data.id"));
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        Paid cod = new Paid(orderId, sku.vendorUserId(), null);
        complete(cod, now().minusDays(1));

        job.run();
        assertThat(escrow(cod).get("status")).isEqualTo("PENDING_FUNDING");
        assertThat(releaseNow(orderId)).isFalse();
        assertThat(balance(sku.vendorUserId())).isEqualByComparingTo("0");
    }

    @Test
    void releaseNowSkipsTheSevenDayWaitWhenTheBuyerConfirms() throws Exception {
        Paid p = paidOrder(250_000);
        complete(p, now().plusDays(7));
        BigDecimal net = (BigDecimal) escrow(p).get("net_amount");

        Boolean released = new TransactionTemplate(txManager).execute(s -> facade.releaseNow(p.orderId(), now()));

        assertThat(released).isTrue();
        Map<String, Object> e = escrow(p);
        assertThat(e.get("status")).isEqualTo("RELEASED");
        assertThat(balance(p.vendor())).isEqualByComparingTo(net);
        assertThat(jdbc.queryForObject("SELECT details::text FROM system_logs WHERE action_type = 'ESCROW_RELEASED' AND "
                + "reference_id = ?", String.class, String.valueOf(p.orderId()))).contains("BUYER_CONFIRMED");
    }

    @Test
    void walletWithTamperedHashBlocksTheReleaseAndKeepsEscrowHeld() throws Exception {
        Paid p = paidOrder(130_000);
        complete(p, now().minusMinutes(5));
        new TransactionTemplate(txManager).executeWithoutResult(s -> wallets.ensureWallet(p.vendor()));
        jdbc.update("UPDATE vendor_wallets SET balance = 999999 WHERE vendor_id = ?", p.vendor());   // sửa tay CSDL
        int ledger = jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE order_id = ?", Integer.class,
                p.orderId());

        job.run();

        assertThat(escrow(p).get("status")).isEqualTo("HELD");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE order_id = ?", Integer.class,
                p.orderId())).isEqualTo(ledger);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'ESCROW_RELEASED' AND "
                + "reference_id = ?", Integer.class, String.valueOf(p.orderId()))).isZero();
    }
}
