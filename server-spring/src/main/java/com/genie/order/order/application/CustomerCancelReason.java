// Lý do khách hủy đơn — API_SPEC 16.4 nhóm "Hủy đơn (khách)" (plan 2026-11-30 C5 Q6)
package com.genie.order.order.application;

import com.genie.common.error.InvalidRequestException;

public enum CustomerCancelReason {
    CHANGE_OF_MIND, CHANGE_ADDRESS, CHANGE_VARIANT, FOUND_BETTER_PRICE, OTHER;

    public static final int MAX_NOTE = 500;

    /** Kiểm mã + ghi chú (bắt buộc khi {@code OTHER}, ≤ 500 ký tự) → {@code 422 GNE-VAL-4220}. Trả ghi chú đã cắt khoảng trắng. */
    public static String validate(String reasonCode, String note) {
        CustomerCancelReason reason;
        try {
            reason = reasonCode == null ? null : valueOf(reasonCode.trim());
        } catch (IllegalArgumentException e) {
            reason = null;
        }
        if (reason == null) {
            throw InvalidRequestException.of("reason_code", "INVALID", reasonCode, "Chọn lý do hủy đơn.");
        }
        String n = note == null || note.isBlank() ? null : note.trim();
        if (reason == OTHER && n == null) {
            throw InvalidRequestException.of("note", "REQUIRED", null, "Nhập lý do hủy đơn.");
        }
        if (n != null && n.length() > MAX_NOTE) {
            throw InvalidRequestException.of("note", "TOO_LONG", null, "Ghi chú tối đa 500 ký tự.");
        }
        return n;
    }
}
