package com.genie.admin.users.application;

import java.util.Collection;
import java.util.Map;

/**
 * Cổng đảo ngược (plan B1 D10): số lần bị cảnh báo vi phạm cho cột "Cảnh báo". Có hai nguồn, cộng lại theo người: đánh giá
 * bị ẩn ({@link HiddenReviewStats}) và khiếu nại shop thua (module {@code support}).
 */
public interface UserWarningStats {

    /** {@code userId → số cảnh báo}; người không có trong map coi như 0. */
    Map<Long, Integer> warningCounts(Collection<Long> userIds);
}
