// GET /public/campaigns/{slug}, /slugs (plan 2026-12-23 rà soát F07.03; API_SPEC 5.18)
package com.genie.promotion.campaign;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.genie.common.domain.UserRole;
import com.genie.promotion.voucher.VoucherTestSupport;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Chạy trên {@code campaigns.yml} thật: đợt 12.12 mở từ 2026-12-01 đến hết 2026-12-12 giờ Việt Nam. */
class PublicCampaignIT extends VoucherTestSupport {

    private static final String URL = "/api/v1/public/campaigns/sieu-sale-12-12";

    @AfterEach
    void removeVoucher() {
        jdbc.update("DELETE FROM vouchers WHERE code = 'SALE1212'");
    }

    @Test
    void opensOnlyBetweenStartAndEndOfTheLastDayInVietnam() throws Exception {
        for (String closed : new String[] {"2026-11-30T16:59:59Z", "2026-12-12T17:00:00Z"}) {
            clock.set(Instant.parse(closed));
            Res r = get_(URL, null);
            assertThat(r.status()).as(closed).isEqualTo(404);
            assertThat(r.code()).isEqualTo("GNE-CMP-4041");
            assertThat(get_("/api/v1/public/campaigns/slugs", null).data()).isEmpty();
        }
        for (String open : new String[] {"2026-11-30T17:00:00Z", "2026-12-12T16:59:59Z"}) {
            clock.set(Instant.parse(open));
            JsonNode c = get_(URL, null).data();
            assertThat(c.get("slug").asText()).as(open).isEqualTo("sieu-sale-12-12");
            assertThat(c.get("title").asText()).isEqualTo("Siêu sale 12.12");
            assertThat(c.get("colour").asText()).isEqualTo("#B3202E");
            assertThat(c.get("pictures")).hasSize(3);
            assertThat(c.get("min_discount").asInt()).isEqualTo(45);
            assertThat(c.get("starts_at").asText()).isEqualTo("2026-12-01");
            assertThat(c.get("ends_at").asText()).isEqualTo("2026-12-12");
            assertThat(get_("/api/v1/public/campaigns/slugs", null).data()).extracting(JsonNode::asText)
                    .containsExactly("sieu-sale-12-12");
        }
        assertThat(get_("/api/v1/public/campaigns/khong-co", null).code()).isEqualTo("GNE-CMP-4041");
    }

    @Test
    void showsTheVoucherOnlyWhileItCanBeUsed() throws Exception {
        clock.set(Instant.parse("2026-12-05T03:00:00Z"));
        assertThat(get_(URL, null).data().get("voucher").isNull()).as("chưa tạo mã").isTrue();

        OffsetDateTime at = OffsetDateTime.now(clock);
        long id = post_("/api/v1/admin/vouchers", auth(staff("MANAGE_VOUCHER"), UserRole.STAFF),
                percentBody("SALE1212", at, at.plusDays(10), "\"title\":\"Sale 12.12\"")).data().get("id").asLong();
        JsonNode v = get_(URL, null).data().get("voucher");
        assertThat(v.get("code").asText()).isEqualTo("SALE1212");
        assertThat(v.get("kind").asText()).isEqualTo("platform");
        assertThat(v.get("amount_label").asText()).isEqualTo("-15%");
        assertThat(v.get("label").asText()).isEqualTo("Đơn từ 200.000₫");

        jdbc.update("UPDATE vouchers SET used_count = usage_limit WHERE id = ?", id);
        assertThat(get_(URL, null).data().get("voucher").isNull()).as("hết lượt").isTrue();
        jdbc.update("UPDATE vouchers SET used_count = 0, is_active = FALSE WHERE id = ?", id);
        assertThat(get_(URL, null).data().get("voucher").isNull()).as("đã tắt").isTrue();
    }
}
