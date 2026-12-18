// Lệnh xếp một email giao dịch vào outbox (UC-NOT-03; plan 2026-12-06 C11 D4)
package com.genie.notification.email.application;

import com.genie.common.mail.MailTemplate;
import java.util.Map;

/**
 * @param userId        người nhận ({@code users.id}) — email / tên / ngôn ngữ đọc lúc xếp hàng (D9)
 * @param template      mẫu
 * @param variables     biến của mẫu — <b>chỉ giá trị JSON an toàn</b> (chuỗi đã định dạng, số, danh sách, map); không
 *                      OTP, token, số tài khoản đầy đủ (N5). Biến {@code name} tự thêm nếu thiếu
 * @param referenceType đối tượng nghiệp vụ ({@code ORDER}, {@code CHECKOUT_SESSION}, {@code REFUND_REQUEST}…)
 * @param referenceId   id đối tượng — cùng {@code referenceType} tạo khóa chống trùng cho mẫu "một lần" (D10)
 */
public record MailCommand(long userId, MailTemplate template, Map<String, Object> variables, String referenceType,
                          String referenceId) {

    public MailCommand {
        variables = variables == null ? Map.of() : variables;
    }

    public static MailCommand of(long userId, MailTemplate template, Map<String, Object> variables,
                                 String referenceType, Object referenceId) {
        return new MailCommand(userId, template, variables, referenceType,
                referenceId == null ? null : String.valueOf(referenceId));
    }
}
