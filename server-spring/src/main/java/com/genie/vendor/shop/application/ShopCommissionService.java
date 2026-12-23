// Hoa hồng thỏa thuận riêng của shop — UC-CAT-14 b8, UC-VND-04 b6 (API_SPEC 11.8; plan 2026-12-23 rà soát F05, Q3, Q4)
package com.genie.vendor.shop.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.error.InvalidRequestException.Violation;
import com.genie.common.security.ClientInfo;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.vendor.shop.domain.KycStatus;
import com.genie.vendor.shop.domain.VendorProfile;
import com.genie.vendor.shop.domain.VendorProfileRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mức riêng ghi đè tỷ lệ ngành ({@link VendorProfile#effectiveCommissionRate}) và được chụp vào từng dòng đơn lúc đặt, nên
 * đổi mức chỉ ảnh hưởng đơn đặt sau đó. Khoảng cho phép 0–8 % dùng chung cho duyệt KYC và API này: thỏa thuận riêng là để
 * giảm phí, không thu cao hơn trần ngành. Mức cũ trên 8 % giữ nguyên, lần sửa sau phải theo khoảng này.
 */
@Service
public class ShopCommissionService {

    public static final BigDecimal MIN_PERCENT = BigDecimal.ZERO;
    public static final BigDecimal MAX_PERCENT = new BigDecimal("8");
    static final int MAX_REASON = 300;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Một dòng của {@code GET /admin/shop-commissions}; {@code rate} phần trăm, {@code null} = theo ngành. */
    public record ShopCommission(long shopId, String shopName, BigDecimal rate) {
    }

    private final VendorProfileRepository profiles;
    private final AuditLogger audit;
    private final NotificationFacade notifications;
    private final JdbcTemplate jdbc;

    public ShopCommissionService(VendorProfileRepository profiles, AuditLogger audit, NotificationFacade notifications,
                                 JdbcTemplate jdbc) {
        this.profiles = profiles;
        this.audit = audit;
        this.notifications = notifications;
        this.jdbc = jdbc;
    }

    /** Không có {@code q}: shop đang có mức riêng. Có {@code q}: mọi shop đã duyệt có tên khớp (để đặt mức mới). */
    @Transactional(readOnly = true)
    public Page<ShopCommission> list(String q, int page, int size) {
        String term = q == null ? "" : q.trim();
        if (term.length() == 1) {
            throw InvalidRequestException.of("q", "TOO_SHORT", term, "Nhập ít nhất 2 ký tự.");
        }
        String where = " FROM vendor_profiles WHERE kyc_status = 'VERIFIED' AND "
                + (term.isEmpty() ? "commission_rate IS NOT NULL" : "lower(shop_name) LIKE lower(?) ESCAPE '\\'");
        List<Object> args = new ArrayList<>();
        if (!term.isEmpty()) {
            args.add("%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        Long total = jdbc.queryForObject("SELECT count(*)" + where, Long.class, args.toArray());
        args.add(size);
        args.add((long) (page - 1) * size);
        List<ShopCommission> rows = jdbc.query("SELECT id, shop_name, commission_rate" + where
                        + " ORDER BY lower(shop_name), id LIMIT ? OFFSET ?",
                (rs, i) -> new ShopCommission(rs.getLong("id"), rs.getString("shop_name"),
                        toPercent(rs.getBigDecimal("commission_rate"))), args.toArray());
        return new PageImpl<>(rows, PageRequest.of(page - 1, size), total == null ? 0 : total);
    }

    /** Đặt ({@code percent}) hoặc bỏ ({@code null}) mức riêng. Khóa dòng shop: hai người sửa cùng lúc thì xếp hàng. */
    @Transactional
    public ShopCommission change(long shopId, BigDecimal percent, String reason, long staffId, ClientInfo client) {
        List<Violation> errors = new ArrayList<>();
        checkRange("rate", percent, errors);
        String why = reason == null ? "" : reason.trim();
        if (why.isEmpty()) {
            errors.add(new Violation("reason", "REQUIRED", null, "Nhập lý do."));
        } else if (why.length() > MAX_REASON) {
            errors.add(new Violation("reason", "TOO_LONG", why.length(), "Lý do tối đa 300 ký tự."));
        }
        if (!errors.isEmpty()) throw new InvalidRequestException(errors);

        VendorProfile p = profiles.findByIdForUpdate(shopId).filter(x -> x.getKycStatus() == KycStatus.VERIFIED)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        BigDecimal before = p.getCommissionRate();
        if (apply(p, percent, why, staffId, client)) {
            profiles.save(p);
            notifyShop(p, toPercent(before), toPercent(p.getCommissionRate()), why);
        }
        return new ShopCommission(p.getId(), p.getShopName(), toPercent(p.getCommissionRate()));
    }

    /**
     * Gán mức riêng cho hồ sơ <b>đã khóa</b> và ghi {@code COMMISSION_UPDATED}; giá trị không đổi thì không ghi gì, trả
     * {@code false}. Dùng chung với duyệt KYC.
     */
    public boolean apply(VendorProfile p, BigDecimal percent, String reason, long staffId, ClientInfo client) {
        BigDecimal from = p.getCommissionRate();
        BigDecimal to = percent == null ? null : percent.divide(HUNDRED, 4, RoundingMode.HALF_UP);
        if (from == null ? to == null : to != null && from.compareTo(to) == 0) return false;
        p.setNegotiatedCommission(to);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("scope", "SHOP");
        details.put("target_label", p.getShopName());
        details.put("shop_id", p.getId());
        details.put("from", toPercent(from));
        details.put("to", toPercent(to));
        details.put("reason", reason);
        details.put("changes", Map.of("commission_rate",
                Map.of("from", String.valueOf(toPercent(from)), "to", String.valueOf(toPercent(to)))));
        audit.record(AuditAction.COMMISSION_UPDATED, staffId, String.valueOf(p.getId()), details, client, true);
        return true;
    }

    /** Kiểm khoảng 0–8 % và tối đa 2 chữ số thập phân; {@code null} (theo ngành) luôn hợp lệ. */
    public static void checkRange(String field, BigDecimal percent, List<Violation> errors) {
        if (percent == null) return;
        if (percent.compareTo(MIN_PERCENT) < 0 || percent.compareTo(MAX_PERCENT) > 0
                || percent.stripTrailingZeros().scale() > 2) {
            errors.add(new Violation(field, "OUT_OF_RANGE", percent,
                    "Hoa hồng riêng phải trong khoảng 0–8 %, tối đa 2 chữ số thập phân."));
        }
    }

    private void notifyShop(VendorProfile p, BigDecimal from, BigDecimal to, String reason) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("event", "SHOP_COMMISSION_CHANGED");
        meta.put("shop_name", p.getShopName());
        meta.put("from", String.valueOf(from));
        meta.put("to", String.valueOf(to));
        meta.put("reason", reason);
        notifications.send(new NotificationCommand(p.getUserId(), NotificationKind.SYSTEM_ALERT,
                "Phí hoa hồng của gian hàng đã đổi",
                "Từ " + label(from) + " thành " + label(to) + ". Áp dụng cho đơn đặt từ bây giờ, đơn cũ giữ nguyên. Lý do: "
                        + reason, null, null, meta));
    }

    private static String label(BigDecimal percent) {
        return percent == null ? "mức theo ngành hàng"
                : percent.stripTrailingZeros().toPlainString().replace('.', ',') + "%";
    }

    private static BigDecimal toPercent(BigDecimal fraction) {
        return fraction == null ? null : fraction.multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP);
    }
}
