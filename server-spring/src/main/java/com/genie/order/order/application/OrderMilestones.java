// Mốc của đơn trên sàn cho dòng thời gian (API_SPEC 7.2 milestones; plan 2026-11-30 C5 Q5) — hàm thuần
package com.genie.order.order.application;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * {@code status} ∈ {@code PLACED, PAID, CONFIRMED, READY_FOR_PICKUP, DELIVERED, CUSTOMER_CONFIRMED, COMPLETED, CANCELLED};
 * mốc chưa có ({@code null}) bị bỏ; mới nhất trước. {@code PAID} chỉ cho đơn online (đơn COD: tiền thu lúc giao — đã có mốc
 * {@code DELIVERED}; đối soát với hãng là việc nội bộ của sàn).
 */
public final class OrderMilestones {

    private OrderMilestones() {
    }

    public record Times(OffsetDateTime createdAt, boolean cod, OffsetDateTime paymentConfirmedAt, OffsetDateTime confirmedAt,
                        OffsetDateTime readyForPickupAt, OffsetDateTime deliveredAt, OffsetDateTime customerConfirmedAt,
                        OffsetDateTime completedAt, OffsetDateTime cancelledAt) {
    }

    public static List<BuyerOrderViews.Event> of(Times t) {
        List<BuyerOrderViews.Event> out = new ArrayList<>(8);
        add(out, "PLACED", t.createdAt());
        if (!t.cod()) {
            add(out, "PAID", t.paymentConfirmedAt());
        }
        add(out, "CONFIRMED", t.confirmedAt());
        add(out, "READY_FOR_PICKUP", t.readyForPickupAt());
        add(out, "DELIVERED", t.deliveredAt());
        add(out, "CUSTOMER_CONFIRMED", t.customerConfirmedAt());
        add(out, "COMPLETED", t.completedAt());
        add(out, "CANCELLED", t.cancelledAt());
        Collections.reverse(out);   // cùng thời điểm (vd khách xác nhận → hoàn tất ngay): mốc sau của vòng đời đứng trước
        out.sort(NEWEST_FIRST);     // sắp xếp ổn định — giữ thứ tự trên cho các mốc trùng giờ
        return out;
    }

    /**
     * Trộn sự kiện của hãng với mốc của đơn, mới nhất trước (sự kiện cùng giờ: hãng trước). Hãng đã báo giao thành công thì
     * bỏ mốc {@code DELIVERED} của đơn khi hiển thị — cùng một việc, trước đây hiện "Giao hàng thành công" hai lần (plan sửa sổ
     * cái L08.04); lịch sử không bị xóa.
     */
    public static List<BuyerOrderViews.Event> merge(List<BuyerOrderViews.Event> carrier, List<BuyerOrderViews.Event> milestones) {
        boolean carrierDelivered = carrier.stream().anyMatch(e -> "DELIVERED".equalsIgnoreCase(e.status()));
        List<BuyerOrderViews.Event> all = new ArrayList<>(carrier.size() + milestones.size());
        all.addAll(carrier);
        for (BuyerOrderViews.Event m : milestones) {
            if (!(carrierDelivered && "DELIVERED".equals(m.status()))) {
                all.add(m);
            }
        }
        all.sort(NEWEST_FIRST);
        return all;
    }

    static final Comparator<BuyerOrderViews.Event> NEWEST_FIRST = Comparator
            .comparing(BuyerOrderViews.Event::occurredAt, Comparator.reverseOrder())
            .thenComparing(e -> BuyerOrderViews.SOURCE_ORDER.equals(e.source()));

    private static void add(List<BuyerOrderViews.Event> out, String status, OffsetDateTime at) {
        if (at != null) {
            out.add(new BuyerOrderViews.Event(status, BuyerOrderViews.SOURCE_ORDER, null, null, at));
        }
    }
}
