package com.genie.payment.cod;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.refund.RefundTestSupport;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

/** Danh sách phiên COD dài hơn một trang: mở được tới dòng cuối, số "đang chờ" tính trên mọi trang (plan 2026-12-23 U04.02). */
class CodRemittanceListIT extends RefundTestSupport {

    private String staff;
    private long doneBefore;

    @BeforeEach
    void seed() throws Exception {
        staff = staffToken("PROCESS_PAYOUT");
        // cơ sở dữ liệu dùng chung giữa các lớp test nên mọi con số đều so theo phần có sẵn
        doneBefore = count("DONE");
        String tag = "LIST" + System.nanoTime();
        jdbc.update("""
                INSERT INTO cod_remittances (remittance_code, carrier_type, received_amount, bank_reference, received_at,
                                             status, created_at)
                SELECT ? || n, 'GHN', 1000 * n, ? || n, now() - n * interval '1 minute',
                       CASE WHEN n <= 100 THEN 'WAITING' ELSE 'DONE' END, now()
                FROM generate_series(1, 125) n""", tag, tag);
    }

    private long count(String status) {
        return jdbc.queryForObject("SELECT count(*) FROM cod_remittances WHERE status = ?", Long.class, status);
    }

    private ResultActions list(String query) throws Exception {
        return mvc.perform(get("/api/v1/admin/cod-remittances" + query)
                .header(HttpHeaders.AUTHORIZATION, staff));
    }

    @Test
    void waitingSummaryIsTheSameOnEveryPage() throws Exception {
        long count = count("WAITING");
        long amount = jdbc.queryForObject("SELECT sum(received_amount) FROM cod_remittances WHERE status = 'WAITING'",
                Long.class);
        assertThat(count).isGreaterThanOrEqualTo(100);
        for (int page : List.of(1, 3)) {
            list("?size=20&page=" + page).andExpect(status().isOk())
                    .andExpect(jsonPath("$.summary.waiting_count").value(count))
                    .andExpect(jsonPath("$.summary.waiting_amount").value(amount));
        }
    }

    @Test
    void everyRowIsReachableOnceAcrossPages() throws Exception {
        long total = count("WAITING") + count("DONE");
        Set<Number> ids = new HashSet<>();
        int rows = 0;
        for (int page = 1; page <= (total + 19) / 20; page++) {
            List<Number> found = com.jayway.jsonpath.JsonPath.read(list("?size=20&page=" + page)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.pagination.total_items").value(total))
                    .andReturn().getResponse().getContentAsString(), "$.data[*].id");
            rows += found.size();
            ids.addAll(found);
        }
        assertThat(rows).isEqualTo((int) total);
        assertThat(ids).hasSize((int) total);
    }

    @Test
    void statusFilterNarrowsRowsAndTotalButNotTheSummary() throws Exception {
        long waiting = count("WAITING");
        list("?status=DONE&size=100").andExpect(status().isOk())
                .andExpect(jsonPath("$.pagination.total_items").value(doneBefore + 25))
                .andExpect(jsonPath("$.data[?(@.status != 'DONE')]").isEmpty())
                .andExpect(jsonPath("$.summary.waiting_count").value(waiting));
        list("?status=KHAC").andExpect(status().is4xxClientError());
    }
}
