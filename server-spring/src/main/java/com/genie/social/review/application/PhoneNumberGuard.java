// Chặn số điện thoại trong phản hồi của shop (UC-SOC-04 b3; API_SPEC 10.8 GNE-SOC-4221; plan 2026-11-28 C7 R04.01, D11)
package com.genie.social.review.application;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hàm thuần. Ứng viên = cụm 9–13 chữ số (có thể mở đầu {@code +}, giữa các số cho phép MỘT khoảng trắng / {@code .} /
 * {@code -}), không dính chữ số khác ở hai đầu. Chuẩn hóa bỏ dấu ngăn rồi so với dạng SĐT Việt Nam:
 * di động {@code 0[35789]} + 8 số, cố định {@code 02} + 9 số, hoặc cùng dạng với mã quốc gia {@code 84} / {@code +84}.
 * Mã đơn {@code TR-20260608-000141} (14 số liền), giá tiền {@code 1.500.000} (7 số) không bị chặn.
 */
public final class PhoneNumberGuard {

    private static final Pattern CANDIDATE = Pattern.compile("(?<!\\d)\\+?\\d(?:[ .\\-]?\\d){8,12}(?!\\d)");
    private static final Pattern VN_PHONE = Pattern.compile("(?:0|84)(?:[35789]\\d{8}|2\\d{9})");

    private PhoneNumberGuard() {
    }

    public static boolean containsPhone(String text) {
        if (text == null) {
            return false;
        }
        Matcher m = CANDIDATE.matcher(text);
        while (m.find()) {
            String digits = m.group().replaceAll("\\D", "");
            if (VN_PHONE.matcher(digits).matches()) {
                return true;
            }
        }
        return false;
    }
}
