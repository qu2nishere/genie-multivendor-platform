// Đầu ra API 7.1–7.4, 6.13 (snake_case qua JacksonConfig) — plan 2026-11-30 C5 mục 3.3
package com.genie.order.order.application;

import java.time.OffsetDateTime;
import java.util.List;

/** Các record đầu ra cho đơn mua của khách — đặt chung một file cho dễ đối chiếu với API_SPEC. */
public final class BuyerOrderViews {

    public static final String SOURCE_ORDER = "ORDER";
    public static final String SOURCE_CARRIER = "CARRIER";

    private BuyerOrderViews() {
    }

    /** {@code $ShopMini} — {@code id} = {@code vendor_profiles.id}. */
    public record ShopMini(long id, String name, boolean isMall) {
    }

    /** {@code $OrderItem}; {@code paidUnitPrice} chỉ có ở chi tiết (7.2). */
    public record Item(long id, long productId, long variantId, String productSlug, String productName, String imageUrl,
                       String variantName, int quantity, long unitPrice, Long paidUnitPrice) {
    }

    /** Thẻ đơn (7.1). */
    public record Summary(long id, String code, Long checkoutSessionId, String status, String paymentMethod, ShopMini shop,
                          List<Item> items, long subtotal, long shippingFee, long discountTotal, long grandTotal,
                          OffsetDateTime paymentExpiresAt, OffsetDateTime deliveredAt, OffsetDateTime customerConfirmedAt,
                          boolean isReviewed, List<String> allowedActions) {
    }

    /** {@code discountTotal} = shop + sàn + giảm phí ship + Điểm (tổng); bốn dòng tách riêng theo policy mục 6. */
    public record Money(long subtotal, long shippingFee, long discountTotal, long shopDiscount, long platformDiscount,
                        long freeshipDiscount, long coinDiscount, long grandTotal) {
    }

    public record Address(String recipientName, String phoneNumber, String fullAddress) {
    }

    /** Một dòng hành trình — {@code source} ∈ {@code ORDER, CARRIER}; mốc của đơn có {@code description = null}. */
    public record Event(String status, String source, String description, String location, OffsetDateTime occurredAt) {
    }

    public record Shipment(String carrier, String trackingCode, OffsetDateTime estimatedDeliveryAt,
                           OffsetDateTime deliveredAt, List<Event> events) {
    }

    /** Yêu cầu trả hàng mới nhất của đơn (7.2 {@code refund_request}) — phần C8 còn thiếu trả {@code null}. */
    public record RefundSummary(long id, String code, String status, String requestType, String reasonCode,
                                long refundAmount, String shopMessage, String messageFrom, String closeReason,
                                OffsetDateTime deadlineAt, String refundBankMasked, OffsetDateTime resolvedAt) {
    }

    /** Trang theo dõi đơn (7.2). */
    public record Detail(long id, String code, Long checkoutSessionId, String status, String paymentMethod, ShopMini shop,
                         List<Item> items, long subtotal, long shippingFee, long discountTotal, long grandTotal,
                         OffsetDateTime paymentExpiresAt, OffsetDateTime deliveredAt, OffsetDateTime customerConfirmedAt,
                         boolean isReviewed, List<String> allowedActions, OffsetDateTime placedAt, Money money,
                         Address shippingAddress, Shipment shipment, List<Event> milestones,
                         OffsetDateTime escrowReleaseAt, boolean returnWindowClosed, RefundSummary refundRequest,
                         String cancelReason, String cancelledBy, OffsetDateTime cancelledAt, String note,
                         OffsetDateTime completedAt, OffsetDateTime returnDecisionDueAt, LostParcel lostParcel,
                         HandoverPolicy.Handover handover) {
    }

    /**
     * Hãng báo thất lạc kiện chiều đi (policy 10.6 — API 11.19): {@code VERIFYING} = Genie đang xác minh, {@code CONFIRMED} =
     * đã xác nhận mất (đơn hủy, hoàn tiền / không thu tiền COD). Không có hoặc hãng đã tìm thấy → {@code null}.
     */
    public record LostParcel(String status, OffsetDateTime reportedAt, boolean cod) {
    }

    /** 7.3 — {@code refundInitiated}: đơn đã trả tiền online, tiền sẽ được hoàn. */
    public record CancelResult(String status, boolean refundInitiated, List<Long> cancelledOrderIds) {
    }

    /** 6.13 */
    public record CancelSessionResult(List<Long> cancelledOrderIds) {
    }

    /** 7.4 — {@code message = COD_AWAITING_REMITTANCE} khi đơn COD chưa đối soát. */
    public record ConfirmResult(String status, OffsetDateTime completedAt, boolean escrowReleased, String message) {
    }
}
