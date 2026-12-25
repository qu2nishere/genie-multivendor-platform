package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.escrow.application.EscrowReleaseJob;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Phong tỏa ký quỹ giữa lúc hoàn tiền (policy 9.3; plan sửa sổ cái mục 2.1, 2.2, L01.08). Ký quỹ {@code FROZEN} được ép
 * bằng SQL để tái hiện dữ liệu trước bản sửa (lúc đó API còn cho phong tỏa khi lệnh hoàn đang chạy).
 */
class RefundWhileFrozenIT extends RefundTestSupport {

    @Autowired
    EscrowReleaseJob releaseJob;

    long escrowId(long orderId) {
        return ((Number) escrow(orderId).get("id")).longValue();
    }

    /** Đơn đã giao, khách khiếu nại sau khi shop từ chối → DISPUTED (sàn phân xử). */
    long disputed(One o, String type, int qty) throws Exception {
        long id = openRefund(o, type, qty);
        seller(o.vendor(), id, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        me(o.buyer(), id, "escalate", null).andExpect(status().isOk());
        return id;
    }

    /** Như lúc Admin bấm phong tỏa trước khi có bản sửa: nhớ trạng thái hiện tại rồi FROZEN. */
    void forceFrozen(long orderId) {
        jdbc.update("UPDATE escrow_ledgers SET status_before_freeze = status, status = 'FROZEN' WHERE order_id = ?",
                orderId);
    }

    long amount(long rrId) {
        return ((BigDecimal) rr(rrId).get("refund_amount")).longValue();
    }

    long escrowLiability(long orderId) {
        return jdbc.queryForObject("SELECT coalesce(sum(credit - debit), 0) FROM financial_ledger "
                + "WHERE order_id = ? AND account = 'ESCROW_LIABILITY'", BigDecimal.class, orderId).longValue();
    }

    int frozenRefundLogs(long orderId) {
        return jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'ESCROW_REFUNDED_WHILE_FROZEN' "
                + "AND reference_id = ?", Integer.class, String.valueOf(escrowId(orderId)));
    }

