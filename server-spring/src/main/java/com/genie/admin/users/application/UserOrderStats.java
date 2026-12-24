package com.genie.admin.users.application;

import java.util.Collection;
import java.util.Map;

/**
 * Cổng đảo ngược (plan B1 D10): số đơn đã đặt của từng người dùng cho cột "Số đơn" ở {@code /admin/users}, module
 * {@code order} cài.
 */
public interface UserOrderStats {

    /** {@code userId → số đơn}; người không có trong map coi như 0. */
    Map<Long, Integer> orderCounts(Collection<Long> userIds);
}
