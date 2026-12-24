package com.genie.catalog.product.domain;

import jakarta.persistence.*;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import com.genie.catalog.category.domain.Category;

/**
 * Product — sinh từ ENTITY.md (nguồn sự thật), xem plan/2026-11-14/server-spring/implement-entity.md.
 * D2: bỏ trường điều hướng sang module khác: vendorProfile — dùng cột Long *Id tương ứng.
 */
@Entity
@Table(name = "products")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class Product {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                          // Khoá chính

    @Column(nullable = false)
    private Long vendorId;                    // FK → users.id (của vendor) — sản phẩm này thuộc shop nào

    @Column(name = "category_id")   // D8: trùng tên logic với @JoinColumn chỉ-đọc
    private Long categoryId;                  // NULLABLE — FK → categories.id, danh mục của sản phẩm

    @Column(nullable = false, length = 255)
    private String name;                      // Tên sản phẩm hiển thị

    @Column(columnDefinition = "TEXT")
    private String description;               // NULLABLE — Mô tả chi tiết, có thể chứa HTML

    @Column(length = 255)
    private String brand;                     // NULLABLE — Thương hiệu: "Samsung", "Nike"

    @Column(length = 50)
    private String condition;                 // NULLABLE — Tình trạng: "NEW" (mới) / "USED" (đã qua sử dụng)

    @Column(length = 100)
    private String origin;                    // NULLABLE — Xuất xứ: "Việt Nam", "Trung Quốc"

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String specsJson;                 // NULLABLE — Mảng JSON chứa thông số kỹ thuật (RAM, màn hình, chất liệu...)

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String categoryJson;              // NULLABLE — Mảng JSON lưu ĐƯỜNG DẪN danh mục đầy đủ (breadcrumb)

    // ---- Thông tin phục vụ vận chuyển ----
    private Double weight;                    // NULLABLE — Khối lượng (gram) — bắt buộc để GHN tính cước

    private Double length;                    // NULLABLE — Chiều dài kiện hàng (cm)

    private Double width;                     // NULLABLE — Chiều rộng kiện hàng (cm)

    private Double height;                    // NULLABLE — Chiều cao kiện hàng (cm)

    private String shipsFrom;                 // NULLABLE — Nơi gửi hàng hiển thị cho khách

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ShippingPayer shippingPayer;      // NULLABLE — Ai trả phí ship: BUYER (khách) / SELLER (shop)

    @Column(precision = 15, scale = 2)
    private BigDecimal shippingFeeSupport;    // NULLABLE — Số tiền shop hỗ trợ phí ship (chuẩn hóa DECIMAL thay cho Double theo database-schema-designer)

    // ---- Giá & trạng thái ----
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal basePrice;             // Giá gốc/giá hiển thị của sản phẩm (giá thật nằm ở từng variant)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductStatus status;             // DRAFT / PENDING_APPROVAL / PUBLISHED / HIDDEN / REJECTED / FLAGGED / DELETED

    @Column(columnDefinition = "TEXT")
    private String moderationReason;          // NULLABLE — Lý do bị từ chối/gắn cờ, để vendor biết đường sửa

    private Long moderatorId;                 // NULLABLE — FK mềm → users.id, staff được phân công duyệt sản phẩm này

    private Boolean isPublished;              // NULLABLE — Cờ phụ đánh dấu đã từng được đăng bán

    @Version
    @Column(nullable = false)
    private Long version;                     // Optimistic Lock — chống ghi đè khi vendor và staff cùng sửa

    @Column(length = 255)
    private String variantImageAttribute;     // NULLABLE — Tên thuộc tính quyết định ảnh biến thể, VD "Màu sắc"

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String optionImagesJson;          // NULLABLE — Ảnh theo giá trị của MỌI nhóm phân loại {"Màu sắc": {"Đỏ": "<khóa>"}} (V26)

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;          // Thời điểm tạo sản phẩm

    @UpdateTimestamp
    @Column(nullable = false)
    private OffsetDateTime updatedAt;          // Thời điểm cập nhật gần nhất

    // ---- Trường TÍNH TOÁN, KHÔNG lưu trong DB ----
    @Transient
    private Integer sold;                     // Số lượng đã bán — tính từ bảng order_items

    @Transient
    private Double rating;                    // Điểm đánh giá trung bình — tính từ bảng product_reviews

    // ---- Thông tin bổ sung theo form đăng bán (đối chiếu giao diện 2026-10-29) ----
    private Long brandId;                     // NULLABLE — FK → brands.id; NULL = "No Brand" (UC-CAT-09)

    @Enumerated(EnumType.STRING)
    @Builder.Default
    @Column(nullable = false, length = 20)
    private ProductCondition itemCondition = ProductCondition.NEW; // Tình trạng: NEW / USED / REFURBISHED

    @Builder.Default
    @Column(nullable = false)
    private Boolean isPreOrder = false;       // Sản phẩm đặt trước (chỉ khi VendorProfile.preOrderEnabled)

    private Integer preOrderDays;             // NULLABLE — Số ngày chuẩn bị hàng của sản phẩm đặt trước (7–30); NULL khi không đặt trước

    @Builder.Default
    @Column(nullable = false)
    private Long viewCount = 0L;              // Lượt xem tích lũy (flush từ Redis product:{id}:views; chi tiết theo ngày ở product_view_stats)

    // ---- Hàng chờ duyệt / sàn khóa / video (plan 2026-11-26 C1 D1 — V25) ----
    private OffsetDateTime submittedAt;       // NULLABLE — Lần gửi duyệt gần nhất: sắp hàng chờ, đối chiếu kết quả kiểm duyệt AI cũ / mới (UC-CAT-12, 13)

    @Builder.Default
    @Column(nullable = false)
    private Boolean isRequeued = false;       // true = "Chờ duyệt lại" (sửa trường quan trọng của sản phẩm đã bán / Staff đưa lại hàng chờ) — UC-CAT-10, 13

    @Builder.Default
    @Column(nullable = false)
    private Boolean isLocked = false;         // true = sàn khóa (đi kèm status HIDDEN) — shop không tự mở bán lại, phải sửa và gửi duyệt (UC-CAT-11)

    @Column(length = 500)
    private String videoUrl;                  // NULLABLE — Khóa video sản phẩm trên Silo (bucket product-media, mp4 ≤ 30 MB — UC-CAT-09)


    // ===== QUAN HỆ =====
    @ManyToOne
    @JoinColumn(name = "category_id", insertable = false, updatable = false)
    private Category category;                // NULLABLE — Danh mục chứa sản phẩm (theo categoryId)

    @OneToMany(mappedBy = "product")
    private List<ProductVariant> variants;    // Các biến thể (SKU) — nơi chứa giá và tồn kho thật

    @OneToMany
    @JoinColumn(name = "product_id", insertable = false, updatable = false)   // một chiều, chỉ đọc — FK ghi qua ProductImage.productId
    private List<ProductImage> images;        // Bộ ảnh của sản phẩm

    // ===== Phương thức nghiệp vụ (Domain Methods — ngăn Operations của Class Diagram) =====
    // Getter/Setter do Lombok sinh, KHÔNG vẽ trên diagram; chỉ vẽ các phương thức dưới đây.

    /** Gửi duyệt sản phẩm (shop đã cấu hình kho lấy hàng — Service kiểm tra isPickupConfigured()) — UC-CAT-09 */
    public void submitForReview() {
        if (this.status != ProductStatus.DRAFT && this.status != ProductStatus.REJECTED)
            throw new IllegalStateException("Chỉ gửi duyệt sản phẩm ở trạng thái DRAFT / REJECTED");
        this.status = ProductStatus.PENDING_APPROVAL;
    }

    /** Duyệt và đăng bán — UC-CAT-13 */
    public void approve(Long moderatorId) {
        this.status = ProductStatus.PUBLISHED;
        this.isPublished = true;
        this.moderatorId = moderatorId;
        this.moderationReason = null;
        this.isRequeued = false;
        this.isLocked = false;            // sản phẩm bị sàn khóa, shop sửa rồi được duyệt lại → mở khóa (plan C1 D18)
    }

    /** Từ chối kèm lý do — UC-CAT-13 */
    public void reject(Long moderatorId, String reason) {
        this.status = ProductStatus.REJECTED;
        this.isPublished = false;
        this.moderatorId = moderatorId;
        this.moderationReason = reason;
        this.isRequeued = false;
    }

    /** Shop tự ẩn sản phẩm — UC-CAT-11 */
    public void hide() {
        this.status = ProductStatus.HIDDEN;
        this.isPublished = false;
    }

    /** Sàn khóa: ẩn khỏi sàn, shop không tự mở lại được — phải sửa và gửi duyệt (UC-CAT-11; plan C1 D18) */
    public void lockByPlatform(Long moderatorId, String reason) {
        this.status = ProductStatus.HIDDEN;
        this.isPublished = false;
        this.isLocked = true;
        this.moderatorId = moderatorId;
        this.moderationReason = reason;
        this.isRequeued = false;
    }

    /** Sàn mở khóa → bán lại ngay (UC-CAT-11; plan C1 D18) */
    public void unlockByPlatform(Long moderatorId) {
        this.status = ProductStatus.PUBLISHED;
        this.isPublished = true;
        this.isLocked = false;
        this.moderatorId = moderatorId;
        this.moderationReason = null;
    }

    /** Shop mở bán lại sản phẩm đã tự ẩn — UC-CAT-11 (sàn khóa thì service chặn trước, plan C1 D17) */
    public void show() {
        this.status = ProductStatus.PUBLISHED;
        this.isPublished = true;
    }

    /** Xóa mềm — giữ biến thể / ảnh vì đơn cũ còn tham chiếu (UC-CAT-11; plan C1 D17) */
    public void markDeleted() {
        this.status = ProductStatus.DELETED;
        this.isPublished = false;
    }

    /** Bật đặt trước: shop phải cho phép và số ngày chuẩn bị 7–30 — UC-CAT-09 */
    public void markPreOrder(int days, boolean shopAllows) {
        if (!shopAllows) throw new IllegalStateException("Shop chưa bật chế độ đặt trước");
        if (days < 7 || days > 30) throw new IllegalArgumentException("Số ngày chuẩn bị phải từ 7 đến 30");
        this.isPreOrder = true;
        this.preOrderDays = days;
    }


    /** Kiểm duyệt tự động đánh dấu nghi vấn → chờ Staff duyệt thủ công — UC-CAT-12 */
    public void flag(String reason) {
        this.status = ProductStatus.FLAGGED;
        this.isPublished = false;
        this.moderationReason = reason;
    }

    /** AI tự từ chối (REJECT, rủi ro ≥ ngưỡng) — không có người duyệt; giao diện hiện "AI Hệ thống" (UC-CAT-12; D13) */
    public void rejectByAi(String reason) {
        this.status = ProductStatus.REJECTED;
        this.isPublished = false;
        this.moderatorId = null;
        this.moderationReason = reason;
        this.isRequeued = false;
    }


    /** Đang nằm trong hàng chờ duyệt — shop chỉ xem, không sửa (UC-CAT-10 bước 8; plan C1 D3) */
    public boolean isUnderReview() {
        return this.status == ProductStatus.PENDING_APPROVAL || this.status == ProductStatus.FLAGGED;
    }

    /** Đang bán hoặc đang ẩn (shop tự ẩn / sàn khóa) — sửa trường quan trọng thì phải duyệt lại (UC-CAT-10; plan C1 D4) */
    public boolean isLive() {
        return this.status == ProductStatus.PUBLISHED || this.status == ProductStatus.HIDDEN;
    }

    /**
     * Gửi duyệt: lần đầu (DRAFT), gửi lại sau khi bị từ chối (REJECTED), hoặc sản phẩm đang bán / đang ẩn vừa sửa trường
     * quan trọng — khi đó gắn "Chờ duyệt lại" ({@code isRequeued}). Xóa người duyệt / lý do cũ để vào hàng chờ mới
     * (UC-CAT-09 bước 18, UC-CAT-10 bước 5, 7; plan C1 D4). Cờ sàn khóa giữ nguyên tới khi được duyệt ({@link #approve}).
     */
    public void submit(OffsetDateTime now) {
        if (this.status != ProductStatus.DRAFT && this.status != ProductStatus.REJECTED && !isLive())
            throw new IllegalStateException("Không gửi duyệt được sản phẩm ở trạng thái " + this.status);
        this.isRequeued = isLive();
        this.status = ProductStatus.PENDING_APPROVAL;
        this.isPublished = false;            // đang chờ duyệt thì không còn trên sàn
        this.submittedAt = toStoredPrecision(now);
        this.moderatorId = null;
        this.moderationReason = null;
    }

    /** Giao sản phẩm đang chờ duyệt cho một nhân viên kiểm duyệt ({@code null} = chưa giao ai) — UC-CAT-13 bước 2, 7 */
    public void assignTo(Long staffId) {
        if (!isUnderReview())
            throw new IllegalStateException("Chỉ giao người duyệt cho sản phẩm đang chờ duyệt");
        this.moderatorId = staffId;
    }

    /** Staff đưa sản phẩm đã duyệt / đã từ chối về hàng chờ ("Chờ duyệt lại") — UC-CAT-13 (API 11.12 requeue) */
    public void requeue(OffsetDateTime now) {
        if (this.status != ProductStatus.PUBLISHED && this.status != ProductStatus.REJECTED)
            throw new IllegalStateException("Chỉ đưa lại hàng chờ sản phẩm đã duyệt / đã từ chối");
        this.status = ProductStatus.PENDING_APPROVAL;
        this.isPublished = false;
        this.isRequeued = true;
        this.submittedAt = toStoredPrecision(now);
        this.moderatorId = null;
    }

    /**
     * PostgreSQL giữ tới micro giây và <b>làm tròn</b> phần lẻ. Cắt sẵn ở đây để mốc trong CSDL đúng bằng mốc trong
     * {@code ProductSubmittedEvent}; lệch 1 micro giây là kết quả AI bị coi là của lần gửi cũ và bị bỏ (UC-CAT-12).
     */
    private static OffsetDateTime toStoredPrecision(OffsetDateTime at) {
        return at.truncatedTo(ChronoUnit.MICROS);
    }
}
