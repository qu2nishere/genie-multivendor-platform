// Tính tiền hoàn của một yêu cầu (UC-SUP-01 b7, UC-SUP-04; plan C8 D3, N2, U02.02) — hàm thuần, không đọc CSDL
package com.genie.support.refund.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.order.order.application.OrderRefundFacade;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mỗi dòng đơn đã chốt lúc đặt: {@code gross} (tiền hàng sau voucher shop — phần nằm trong ký quỹ), hoa hồng, voucher sàn và
 * Điểm phân bổ cho dòng. Trả {@code q} món khi đã hoàn {@code c} món trước đó (dòng mua {@code n} món) → mỗi khoản lấy
 * {@code ⌊X·(c+q)/n⌋ − ⌊X·c/n⌋}: cộng dồn mọi lần hoàn của một dòng luôn đúng bằng {@code X} (không lệch làm tròn — TS 14).
 * <ul>
 *   <li>Tiền khách nhận cho dòng = {@code gross − voucher sàn − Điểm} (= {@code (line_total − prorated_discount) × q/n}); Điểm
 *   phân bổ được hoàn lại thành Điểm.</li>
 *   <li>Phí ship khách đã trả ({@code shipping_fee − shipping_discount}) chỉ hoàn khi lần này trả nốt <b>toàn bộ</b> đơn — mọi
 *   lý do của khách đều là lỗi shop / vận chuyển (D3).</li>
 *   <li>Tổng tiền hoàn ≤ tiền khách còn trả ở đơn ({@code netPaid}) — vượt → {@code 422 GNE-SUP-4222}.</li>
 * </ul>
 */
public final class RefundAmounts {

    /** Một dòng muốn trả. */
    public record Request(long orderItemId, int quantity) {
    }

    /** Kết quả một dòng. */
    public record Line(long orderItemId, long variantId, int quantity, long cash, long gross, long commission,
                       long platform, long coin) {
    }

    /** Kết quả cả yêu cầu. */
    public record Breakdown(List<Line> lines, long gross, long commission, long platform, long coin, long shipping,
                            long cash, boolean wholeOrder) {
    }

    private RefundAmounts() {
    }

    /**
     * @param claimed số món đã hoàn / đang chờ hoàn của từng dòng (các yêu cầu khác của đơn)
     */
    public static Breakdown compute(OrderRefundFacade.Snapshot order, List<Request> requests, Map<Long, Integer> claimed) {
        if (requests == null || requests.isEmpty()) {
            throw exceeded("Chọn ít nhất một sản phẩm muốn trả.");
        }
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (Request r : requests) {
            if (r.quantity() <= 0) {
                throw exceeded("Số lượng trả phải lớn hơn 0.");
            }
            merged.merge(r.orderItemId(), r.quantity(), Integer::sum);
        }
        List<Line> lines = new ArrayList<>();
        long gross = 0;
        long commission = 0;
        long platform = 0;
        long coin = 0;
        long cash = 0;
        for (Map.Entry<Long, Integer> e : merged.entrySet()) {
            OrderRefundFacade.Item item = order.item(e.getKey())
                    .orElseThrow(() -> exceeded("Sản phẩm không thuộc đơn hàng này."));
            int n = item.quantity();
            int c = claimed.getOrDefault(item.id(), 0);
            int q = e.getValue();
            if (c + q > n) {
                throw exceeded("Số lượng trả vượt phần còn lại của sản phẩm " + item.productName() + " (còn " + (n - c)
                        + ").");
            }
            long g = share(item.gross(), c, q, n);
            long cm = share(item.commission(), c, q, n);
            long p = share(item.platformDiscount(), c, q, n);
            long k = share(item.coinDiscount(), c, q, n);
            long paid = g - p - k;
            if (paid < 0) {
                throw new IllegalStateException("Dòng " + item.id() + " có giảm giá vượt tiền hàng");
            }
            lines.add(new Line(item.id(), item.variantId(), q, paid, g, cm, p, k));
            gross += g;
            commission += cm;
            platform += p;
            coin += k;
            cash += paid;
        }
        boolean whole = order.items().stream()
                .allMatch(i -> claimed.getOrDefault(i.id(), 0) + merged.getOrDefault(i.id(), 0) >= i.quantity());
        long shipping = whole ? Math.max(0, order.shippingFee() - order.shippingDiscount()) : 0;
        cash += shipping;
        if (cash > order.netPaid()) {
            throw exceeded("Số tiền hoàn vượt số tiền còn lại của đơn.");
        }
        return new Breakdown(List.copyOf(lines), gross, commission, platform, coin, shipping, cash, whole);
    }

    /** {@code ⌊total·(c+q)/n⌋ − ⌊total·c/n⌋} — phần của {@code q} món khi đã lấy {@code c} món trước. */
    static long share(long total, int c, int q, int n) {
        if (n <= 0) {
            return 0;
        }
        return Math.floorDiv(Math.multiplyExact(total, (long) c + q), n) - Math.floorDiv(Math.multiplyExact(total, c), n);
    }

    private static BusinessException exceeded(String message) {
        return new BusinessException(ErrorCode.REFUND_QUANTITY_EXCEEDED, message);
    }
}
