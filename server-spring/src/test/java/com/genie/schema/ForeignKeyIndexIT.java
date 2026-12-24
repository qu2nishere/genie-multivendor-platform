package com.genie.schema;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.support.IntegrationTestBase;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Khóa ngoại phải có chỉ mục (plan 2026-12-23 N03). PostgreSQL không tự tạo, nên thêm khóa ngoại mà quên chỉ mục thì câu
 * truy vấn vẫn đúng nhưng quét cả bảng, chỉ lộ ra khi dữ liệu lớn.
 */
class ForeignKeyIndexIT extends IntegrationTestBase {

    private static final String LOOKUP_ONLY = "chỉ ghi ai đã làm, không có câu nào lọc theo cột này";
    private static final String SMALL_TABLE = "bảng vài trăm dòng, quét cả bảng rẻ hơn đọc chỉ mục";

    /** Khóa ngoại cố ý không có chỉ mục → lý do. Thêm dòng mới phải kèm lý do thật. */
    private static final Map<String, String> SKIPPED = Map.ofEntries(
            Map.entry("staff_permissions.granted_by_admin_id", LOOKUP_ONLY),
            Map.entry("withdrawal_requests.approved_by_admin_id", LOOKUP_ONLY),
            Map.entry("withdrawal_requests.processed_by_admin_id", LOOKUP_ONLY),
            Map.entry("review_reports.resolved_by_staff_id", LOOKUP_ONLY),
            Map.entry("platform_settings.updated_by_admin_id", LOOKUP_ONLY),
            Map.entry("ledger_settlements.created_by", LOOKUP_ONLY),
            Map.entry("review_helpful_votes.user_id", "luôn lọc kèm review_id, đã có uq_review_helpful_vote"),
            Map.entry("messages.order_id", "thẻ đơn trong tin nhắn, chỉ đọc theo hội thoại"),
            Map.entry("messages.product_variant_id", "thẻ sản phẩm trong tin nhắn, chỉ đọc theo hội thoại"),
            Map.entry("vendor_profiles.category_id", "chỉ đọc theo shop, không lọc theo ngành"),
            Map.entry("ledger_settlement_items.carrier_claim_id", "chỉ đọc theo phiếu tất toán"),
            Map.entry("category_proposals.vendor_id", SMALL_TABLE),
            Map.entry("category_proposals.parent_category_id", SMALL_TABLE),
            Map.entry("category_proposals.created_category_id", SMALL_TABLE),
            Map.entry("flash_sale_campaigns.vendor_id", SMALL_TABLE),
            Map.entry("home_banners.category_id", SMALL_TABLE));

    @Test
    void everyForeignKeyIsIndexedOrSkippedWithAReason() {
        List<String> missing = jdbc.queryForList("""
                SELECT c.conrelid::regclass || '.' || a.attname
                FROM pg_constraint c
                JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
                WHERE c.contype = 'f' AND c.connamespace = 'public'::regnamespace
                  AND NOT EXISTS (SELECT 1 FROM pg_index i WHERE i.indrelid = c.conrelid AND i.indkey[0] = c.conkey[1])
                """, String.class);
        assertThat(new TreeSet<>(missing))
                .as("Khóa ngoại thiếu chỉ mục: thêm chỉ mục trong migration mới, hoặc ghi lý do vào SKIPPED. "
                        + "Dòng thừa trong SKIPPED cũng phải bỏ.")
                .isEqualTo(new TreeSet<>(SKIPPED.keySet()));
    }

    /** Năm câu chính phải đi bằng chỉ mục dù bảng test còn ít dòng (tắt quét tuần tự để thấy có đường khác). */
    @Test
    void mainQueriesCanUseTheIndexes() {
        Map<String, String> queries = Map.of(
                "SELECT * FROM order_items WHERE order_id = ANY ('{1}'::bigint[]) ORDER BY order_id, id", "idx_order_items_order",
                "SELECT * FROM product_images WHERE product_id IN (1, 2) AND variant_id IS NULL", "idx_product_images_product",
                "SELECT * FROM financial_ledger WHERE order_id = 1", "idx_financial_ledger_order",
                "SELECT * FROM coin_transactions WHERE user_id = 1 ORDER BY created_at DESC, id DESC", "idx_coin_transactions_user",
                "SELECT * FROM product_view_stats WHERE vendor_id = 1 AND stat_date > now()::date - 7",
                "idx_product_view_stats_vendor_stat_date");
        queries.forEach((sql, index) -> assertThat(planOf(sql)).as(sql).contains(index));
    }

    private String planOf(String sql) {
        return jdbc.execute((java.sql.Connection con) -> {
            try (var st = con.createStatement()) {
                st.execute("SET enable_seqscan = off");
                try (var rs = st.executeQuery("EXPLAIN " + sql)) {
                    StringBuilder plan = new StringBuilder();
                    while (rs.next()) {
                        plan.append(rs.getString(1)).append('\n');
                    }
                    return plan.toString();
                } finally {
                    st.execute("RESET enable_seqscan");
                }
            }
        });
    }
}
