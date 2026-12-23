// Nội dung trang chiến dịch — resources/campaigns.yml (API_SPEC 5.18; plan 2026-12-23 rà soát F07.03, Q6)
package com.genie.promotion.campaign.application;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;

/** Khóa của {@code campaigns} là slug. Khai sai → backend dừng lúc khởi động, không đợi khách mở trang mới biết. */
@Validated
@ConfigurationProperties(prefix = "genie")
public record CampaignProperties(
        @DefaultValue Map<@Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") String, @Valid Campaign> campaigns) {

    /**
     * @param colour      màu nền đầu trang — đưa thẳng vào thuộc tính {@code style} nên chỉ nhận mã hex
     * @param voucherCode mã kèm theo; {@code null} khi không có
     * @param minDiscount lưới sản phẩm lấy hàng giảm từ N% trở lên
     * @param endsAt      ngày cuối cùng còn mở (gồm cả ngày này)
     */
    public record Campaign(
            @NotBlank String title,
            @NotNull @Pattern(regexp = "#[0-9A-Fa-f]{6}") String colour,
            @DefaultValue List<@Pattern(regexp = "(/|https://).+") String> pictures,
            @NotBlank String intro,
            String voucherCode,
            @Min(0) @Max(99) int minDiscount,
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startsAt,
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endsAt) {

        @AssertTrue(message = "ends-at phải từ starts-at trở đi")
        public boolean isRangeValid() {
            return startsAt == null || endsAt == null || !endsAt.isBefore(startsAt);
        }

        boolean runningOn(LocalDate day) {
            return !day.isBefore(startsAt) && !day.isAfter(endsAt);
        }
    }
}
