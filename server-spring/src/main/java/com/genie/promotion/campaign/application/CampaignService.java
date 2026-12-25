// GET /public/campaigns/{slug}, /slugs (API_SPEC 5.18; UC-ADM-12; plan 2026-12-23 rà soát F07.03)
package com.genie.promotion.campaign.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.promotion.campaign.application.CampaignProperties.Campaign;
import com.genie.promotion.voucher.application.PublicVoucherService;
import com.genie.promotion.voucher.application.VoucherTitles;
import com.genie.promotion.voucher.application.VoucherView;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

/** Nội dung lấy từ {@link CampaignProperties}; riêng voucher đọc CSDL để không quảng cáo mã đã tắt, hết hạn hay hết lượt. */
@Service
public class CampaignService {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    /** @param kind {@code platform, shop, freeship} — kiểu vé trên web */
    public record CampaignVoucher(String code, String kind, String amountLabel, String label) {
    }

    /** @param voucher {@code null} khi chiến dịch không kèm mã hoặc mã không còn dùng được */
    public record CampaignView(String slug, String title, String colour, List<String> pictures, String intro,
                               CampaignVoucher voucher, int minDiscount, LocalDate startsAt, LocalDate endsAt) {
    }

    private final CampaignProperties props;
    private final PublicVoucherService vouchers;
    private final Clock clock;

    public CampaignService(CampaignProperties props, PublicVoucherService vouchers, Clock clock) {
        this.props = props;
        this.vouchers = vouchers;
        this.clock = clock;
    }

    /** Chưa bắt đầu, đã kết thúc hoặc không có → {@code 404 GNE-CMP-4041}. */
    public CampaignView get(String slug) {
        Campaign c = props.campaigns().get(slug);
        if (c == null || !c.runningOn(today())) {
            throw new BusinessException(ErrorCode.CAMPAIGN_NOT_FOUND);
        }
        return new CampaignView(slug, c.title(), c.colour(), c.pictures(), c.intro(), voucherOf(c.voucherCode()),
                c.minDiscount(), c.startsAt(), c.endsAt());
    }

    /** Slug các chiến dịch đang chạy (sitemap). */
    public List<String> runningSlugs() {
        LocalDate today = today();
        return props.campaigns().entrySet().stream().filter(e -> e.getValue().runningOn(today))
                .map(java.util.Map.Entry::getKey).sorted().toList();
    }

    private CampaignVoucher voucherOf(String code) {
        if (code == null || code.isBlank()) return null;
        return vouchers.list(null, code, null, null, null, null).stream().findFirst()
                .map(v -> new CampaignVoucher(v.code(), v.type().name().toLowerCase(Locale.ROOT), VoucherTitles.amountLabel(
                        v.discountType(), v.discountValue(), v.maxDiscount()), condition(v)))
                .orElse(null);
    }

    private static String condition(VoucherView v) {
        return v.minOrderValue() > 0 ? "Đơn từ " + VoucherTitles.vnd(v.minOrderValue()) : "Mọi đơn hàng";
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), VN);
    }
}
