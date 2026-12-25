// Ví & sổ giao dịch người bán — UC-VND-20 (API_SPEC 10.10; plan C9 I02.04): 4 số tổng quan, sổ hợp nhất, lọc tháng giờ VN,
// tìm mã, CSV có BOM, ví shop khác không thấy.
package com.genie.payment.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.OrderTestData.Sku;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class SellerWalletIT extends WalletTestSupport {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    /** Đặt 1 đơn của shop {@code vendor}; online thì trả tiền luôn (ký quỹ HELD), COD giữ PENDING_FUNDING → id đơn. */
    long order(long vendor, long price, String method) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        Sku s = data.sku(vendor, price, 10);
        long line = addLine(u, s.variantId(), 1);
        var r = place(u, addr, method, line).andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        if (!"COD".equals(method)) {
            ipn(vnpayCallback(latestCode(session), Long.parseLong(json(r, "$.data.summary.grand_total")), true));
        }
        return jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
    }

    Map<String, Object> escrow(long orderId) {
        return jdbc.queryForMap("SELECT * FROM escrow_ledgers WHERE order_id = ?", orderId);
    }

    static long money(Object v) {
        return ((BigDecimal) v).longValue();
    }

    /** Dời mốc thời gian dữ liệu của shop về "1 giờ trước" theo đồng hồ test (escrow / sổ ví dùng giờ hệ thống). */
    void alignToClock(long vendor) {
        Timestamp t = Timestamp.from(now().minusHours(1).toInstant());
        jdbc.update("UPDATE escrow_ledgers SET created_at = ? WHERE vendor_id = ?", t, vendor);
        jdbc.update("UPDATE wallet_transactions SET created_at = ? WHERE wallet_id = (SELECT id FROM vendor_wallets "
                + "WHERE vendor_id = ?)", t, vendor);
    }

    String month() {
        return YearMonth.from(now().atZoneSameInstant(VN)).toString();
    }

    ResultActions statement(long vendor, String query) throws Exception {
        return mvc.perform(get("/api/v1/seller/wallet/transactions" + query).header(HttpHeaders.AUTHORIZATION,
                vendorToken(vendor)));
    }

    /** Shop có: 1 đơn online đang giữ, 1 đơn COD chờ đối soát, 1 đơn đã giải ngân, 1 lệnh rút đang chờ. */
    record Scene(long vendor, long held, long cod, long released) {
    }

    Scene scene() throws Exception {
        long vendor = payoutShop();
        data.pickup(vendor, 79, "26740");
        long held = order(vendor, 300_000, "VNPAY");
        long cod = order(vendor, 200_000, "COD");
        long released = order(vendor, 800_000, "VNPAY");
        jdbc.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", released);
        Boolean releasedNow = tx().execute(s -> escrowFacade.releaseNow(released, now()));
        assertThat(releasedNow).isTrue();
        alignToClock(vendor);
        withdrawOk(vendor, 100_000);
        return new Scene(vendor, held, cod, released);
    }

    @Test
    void overviewShowsAvailableHeldCodPendingWithdrawalAndRevenue() throws Exception {
        Scene s = scene();
        long heldNet = money(escrow(s.held()).get("net_amount"));
        long codNet = money(escrow(s.cod()).get("net_amount"));
        long releasedNet = money(escrow(s.released()).get("net_amount"));
        long gross = money(escrow(s.held()).get("gross_amount")) + money(escrow(s.cod()).get("gross_amount"))
                + money(escrow(s.released()).get("gross_amount"));

        mvc.perform(get("/api/v1/seller/wallet").header(HttpHeaders.AUTHORIZATION, vendorToken(s.vendor())))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.available_balance").value(releasedNet - 100_000))
                .andExpect(jsonPath("$.data.held_balance").value(heldNet))
                .andExpect(jsonPath("$.data.cod_pending").value(codNet))
                .andExpect(jsonPath("$.data.pending_withdrawal").value(100_000))
                .andExpect(jsonPath("$.data.revenue_30d.value").value(gross))
                .andExpect(jsonPath("$.data.revenue_30d.previous").value(0))
                .andExpect(jsonPath("$.data.commission_example.gross").isNumber())
                .andExpect(jsonPath("$.data.commission_example.commission_rate").isNumber())
                .andExpect(jsonPath("$.data.payout_account.bank_name").value("Vietcombank"))
                .andExpect(jsonPath("$.data.payout_account.account_number_masked").value("•••• •••• 6712"))
                .andExpect(jsonPath("$.data.payout_account.is_verified").value(true))
                .andExpect(jsonPath("$.data.min_withdrawal").value(100_000));
    }

    @Test
    void emptyShopHasZeroWalletAndDefaultCommissionExample() throws Exception {
        long vendor = data.shop();
        mvc.perform(get("/api/v1/seller/wallet").header(HttpHeaders.AUTHORIZATION, vendorToken(vendor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available_balance").value(0))
                .andExpect(jsonPath("$.data.payout_account").doesNotExist())
                .andExpect(jsonPath("$.data.commission_example.gross").value(0));
        statement(vendor, "?month=" + month()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.summary.available_months[0]").value(month()));
    }

    @Test
    void statementMergesEscrowWalletAndOpenWithdrawalsWithFilters() throws Exception {
        Scene s = scene();
        String releasedCode = jdbc.queryForObject("SELECT order_code FROM orders WHERE id = ?", String.class, s.released());

        String body = statement(s.vendor(), "?month=" + month() + "&size=100").andExpect(status().isOk())
                .andExpect(jsonPath("$.pagination.total_items").value(5))
                .andExpect(jsonPath("$.summary.total_out").value(-100_000))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> types = com.jayway.jsonpath.JsonPath.read(body, "$.data[*].type");
        List<String> states = com.jayway.jsonpath.JsonPath.read(body, "$.data[*].state");
        assertThat(types).containsExactlyInAnyOrder("SALE", "SALE", "SALE", "RELEASE", "PAYOUT");
        assertThat(states).contains("HELD", "AVAILABLE", "PAYOUT_PENDING");
        List<Object> ids = com.jayway.jsonpath.JsonPath.read(body, "$.data[*].id");
        assertThat(ids).doesNotHaveDuplicates();

        statement(s.vendor(), "?month=" + month() + "&type=SALE").andExpect(jsonPath("$.data.length()").value(3));
        statement(s.vendor(), "?month=" + month() + "&type=PAYOUT")
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].reference_code").value(org.hamcrest.Matchers.startsWith("PAYOUT-")))
                .andExpect(jsonPath("$.data[0].net_amount").value(-100_000));
        statement(s.vendor(), "?month=" + month() + "&q=" + releasedCode)
                .andExpect(jsonPath("$.data.length()").value(2));   // bán hàng + giải ngân của cùng đơn
        statement(s.vendor(), "?month=" + month() + "&type=XYZ")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
        statement(s.vendor(), "?month=2026-13").andExpect(status().isUnprocessableEntity());

        // shop khác không thấy giao dịch của shop này
        long other = data.shop();
        statement(other, "?month=" + month() + "&q=" + releasedCode).andExpect(jsonPath("$.data.length()").value(0));
    }

    /** Đơn hoàn hết: shop không nhận đồng nào — không cộng vào tiền vào, không làm ví dụ cách tính. */
    @Test
    void refundedOrderAddsNoIncomeAndIsNotTheExample() throws Exception {
        Scene s = scene();
        for (long order : new long[] {s.held(), s.cod(), s.released()}) {
            jdbc.update("UPDATE escrow_ledgers SET status = 'REFUNDED', gateway_funded_amount = gross_amount, "
                    + "return_shipping_charge = 60000 WHERE order_id = ?", order);
        }

        String body = statement(s.vendor(), "?month=" + month() + "&type=SALE").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.summary.total_in").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Integer> nets = com.jayway.jsonpath.JsonPath.read(body, "$.data[*].net_amount");
        assertThat(nets).containsOnly(0);
        mvc.perform(get("/api/v1/seller/wallet").header(HttpHeaders.AUTHORIZATION, vendorToken(s.vendor())))
                .andExpect(jsonPath("$.data.commission_example.gross").value(0))
                .andExpect(jsonPath("$.data.commission_example.shipping").value(0));
    }

    @Test
    void monthFilterUsesVietnamTimeBoundary() throws Exception {
        Scene s = scene();
        YearMonth m = YearMonth.from(now().atZoneSameInstant(VN));
        // 00:30 ngày 1 giờ VN thuộc tháng này; 23:30 ngày cuối tháng trước thuộc tháng trước
        Timestamp inside = Timestamp.from(m.atDay(1).atTime(0, 30).atZone(VN).toInstant());
        Timestamp before = Timestamp.from(m.atDay(1).atTime(0, 30).atZone(VN).minusHours(1).toInstant());
        jdbc.update("UPDATE escrow_ledgers SET created_at = ? WHERE order_id = ?", inside, s.held());
        jdbc.update("UPDATE escrow_ledgers SET created_at = ? WHERE order_id = ?", before, s.cod());

        statement(s.vendor(), "?month=" + m + "&type=SALE").andExpect(jsonPath("$.data.length()").value(2));
        statement(s.vendor(), "?month=" + m.minusMonths(1) + "&type=SALE")
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].state").value("HELD"));
        statement(s.vendor(), "?month=" + m).andExpect(jsonPath("$.summary.available_months[0]").value(m.toString()))
                .andExpect(jsonPath("$.summary.available_months[1]").value(m.minusMonths(1).toString()));
    }

    @Test
    void csvExportHasBomVietnameseHeaderAndOneLinePerRow() throws Exception {
        Scene s = scene();
        var res = mvc.perform(get("/api/v1/seller/wallet/transactions/export?month=" + month())
                        .header(HttpHeaders.AUTHORIZATION, vendorToken(s.vendor())))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("so-giao-dich-vi-")))
                .andReturn().getResponse();
        String csv = new String(res.getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Thời gian,Mã tham chiếu,Loại,Diễn giải,Doanh thu,Phí hoa hồng,Shop thực nhận");
        assertThat(csv.split("\r\n")).hasSize(1 + 5);
        assertThat(csv).contains("Rút tiền về ngân hàng (chờ duyệt)").contains("Bán hàng COD, chờ đơn vị vận chuyển nộp tiền");
    }

    @Test
    void unverifiedShopCannotOpenTheWallet() throws Exception {
        long vendor = data.shop();
        jdbc.update("UPDATE vendor_profiles SET kyc_status = 'PENDING' WHERE user_id = ?", vendor);
        mvc.perform(get("/api/v1/seller/wallet").header(HttpHeaders.AUTHORIZATION, vendorToken(vendor)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("GNE-VND-4031"));
        mvc.perform(get("/api/v1/seller/wallet").header(HttpHeaders.AUTHORIZATION, auth(customer())))
                .andExpect(status().isForbidden());
    }
}
