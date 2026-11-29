package com.genie.payment.sepay.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/**
 * BankTransaction — sổ giao dịch ngân hàng của sàn do webhook SePay báo về (ENTITY 6.9; plan C3 D8, V28). Mỗi webhook một
 * dòng, ghi TRƯỚC khi khớp nghiệp vụ; {@code sepayId} UNIQUE chống webhook gửi lại.
 */
@Entity
@Table(name = "bank_transactions")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class BankTransaction {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long sepayId;                     // `id` của SePay

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private TransferType transferType;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;                // transferAmount

    @Column(length = 1000)
    private String content;                   // NULLABLE — nội dung chuyển khoản

    @Column(length = 100)
    private String code;                      // NULLABLE — mã SePay tự nhận diện

    @Column(length = 100)
    private String referenceCode;             // NULLABLE — mã giao dịch ngân hàng

    @Column(length = 50)
    private String accountNumber;             // NULLABLE

    @Column(length = 100)
    private String gateway;                   // NULLABLE — tên ngân hàng

    private OffsetDateTime transactionDate;   // NULLABLE

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private BankTransferMatchType matchedType; // NULLABLE

    private Long matchedId;                   // NULLABLE

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BankTransactionStatus status;

    @Column(length = 500)
    private String note;                      // NULLABLE — lý do không khớp

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String rawJson;                   // body webhook nguyên văn

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private OffsetDateTime updatedAt;

    /** Đã khớp với một đối tượng nghiệp vụ — ENTITY 6.9 */
    public void matched(BankTransferMatchType type, long id) {
        this.matchedType = type;
        this.matchedId = id;
        this.status = BankTransactionStatus.MATCHED;
        this.note = null;
    }

    /** Không khớp được — chờ Staff (ghi lý do) — ENTITY 6.9 */
    public void unmatched(String note) {
        this.status = BankTransactionStatus.UNMATCHED;
        this.note = note == null || note.length() <= 500 ? note : note.substring(0, 500);
    }

    /** Không liên quan nghiệp vụ nào (vd tiền ra không mang mã của sàn) — ENTITY 6.9 */
    public void ignored(String note) {
        this.status = BankTransactionStatus.IGNORED;
        this.note = note;
    }
}
