package com.genie.order.order.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.support.refund.domain.RefundStatus;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Danh sách "yêu cầu trả hàng đang mở" của order (SQL, C5) phải trùng {@link RefundStatus#OPEN} của support (plan C8 D25) —
 * order không import support nên giữ đồng bộ bằng test này.
 */
class OpenRefundStatusesTest {

    static Set<String> parse(String sqlList) {
        return Arrays.stream(sqlList.replaceAll("[()' ]", "").split(",")).collect(Collectors.toSet());
    }

    @Test
    void orderAndSupportAgreeOnOpenStatuses() {
        Set<String> support = RefundStatus.OPEN.stream().map(Enum::name).collect(Collectors.toSet());
        assertThat(parse(OrderReadFacts.OPEN_REFUND_STATUSES)).isEqualTo(support);
    }
}
