package com.genie.payment.vnpay.domain;

import jakarta.persistence.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/**
 * PaymentRefund — sinh từ ENTITY.md (nguồn sự thật), xem plan/2026-11-14/server-spring/implement-entity.md.
 */
@Entity
@Table(name = "payment_refunds")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class PaymentRefund {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                          // Khoá chính

    private Long paymentTransactionId;        // NULLABLE — FK → payment_transactions.id — giao dịch gốc (VNPay / VietQR); COD = NULL (V32)

    @Column(nullable = false)
    private Long refundRequestId;             // FK → refund_requests.id, UNIQUE — mỗi yêu cầu một lệnh hoàn, thử lại dùng chính dòng này (V32)

    @Column(length = 255)
    private String gatewayRefundId;           // NULLABLE — Mã hoàn tiền bên cổng thanh toán cấp (chuyển khoản tay = NULL)

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;                // Số tiền hoàn của lần này

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentRefundStatus status;       // PENDING / SUCCESS / FAILED

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private PaymentRefundMethod method = PaymentRefundMethod.VNPAY_API; // VNPAY_API (gọi API hoàn) | MANUAL_TRANSFER (Staff chuyển khoản, SePay xác nhận) — plan C8 D10, D11

    @Column(length = 100)
    private String bankReference;             // NULLABLE — mã giao dịch ngân hàng của lệnh chuyển tay (SePay referenceCode / Staff nhập)

    @Column(length = 64)
    private String requestId;                 // NULLABLE — vnp_RequestId của lần gọi API hoàn gần nhất

    @Column(nullable = false)
    @Builder.Default
    private Integer attempts = 0;             // Số lần đã gọi API hoàn

    @Column(length = 255)
    private String failureReason;             // NULLABLE — mã / lời nhắn lỗi gần nhất của cổng

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;          // Thời điểm tạo lệnh hoàn

    private OffsetDateTime completedAt;        // NULLABLE — Thời điểm hoàn xong (SUCCESS)
    // ===== Phương thức nghiệp vụ (Domain Methods — ngăn Operations của Class Diagram) =====
    // Getter/Setter do Lombok sinh, KHÔNG vẽ trên diagram; chỉ vẽ các phương thức dưới đây.

    /** Cổng xác nhận hoàn tiền — UC-SUP-04 */
    public void markSuccess(String gatewayRefundId) {
        this.status = PaymentRefundStatus.SUCCESS;
        this.gatewayRefundId = gatewayRefundId;
    }

    /** Hoàn xong (cổng / chuyển khoản tay) kèm thời điểm và mã ngân hàng — UC-SUP-04 (plan C8 D10, D11) */
    public void markSuccess(String gatewayRefundId, String bankReference, OffsetDateTime now) {
        if (this.status == PaymentRefundStatus.SUCCESS) throw new IllegalStateException("Lệnh hoàn đã thành công");
        markSuccess(gatewayRefundId);
        this.bankReference = bankReference;
        this.failureReason = null;
        this.completedAt = now;
    }

    /** Hoàn tiền thất bại — chuyển xử lý tay — UC-SUP-04 */
    public void markFailed() {
        this.status = PaymentRefundStatus.FAILED;
    }

    /** Cổng từ chối / lỗi mạng, ghi lý do — UC-SUP-04 (plan C8 D10) */
    public void markFailed(String reason) {
        markFailed();
        this.failureReason = reason == null ? null : reason.substring(0, Math.min(reason.length(), 255));
    }

    /** Bắt đầu một lần gọi API hoàn (lần đầu hoặc thử lại sau FAILED) — UC-SUP-04 (plan C8 D10) */
    public void startAttempt(String requestId) {
        if (this.status == PaymentRefundStatus.SUCCESS) throw new IllegalStateException("Lệnh hoàn đã thành công");
        this.status = PaymentRefundStatus.PENDING;
        this.requestId = requestId;
        this.attempts = this.attempts == null ? 1 : this.attempts + 1;
    }

    /** Lệnh chuyển khoản tay (VietQR / COD) — UC-SUP-04 */
    public boolean isManual() {
        return this.method == PaymentRefundMethod.MANUAL_TRANSFER;
    }
}