    @Test
    void freezeIsRejectedWhileARefundIsRunning() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 140_000, 1);
        long id = disputed(o, "REFUND_ONLY", 1);
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"REFUND_NOW\",\"verdict\":\"Hàng lỗi\"}")
                .andExpect(status().isOk());
        assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");   // chờ nhân viên chuyển khoản
        adminGet(staff, "/disputes/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.escrow.refund_in_progress").value(true));

        admin(staff, "/escrows/" + escrowId(o.orderId()) + "/freeze", "{\"reason\":\"Nghi gian lận\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-PAY-4095"));
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");
    }

    @Test
    void carrierFaultRefundOnAFrozenEscrowStillPaysTheShopOnceAfterUnfreeze() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 171_000, 1);
        long id = disputed(o, "REFUND_ONLY", 1);
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}")
                .andExpect(status().isOk());
        forceFrozen(o.orderId());
        BigDecimal before = wallet(o.vendor());

        sepay("out", amount(id), "MB chuyen tien TRRF" + id).andExpect(status().isOk());   // tiền ra lúc đang phong tỏa
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("FROZEN");
        assertThat(escrow(o.orderId()).get("vendor_entitled_at")).isNotNull();   // lỗi 1: trước bản sửa không có dấu này
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before);

        admin(staff, "/escrows/" + escrowId(o.orderId()) + "/unfreeze", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("HELD"));
        assertThat(releaseJob.run()).isPositive();
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        BigDecimal net = (BigDecimal) escrow(o.orderId()).get("net_amount");
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before.add(net));
        assertThat(escrowLiability(o.orderId())).isZero();

        releaseJob.run();   // lượt sau không cộng ví lần hai
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before.add(net));
    }

    @Test
    void vendorFaultFullRefundOnAFrozenEscrowIsStillBooked() throws Exception {
        One o = deliveredOrder("VIETQR", 172_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        forceFrozen(o.orderId());

        sepay("out", amount(id), "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        // lỗi 2: trước bản sửa giao dịch ngân hàng UNMATCHED "ERROR: IllegalStateException" và lệnh vẫn PENDING
        assertThat(jdbc.queryForObject("SELECT count(*) FROM bank_transactions WHERE content LIKE ? AND status = 'MATCHED'",
                Integer.class, "%TRRF" + id)).isEqualTo(1);
        assertThat(paymentRefund(id).get("status")).isEqualTo("SUCCESS");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(escrow(o.orderId()).get("status_before_freeze")).isNull();
        assertThat(ledger("TRRF" + id, "BANK", true)).isEqualTo(amount(id));
        assertLedgerBalanced("TRRF" + id);
        assertThat(escrowLiability(o.orderId())).isZero();
        assertThat(frozenRefundLogs(o.orderId())).isEqualTo(1);
    }

    @Test
    void vendorFaultPartialRefundOnAFrozenEscrowKeepsItFrozenUntilUnfreeze() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 90_000, 2);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        BigDecimal grossBefore = (BigDecimal) escrow(o.orderId()).get("gross_amount");
        forceFrozen(o.orderId());

        sepay("out", amount(id), "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("FROZEN");
        assertThat(escrow(o.orderId()).get("status_before_freeze")).isEqualTo("HELD");
        assertThat((BigDecimal) escrow(o.orderId()).get("gross_amount")).isLessThan(grossBefore);
        assertLedgerBalanced("TRRF" + id);
        assertThat(frozenRefundLogs(o.orderId())).isEqualTo(1);

        admin(staff, "/escrows/" + escrowId(o.orderId()) + "/unfreeze", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("HELD"));
    }

    @Test
    void carrierFaultPartialRefundOnAFrozenEscrowLeavesTheShopMoneyIntact() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 95_000, 2);
        long id = disputed(o, "REFUND_ONLY", 1);
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}")
                .andExpect(status().isOk());
        BigDecimal grossBefore = (BigDecimal) escrow(o.orderId()).get("gross_amount");
        forceFrozen(o.orderId());

        sepay("out", amount(id), "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(orderStatus(o.orderId())).isEqualTo("PARTIALLY_REFUNDED");
        assertThat((BigDecimal) escrow(o.orderId()).get("gross_amount")).isEqualByComparingTo(grossBefore);
        assertThat(ledger("TRRF" + id, "CARRIER_CLAIM_RECEIVABLE", false)).isEqualTo(amount(id));
        admin(staff, "/escrows/" + escrowId(o.orderId()) + "/unfreeze", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("HELD"));
    }

    @Test
    void migrationV42RescuesEscrowsStuckBeforeTheFix() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 173_000, 1);
        long id = disputed(o, "REFUND_ONLY", 1);
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}")
                .andExpect(status().isOk());
        sepay("out", amount(id), "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");   // đường bình thường: đã giải ngân
        // dựng lại đúng trạng thái kẹt của dữ liệu cũ: ký quỹ HELD, đơn REFUNDED, chưa có quyền nhận tiền
        One stuck = deliveredOrder("VIETQR", 174_000, 1);
        long stuckRr = disputed(stuck, "REFUND_ONLY", 1);
        admin(staff, "/disputes/" + stuckRr + "/resolve", "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}")
                .andExpect(status().isOk());
        forceFrozen(stuck.orderId());
        sepay("out", amount(stuckRr), "MB chuyen tien TRRF" + stuckRr).andExpect(status().isOk());
        jdbc.update("UPDATE escrow_ledgers SET vendor_entitled_at = NULL, release_eligible_at = NULL, status = 'HELD', "
                + "status_before_freeze = NULL WHERE order_id = ?", stuck.orderId());
        releaseJob.run();
        assertThat(escrowStatus(stuck.orderId())).isEqualTo("HELD");   // trước V42: job không bao giờ chọn đơn REFUNDED

        jdbc.update(v42RescueStatement());
        assertThat(escrow(stuck.orderId()).get("vendor_entitled_at")).isNotNull();
        clock.set(java.time.Instant.now().plusSeconds(60));   // câu SQL dùng now() của CSDL (giờ thật), đồng hồ test ở quá khứ
        BigDecimal before = wallet(stuck.vendor());
        BigDecimal net = (BigDecimal) escrow(stuck.orderId()).get("net_amount");
        releaseJob.run();
        assertThat(escrowStatus(stuck.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(stuck.vendor())).isEqualByComparingTo(before.add(net));
        assertThat(jdbc.update(v42RescueStatement() + " AND e.order_id = " + stuck.orderId())).isZero();   // đã đóng: không đánh dấu lại
        releaseJob.run();
        assertThat(wallet(stuck.vendor())).isEqualByComparingTo(before.add(net));
    }

    /** Câu UPDATE cứu dữ liệu nằm nguyên văn trong migration — test chạy đúng câu đó. */
    static String v42RescueStatement() throws Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V42__escrow_vendor_entitled.sql"),
                StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("(UPDATE escrow_ledgers e.*?);", Pattern.DOTALL).matcher(sql);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void freezeAndOpeningARefundNeverBothWin() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 175_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        long escrow = escrowId(o.orderId());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> approve = () -> {
                start.await();
                return seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andReturn()
                        .getResponse().getStatus();
            };
            Callable<Integer> freeze = () -> {
                start.await();
                return admin(staff, "/escrows/" + escrow + "/freeze", "{\"reason\":\"Kiểm tra\"}").andReturn()
                        .getResponse().getStatus();
            };
            Future<Integer> a = pool.submit(approve);
            Future<Integer> f = pool.submit(freeze);
            start.countDown();
            assertThat(a.get()).isEqualTo(200);
            int frozeStatus = f.get();
            boolean frozen = "FROZEN".equals(escrowStatus(o.orderId()));
            if (frozen) {
                assertThat(frozeStatus).isEqualTo(200);
                assertThat(paymentRefund(id)).isNull();   // phong tỏa thắng: chưa mở lệnh, chờ gỡ
            } else {
                assertThat(frozeStatus).isEqualTo(409);
                assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
