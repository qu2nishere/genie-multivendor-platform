// Che tên người đánh giá ẩn danh (UC-SOC-03 b5; plan 2026-11-28 C7 D5; API_SPEC 5.8 "L***g", 11.5 reviewer_masked)
package com.genie.social.review.application;

/** Hàm thuần — không phụ thuộc Spring. */
public final class ReviewNames {

    private ReviewNames() {
    }

    /**
     * Ký tự đầu + {@code ***} + ký tự cuối (theo code point — giữ nguyên chữ có dấu / emoji). Một ký tự → {@code "x***"};
     * rỗng → {@code "***"}.
     */
    public static String mask(String name) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty()) {
            return "***";
        }
        int[] cps = n.codePoints().toArray();
        String first = new String(cps, 0, 1);
        if (cps.length == 1) {
            return first + "***";
        }
        return first + "***" + new String(cps, cps.length - 1, 1);
    }

    /** Tên hiển thị trên trang công khai / Seller: ẩn tên → che, ngược lại tên thật (thiếu tên → che email). */
    public static String display(String fullName, String email, boolean anonymous) {
        String name = fullName == null || fullName.isBlank() ? null : fullName.strip();
        if (anonymous) {
            return mask(name != null ? name : localPart(email));
        }
        return name != null ? name : mask(localPart(email));
    }

    private static String localPart(String email) {
        if (email == null) {
            return "";
        }
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : email;
    }
}
