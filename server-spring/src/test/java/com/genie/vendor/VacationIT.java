// Chế độ tạm nghỉ — UC-VND-19 (API_SPEC 10.11, 12.2; plan C10 Q02.05)
package com.genie.vendor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.order.order.BuyerOrderTestSupport;
import com.genie.promotion.voucher.application.PromotionSearchPorts;
import com.genie.support.OrderTestData.Sku;
import com.genie.vendor.settings.application.VacationEndJob;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class VacationIT extends BuyerOrderTestSupport {

    private static final ZoneOffset VN = ZoneOffset.ofHours(7);

    @Autowired
    VacationEndJob job;

    @Autowired
    PromotionSearchPorts shopVoucherFilter;

    private String vendorAuth(long vendor) {
        return "Bearer " + jwtService.issue(vendor, UserRole.VENDOR, 1L).token();
    }

    private ResultActions start(long vendor, OffsetDateTime endsAt, String message) throws Exception {
        String msg = message == null ? "null" : "\"" + message + "\"";
        return mvc.perform(put("/api/v1/seller/vacation").header(HttpHeaders.AUTHORIZATION, vendorAuth(vendor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ends_at\":\"" + endsAt + "\",\"message\":" + msg + "}"));
    }

    private ResultActions end(long vendor) throws Exception {
        return mvc.perform(delete("/api/v1/seller/vacation").header(HttpHeaders.AUTHORIZATION, vendorAuth(vendor)));
    }

    /** 00:00 giờ VN của ngày cách hôm nay {@code days} ngày — như web gửi. */
    private OffsetDateTime reopenIn(int days) {
        return now().atZoneSameInstant(VN).toLocalDate().plusDays(days).atStartOfDay().atOffset(VN);
    }

    private long shopVoucher(long vendor) {
        return jdbc.queryForObject("""
                INSERT INTO vouchers (code, title, scope, type, discount_type, discount_value, min_order_value, usage_limit,
                                      usage_per_user, used_count, priority, valid_from, valid_to, is_active, version,
                                      total_discount_used, sponsor_type, vendor_id)
                VALUES (?, 'Giảm 10k', 'ALL', 'SHOP', 'FIXED_AMOUNT', 10000, 0, 100, 1, 0, 1,
                        ? - interval '1 day', ? + interval '20 days', TRUE, 0, 0, 'VENDOR', ?) RETURNING id""",
                Long.class, "VAC" + Long.toString(System.nanoTime(), 36).toUpperCase(), now(), now(), vendor);
    }

    private int publicVoucherCount(long vendor) throws Exception {
        var r = mvc.perform(get("/api/v1/public/vouchers").param("shop_id", String.valueOf(data.base().shopIdOf(vendor))))
                .andExpect(status().isOk()).andReturn();
        return Integer.parseInt(json(r, "$.data.length()"));
    }

    @Test
    void pendingOrdersBlockVacationUntilHandedOver() throws Exception {
        One o = cod(100_000);   // COD vừa đặt — chờ shop xác nhận
        String code = jdbc.queryForObject("SELECT order_code FROM orders WHERE id = ?", String.class, o.orderId());

        start(o.vendor(), reopenIn(7), "Nghỉ Tết").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-VND-4092"))
                .andExpect(jsonPath("$.details.pending_order_codes[0]").value(code));
        setStatus(o.orderId(), "PREPARING");
        start(o.vendor(), reopenIn(7), "Nghỉ Tết").andExpect(jsonPath("$.code").value("GNE-VND-4092"));
        assertThat(jdbc.queryForObject("SELECT vacation_starts_at IS NULL FROM vendor_profiles WHERE user_id = ?",
                Boolean.class, o.vendor())).isTrue();

        setStatus(o.orderId(), "READY_FOR_PICKUP");   // đã bàn giao hãng
        start(o.vendor(), reopenIn(7), "Nghỉ Tết").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ends_at").exists())
                .andExpect(jsonPath("$.data.message").value("Nghỉ Tết"));
        mvc.perform(get("/api/v1/seller/settings").header(HttpHeaders.AUTHORIZATION, vendorAuth(o.vendor())))
                .andExpect(jsonPath("$.data.vacation.message").value("Nghỉ Tết"));
    }

    @Test
    void customersSeeTheBannerAndCannotBuyWhileResting() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        Sku s = data.sku(shop, 120_000, 5);
        long line = addLine(u, s.variantId(), 1);
        long shopId = data.base().shopIdOf(shop);
        mvc.perform(get("/api/v1/public/shops/" + shopId)).andExpect(jsonPath("$.data.vacation").doesNotExist());

        start(shop, reopenIn(3), "Shop nghỉ 3 ngày").andExpect(status().isOk());

        // cache trang shop đã xóa sau commit → băng nghỉ hiện ngay
        mvc.perform(get("/api/v1/public/shops/" + shopId)).andExpect(jsonPath("$.data.vacation").exists());
        place(u, addr, "COD", line).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-ORD-4093"));
    }

    @Test
    void reopeningDateMustBeWithinThirtyDays() throws Exception {
        long shop = data.shop();
        start(shop, reopenIn(31), null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VND-4224"));
        start(shop, reopenIn(0), null).andExpect(jsonPath("$.code").value("GNE-VND-4224"));   // 00:00 hôm nay đã qua
        start(shop, reopenIn(30), null).andExpect(status().isOk()).andExpect(jsonPath("$.data.message").doesNotExist());
        start(shop, reopenIn(5), "x".repeat(301)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
    }

    @Test
    void shopVouchersHideWhileRestingAndComeBackWhenReopenedEarly() throws Exception {
        long shop = data.shop();
        shopVoucher(shop);
        assertThat(publicVoucherCount(shop)).isEqualTo(1);   // nạp cache
        assertThat(shopVoucherFilter.vendorIdsWithActiveVoucher().orElseThrow()).contains(shop);

        start(shop, reopenIn(10), "Nghỉ").andExpect(status().isOk());
        assertThat(publicVoucherCount(shop)).isZero();
        assertThat(shopVoucherFilter.vendorIdsWithActiveVoucher().orElseThrow()).doesNotContain(shop);

        end(shop).andExpect(status().isNoContent());
        end(shop).andExpect(status().isNoContent());   // gọi lại vẫn 204
        assertThat(publicVoucherCount(shop)).isEqualTo(1);
        assertThat(shopVoucherFilter.vendorIdsWithActiveVoucher().orElseThrow()).contains(shop);
        mvc.perform(get("/api/v1/seller/settings").header(HttpHeaders.AUTHORIZATION, vendorAuth(shop)))
                .andExpect(jsonPath("$.data.vacation").doesNotExist());
    }

    @Test
    void changingTheReopeningDateWhileRestingSkipsTheOrderCheck() throws Exception {
        One o = cod(90_000);
        setStatus(o.orderId(), "READY_FOR_PICKUP");
        start(o.vendor(), reopenIn(2), "Nghỉ").andExpect(status().isOk());
        setStatus(o.orderId(), "CONFIRMED");   // dữ liệu cũ còn đơn chưa bàn giao
        start(o.vendor(), reopenIn(9), "Nghỉ thêm").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message").value("Nghỉ thêm"));
    }

    @Test
    void hourlyJobReopensShopsWhoseVacationEnded() throws Exception {
        long shop = data.shop();
        start(shop, reopenIn(1), "Nghỉ 1 ngày").andExpect(status().isOk());
        long shopId = data.base().shopIdOf(shop);
        mvc.perform(get("/api/v1/public/shops/" + shopId)).andExpect(jsonPath("$.data.vacation").exists());

        job.run();   // chưa tới hạn
        assertThat(jdbc.queryForObject("SELECT vacation_ends_at IS NOT NULL FROM vendor_profiles WHERE user_id = ?",
                Boolean.class, shop)).isTrue();

        clock.advance(Duration.ofDays(1));
        job.run();
        assertThat(jdbc.queryForObject("SELECT vacation_starts_at IS NULL AND vacation_ends_at IS NULL AND vacation_message "
                + "IS NULL FROM vendor_profiles WHERE user_id = ?", Boolean.class, shop)).isTrue();
        mvc.perform(get("/api/v1/public/shops/" + shopId)).andExpect(jsonPath("$.data.vacation").doesNotExist());
    }
}
