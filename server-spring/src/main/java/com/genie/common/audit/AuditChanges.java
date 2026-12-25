package com.genie.common.audit;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * So ảnh chụp trước / sau của một đối tượng → {@code details.changes {trường: {from, to}}} mà màn Nhật ký đọc được
 * (API_SPEC 11.10). Giá trị ghi dạng chuỗi, trống là {@code "null"}; chỉ giữ trường thật sự đổi, theo thứ tự của {@code after}.
 */
public final class AuditChanges {

    private AuditChanges() {
    }

    public static Map<String, Object> diff(Map<String, ?> before, Map<String, ?> after) {
        Map<String, Object> changes = new LinkedHashMap<>();
        after.forEach((field, now) -> {
            Object old = before.get(field);
            if (!Objects.equals(old, now)) {
                changes.put(field, Map.of("from", String.valueOf(old), "to", String.valueOf(now)));
            }
        });
        return changes;
    }
}
