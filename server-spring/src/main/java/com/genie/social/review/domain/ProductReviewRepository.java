package com.genie.social.review.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {

    /** Dòng hàng đã có đánh giá chưa (UC-SOC-03 — {@code 409 GNE-SOC-4091}). */
    boolean existsByOrderItemId(Long orderItemId);

    /** Khóa đánh giá khi phản hồi / kiểm duyệt (hai thao tác cùng lúc trên một đánh giá — plan C7 D11, D14). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ProductReview r WHERE r.id = :id")
    Optional<ProductReview> findByIdForUpdate(@Param("id") Long id);
}
