package com.genie.promotion.flashsale.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.order.checkout.application.FlashSalePricing;
import com.genie.order.checkout.application.FlashSaleReservations;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Giá & suất Flash Sale khi mua (UC-PRO-06; plan C6 D16, D17) — cài 2 cổng của checkout ({@link FlashSalePricing},
 * {@link FlashSaleReservations}); nhả suất cho {@code PromotionCompensation}. Chống bán vượt bằng
 * {@code UPDATE … WHERE flash_stock − sold_count − reserved_count ≥ 1} (khóa dòng của Postgres xếp hàng các phiên song
 * song) + UNIQUE một phần {@code (flash_sale_item_id, user_id) WHERE status <> 'RELEASED'} (1 suất / người).
 */
@Component
public class FlashSaleSlots implements FlashSalePricing, FlashSaleReservations {

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public FlashSaleSlots(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, FlashOffer> offersFor(long userId, Collection<Long> variantIds, OffsetDateTime now) {
        Map<Long, FlashOffer> out = new HashMap<>();
        if (variantIds == null || variantIds.isEmpty()) {
            return out;
        }
        jdbc.query("""
                SELECT i.id, i.campaign_id, i.product_variant_id, i.flash_price,
                       i.flash_stock - i.sold_count - i.reserved_count AS remaining, c.ends_at,
                       EXISTS (SELECT 1 FROM flash_sale_purchases p WHERE p.flash_sale_item_id = i.id
                                AND p.user_id = :uid AND p.status <> 'RELEASED') AS claimed
                FROM flash_sale_items i JOIN flash_sale_campaigns c ON c.id = i.campaign_id
                WHERE i.product_variant_id IN (:vids) AND i.status = 'APPROVED' AND c.status = 'ACTIVE'
                  AND c.starts_at <= :now AND c.ends_at > :now""",
                new MapSqlParameterSource("uid", userId).addValue("vids", variantIds)
                        .addValue("now", Timestamp.from(now.toInstant())), rs -> {
                    FlashOffer o = new FlashOffer(rs.getLong("id"), rs.getLong("campaign_id"),
                            rs.getLong("product_variant_id"), rs.getBigDecimal("flash_price").longValue(),
                            rs.getInt("remaining"), rs.getTimestamp("ends_at").toInstant().atOffset(ZoneOffset.UTC),
                            rs.getBoolean("claimed"));
                    out.merge(o.variantId(), o, (a, b) -> a.usable() && (!b.usable() || a.price() <= b.price()) ? a : b);
                });
        return out;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(long sessionId, long userId, List<Claim> claims) {
        List<Claim> sorted = new ArrayList<>(claims);
        sorted.sort(Comparator.comparingLong(Claim::itemId));   // thứ tự khóa cố định — tránh deadlock
        for (Claim c : sorted) {
            MapSqlParameterSource p = new MapSqlParameterSource("iid", c.itemId()).addValue("vid", c.variantId())
                    .addValue("uid", userId).addValue("sid", sessionId).addValue("oid", c.orderId())
                    .addValue("now", Timestamp.from(clock.instant()));
            int inserted = jdbc.update("""
                    INSERT INTO flash_sale_purchases (campaign_id, flash_sale_item_id, product_variant_id, user_id,
                                                      checkout_session_id, order_id, status, created_at, updated_at)
                    SELECT i.campaign_id, i.id, :vid, :uid, :sid, :oid, 'RESERVED', now(), now()
                    FROM flash_sale_items i WHERE i.id = :iid
                    ON CONFLICT (flash_sale_item_id, user_id) WHERE status <> 'RELEASED' DO NOTHING""", p);
            if (inserted == 0) {
                throw new BusinessException(ErrorCode.FLASH_SALE_ALREADY_CLAIMED, details(c));
            }
            int updated = jdbc.update("""
                    UPDATE flash_sale_items i SET reserved_count = i.reserved_count + 1, version = i.version + 1
                    WHERE i.id = :iid AND i.status = 'APPROVED'
                      AND i.flash_stock - i.sold_count - i.reserved_count >= 1
                      AND EXISTS (SELECT 1 FROM flash_sale_campaigns c WHERE c.id = i.campaign_id AND c.status = 'ACTIVE'
                                  AND c.starts_at <= :now AND c.ends_at > :now)""", p);
            if (updated == 0) {
                throw new BusinessException(ErrorCode.FLASH_SALE_SOLD_OUT, details(c));
            }
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void confirm(long sessionId) {
        for (long[] row : purchases("checkout_session_id", sessionId, "RESERVED")) {
            if (setStatus(row[0], "RESERVED", "SOLD") == 1) {
                jdbc.update("""
                        UPDATE flash_sale_items SET reserved_count = reserved_count - 1, sold_count = sold_count + 1,
                               version = version + 1 WHERE id = :iid AND reserved_count >= 1""",
                        new MapSqlParameterSource("iid", row[1]));
            }
        }
    }

    /** Nhả mọi suất của phiên (hết hạn thanh toán / khách hủy nhóm đơn). Trả số suất đã nhả. */
    @Transactional(propagation = Propagation.MANDATORY)
    public int releaseSession(long sessionId) {
        return release("checkout_session_id", sessionId);
    }

    /** Nhả suất của một đơn con bị hủy — suất đã bán cũng trả lại chiến dịch. */
    @Transactional(propagation = Propagation.MANDATORY)
    public int releaseOrder(long orderId) {
        return release("order_id", orderId);
    }

    private int release(String column, long id) {
        int done = 0;
        for (long[] row : purchases(column, id, null)) {
            String from = row[2] == 1 ? "RESERVED" : "SOLD";
            if (setStatus(row[0], from, "RELEASED") == 1) {
                String counter = row[2] == 1 ? "reserved_count" : "sold_count";
                jdbc.update("UPDATE flash_sale_items SET " + counter + " = " + counter + " - 1, version = version + 1 "
                        + "WHERE id = :iid AND " + counter + " >= 1", new MapSqlParameterSource("iid", row[1]));
                done++;
            }
        }
        return done;
    }

    /** {@code {purchaseId, itemId, 1 = RESERVED / 2 = SOLD}} của suất chưa nhả, theo id tăng dần. */
    private List<long[]> purchases(String column, long id, String onlyStatus) {
        String filter = onlyStatus == null ? "status <> 'RELEASED'" : "status = '" + onlyStatus + "'";
        return jdbc.query("SELECT id, flash_sale_item_id, status FROM flash_sale_purchases WHERE " + column + " = :id AND "
                        + filter + " ORDER BY flash_sale_item_id, id", new MapSqlParameterSource("id", id),
                (rs, n) -> new long[] {rs.getLong(1), rs.getLong(2), "RESERVED".equals(rs.getString(3)) ? 1 : 2});
    }

    private int setStatus(long purchaseId, String from, String to) {
        return jdbc.update("UPDATE flash_sale_purchases SET status = :to, updated_at = now() WHERE id = :id AND status = :from",
                new MapSqlParameterSource("id", purchaseId).addValue("from", from).addValue("to", to));
    }

    private static Map<String, Object> details(Claim c) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("variant_id", c.variantId());
        d.put("flash_sale_item_id", c.itemId());
        return d;
    }
}
