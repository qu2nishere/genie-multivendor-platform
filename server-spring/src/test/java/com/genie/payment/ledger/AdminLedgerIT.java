// Sổ cái cho nhân viên — API_SPEC 11.9 (plan C10 D8, Q04.03): cursor không trùng / sót khi có dòng mới, lọc, tổng, CSV.
package com.genie.payment.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.domain.UserRole;
import com.genie.order.cart.CartTestSupport;
import com.genie.support.TestDataBuilder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class AdminLedgerIT extends CartTestSupport {

    @Autowired
    ObjectMapper mapper;

    String ref;

    @BeforeEach
    void entries() {
        ref = "TR-LEDGER-" + TestDataBuilder.uniqueWord().toUpperCase();
        // 5 cặp bút toán cân (Nợ = Có) của một đơn
        for (int i = 1; i <= 5; i++) {
            post("ESCROW_IN", ref, "GATEWAY_CLEARING", 100_000L * i, 0);
            post("ESCROW_IN", ref, "ESCROW_LIABILITY", 0, 100_000L * i);
        }
        post("COMMISSION", ref + "-X", "COMMISSION_REVENUE", 0, 5_000);
    }

    private void post(String event, String reference, String account, long debit, long credit) {
        // balance_after = số dư lũy kế đúng của tài khoản (LedgerPosterIT kiểm chuỗi số dư trên cả CSDL dùng chung)
        jdbc.update("INSERT INTO financial_ledger (event_type, reference_id, account, debit, credit, balance_after, created_at) "
                + "VALUES (?, ?, ?, ?, ?, coalesce((SELECT balance_after FROM financial_ledger WHERE account = ? "
                + "ORDER BY seq DESC LIMIT 1), 0) + ? - ?, now())", event, reference, account, debit, credit, account, debit,
                credit);
    }

    private String staff(String... permissions) {
        long id = customer();
        jdbc.update("UPDATE users SET role = 'STAFF' WHERE id = ?", id);
        jdbc.update("INSERT INTO admin_profiles (user_id, full_name, is_active_moderator, staff_title, created_at, updated_at) "
                + "VALUES (?, 'Kế toán test', FALSE, NULL, now(), now())", id);
        Long admin = jdbc.queryForObject("SELECT id FROM users WHERE email = 'yen.dh@genie.example'", Long.class);
        for (String p : permissions) {
            jdbc.update("INSERT INTO staff_permissions (staff_user_id, permission, granted_by_admin_id, granted_at) "
                    + "VALUES (?, ?, ?, now())", id, p, admin);
        }
        return "Bearer " + jwtService.issue(id, UserRole.STAFF, 1L).token();
    }

    private ResultActions call(String token, String path) throws Exception {
        return mvc.perform(get("/api/v1/admin/ledger-entries" + path).header(HttpHeaders.AUTHORIZATION, token));
    }

    private JsonNode json(ResultActions r) throws Exception {
        return mapper.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void cursorPagesNeitherRepeatNorSkipWhenNewRowsArrive() throws Exception {
        String token = staff("VIEW_FINANCE");
        List<Long> seen = new ArrayList<>();
        JsonNode page = json(call(token, "?event_type=ESCROW_IN&q=" + ref + "&limit=4").andExpect(status().isOk()));
        page.get("data").forEach(n -> seen.add(n.get("seq").asLong()));
        assertThat(page.at("/pagination/has_more").asBoolean()).isTrue();
        // dòng mới ghi giữa hai trang (seq lớn hơn) không được chen vào trang sau
        post("ESCROW_IN", ref, "GATEWAY_CLEARING", 1, 0);
        String cursor = page.at("/pagination/next_cursor").asText();
        while (true) {
            page = json(call(token, "?event_type=ESCROW_IN&q=" + ref + "&limit=4&cursor=" + cursor));
            page.get("data").forEach(n -> seen.add(n.get("seq").asLong()));
            if (!page.at("/pagination/has_more").asBoolean()) {
                break;
            }
            cursor = page.at("/pagination/next_cursor").asText();
        }
        assertThat(seen).hasSize(10).doesNotHaveDuplicates().isSortedAccordingTo((a, b) -> Long.compare(b, a));
        Set<Long> unique = new HashSet<>(seen);
        assertThat(unique).hasSize(10);
    }

    @Test
    void filtersAndSummaryCoverTheWholeFilter() throws Exception {
        String token = staff("VIEW_FINANCE");
        call(token, "?q=" + ref.toLowerCase() + "&limit=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.summary.debit_total").value(1_500_000))
                .andExpect(jsonPath("$.summary.credit_total").value(1_505_000));
        call(token, "?event_type=ESCROW_IN&q=" + ref).andExpect(jsonPath("$.data.length()").value(10))
                .andExpect(jsonPath("$.data[0].reference").value(ref))
                .andExpect(jsonPath("$.data[0].event_type").value("ESCROW_IN"))
                .andExpect(jsonPath("$.data[0].debit").doesNotExist())
                .andExpect(jsonPath("$.data[0].credit").value(500_000))
                .andExpect(jsonPath("$.summary.debit_total").value(1_500_000))
                .andExpect(jsonPath("$.summary.credit_total").value(1_500_000));
        call(token, "?event_type=COMMISSION&q=" + ref).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].account").value("COMMISSION_REVENUE"));
        call(token, "?q=" + ref + "&from=2000-01-01&to=2000-01-31").andExpect(jsonPath("$.data.length()").value(0));
        call(token, "?event_type=NOPE").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
        call(token, "?limit=101").andExpect(status().isUnprocessableEntity());
        call(token, "?cursor=@@@").andExpect(status().isUnprocessableEntity());
        call(token, "?from=2026-06-09&to=2026-06-01").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void onlyFinanceStaffCanReadOrExport() throws Exception {
        String dashboardOnly = staff("VIEW_DASHBOARD");
        call(dashboardOnly, "").andExpect(status().isForbidden());
        call(dashboardOnly, "/export").andExpect(status().isForbidden());
    }

    @Test
    void csvExportStreamsTheFilteredRows() throws Exception {
        String body = call(staff("VIEW_FINANCE"), "/export?q=" + ref).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("so-cai-tai-chinh.csv")))
                .andExpect(header().doesNotExist("X-Truncated"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String[] lines = body.split("\r\n");
        assertThat(lines[0]).startsWith("\uFEFFSố thứ tự,");
        assertThat(lines).hasSize(12);
        assertThat(body).contains("COMMISSION_REVENUE").contains(ref + ",GATEWAY_CLEARING,500000,");
    }
}
