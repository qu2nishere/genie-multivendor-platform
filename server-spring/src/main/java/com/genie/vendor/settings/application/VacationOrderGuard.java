package com.genie.vendor.settings.application;

import java.util.List;

/**
 * Cổng đảo ngược: đơn của shop chưa bàn giao vận chuyển — chặn bật chế độ nghỉ (UC-VND-19; plan C10 D1–D2,
 * {@code 409 GNE-VND-4092}). Module {@code order} cài ({@code order → vendor} đã có; vendor không import order).
 * Chưa có cài đặt → không chặn.
 */
public interface VacationOrderGuard {

    /** Mã đơn chưa bàn giao (tối đa 20, mới trước); rỗng = được nghỉ. */
    List<String> pendingOrderCodes(long vendorUserId);
}
