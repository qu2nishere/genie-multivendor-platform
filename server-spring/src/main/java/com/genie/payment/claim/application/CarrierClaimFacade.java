// Cửa khoản đòi hãng vận chuyển cho support / escrow (plan sửa sổ cái L03.02; policy 10.6; ENTITY 6.11)
package com.genie.payment.claim.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.payment.claim.domain.CarrierClaim;
import com.genie.payment.claim.domain.CarrierClaimKind;
import com.genie.payment.claim.domain.CarrierClaimRepository;
import com.genie.payment.claim.domain.CarrierClaimStatus;
import com.genie.payment.escrow.domain.EscrowLedgerRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Hàm ghi chạy trong transaction nghiệp vụ của người gọi ({@code MANDATORY}). Mỗi lần sàn ứng tiền thay hãng (Nợ
 * {@code CARRIER_CLAIM_RECEIVABLE}) gọi {@link #addAdvance} trong cùng transaction với bút toán, nên tổng
 * {@code advanced − compensated} của khoản {@code OPEN} luôn bằng số dư tài khoản (đối soát hằng đêm kiểm — L08).
 */
@Component
public class CarrierClaimFacade {

    private static final EnumSet<CarrierClaimKind> LOST = EnumSet.of(CarrierClaimKind.LOST_OUTBOUND,
            CarrierClaimKind.LOST_RETURN);

    /** Khoản đòi nhìn từ support / Admin (API 11.19). Tiền là số nguyên VND. */
    public record ClaimView(long id, long orderId, Long shipmentId, Long refundRequestId, String carrierType, String kind,
                            String status, long advancedAmount, long suggestedAmount, long compensatedAmount,
                            long outstandingAmount, Long reviewedBy, OffsetDateTime reviewedAt, String note,
                            int remindersSent, String shipmentStatusBefore, OffsetDateTime createdAt) {

        public boolean pendingReview() {
            return CarrierClaimStatus.PENDING_REVIEW.name().equals(status);
        }
    }

    public record ClaimPage(List<ClaimView> items, long total) {
    }

    private final CarrierClaimRepository claims;
    private final EscrowLedgerRepository escrows;
    private final JdbcTemplate jdbc;

    public CarrierClaimFacade(CarrierClaimRepository claims, EscrowLedgerRepository escrows, JdbcTemplate jdbc) {
        this.claims = claims;
        this.escrows = escrows;
        this.jdbc = jdbc;
    }

    /**
     * Hãng báo mất kiện (L03.03): mở khoản {@code PENDING_REVIEW} cho vận đơn — webhook gửi lại trả khoản cũ; khoản đã bỏ
     * qua mà hãng lại báo mất thì mở lại chờ xác minh. Mức nên đòi = tiền hàng + phí ship của đơn.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ClaimView openLost(long orderId, long shipmentId, boolean outbound, Long refundRequestId,
                              String shipmentStatusBefore) {
        CarrierClaimKind kind = outbound ? CarrierClaimKind.LOST_OUTBOUND : CarrierClaimKind.LOST_RETURN;
        if (!LOST.contains(kind)) {
            throw new IllegalArgumentException("Chỉ mở khoản thất lạc: " + kind);
        }
        Optional<CarrierClaim> existing = claims.findByShipmentIdAndKindIn(shipmentId, LOST);
        if (existing.isPresent()) {
            CarrierClaim c = existing.get();
            if (c.getStatus() == CarrierClaimStatus.DISMISSED) {
                c.setStatus(CarrierClaimStatus.PENDING_REVIEW);
                c.setShipmentStatusBefore(shipmentStatusBefore);
                c.setReviewedBy(null);
                c.setReviewedAt(null);
                c.setRemindersSent(0);
                claims.save(c);
            }
            return view(c);
        }
        try {
            return view(claims.saveAndFlush(CarrierClaim.builder().orderId(orderId).shipmentId(shipmentId)
                    .refundRequestId(refundRequestId).carrierType(carrierOfShipment(shipmentId, orderId)).kind(kind)
                    .status(CarrierClaimStatus.PENDING_REVIEW).suggestedAmount(suggestedFor(orderId))
                    .shipmentStatusBefore(shipmentStatusBefore).build()));
        } catch (DataIntegrityViolationException e) {
            return claims.findByShipmentIdAndKindIn(shipmentId, LOST).map(CarrierClaimFacade::view).orElseThrow(() -> e);
        }
    }

    /** Khóa khoản đòi còn chờ xác minh — khác → {@code 409 GNE-LOG-4093}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public ClaimView lockPendingReview(long id) {
        CarrierClaim c = claims.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!c.isPendingReview()) {
            throw new BusinessException(ErrorCode.CARRIER_CLAIM_INVALID_STEP);
        }
        return view(c);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ClaimView confirm(long id, long staffId, OffsetDateTime now) {
        CarrierClaim c = claims.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!c.isPendingReview()) {
            throw new BusinessException(ErrorCode.CARRIER_CLAIM_INVALID_STEP);
        }
        c.confirm(staffId, now);
        return view(claims.save(c));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ClaimView dismiss(long id, long staffId, String note, OffsetDateTime now) {
        CarrierClaim c = claims.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!c.isPendingReview()) {
            throw new BusinessException(ErrorCode.CARRIER_CLAIM_INVALID_STEP);
        }
        c.dismiss(staffId, note, now);
        return view(claims.save(c));
    }

    /**
     * Sàn vừa ứng {@code amount} thay hãng (người gọi đã ghi bút toán Nợ {@code CARRIER_CLAIM_RECEIVABLE} cùng transaction).
     * {@code LOST_*}: cộng vào khoản đã xác nhận của đơn / yêu cầu; {@code DELIVERED_DAMAGED}: khoản của yêu cầu trả hàng,
     * chưa có thì mở {@code OPEN} (sàn đã kết luận lỗi hãng khi phân xử).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void addAdvance(long orderId, Long refundRequestId, CarrierClaimKind kind, long amount) {
        if (amount <= 0) {
            return;
        }
        BigDecimal money = BigDecimal.valueOf(amount);
        CarrierClaim c = switch (kind) {
            case LOST_OUTBOUND -> claims.lockByOrderAndStatus(orderId, CarrierClaimStatus.OPEN).stream()
                    .filter(x -> x.getKind() == CarrierClaimKind.LOST_OUTBOUND).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Đơn " + orderId + " chưa có khoản đòi thất lạc đã xác nhận"));
            case LOST_RETURN -> claims.lockByRefundRequest(require(refundRequestId), CarrierClaimKind.LOST_RETURN)
                    .orElseThrow(() -> new IllegalStateException("Yêu cầu " + refundRequestId + " chưa có khoản đòi thất lạc"));
            case DELIVERED_DAMAGED -> claims.lockByRefundRequest(require(refundRequestId), CarrierClaimKind.DELIVERED_DAMAGED)
                    .orElseGet(() -> claims.save(CarrierClaim.builder().orderId(orderId).refundRequestId(refundRequestId)
                            .carrierType(carrierOfOrder(orderId)).kind(CarrierClaimKind.DELIVERED_DAMAGED)
                            .status(CarrierClaimStatus.OPEN).build()));
        };
        c.addAdvance(money);
        if (c.getKind() == CarrierClaimKind.DELIVERED_DAMAGED) {
            c.setSuggestedAmount(c.getAdvancedAmount());
        }
        claims.save(c);
    }

    /** Yêu cầu trả hàng có khoản đòi mất chiều về (đã xác nhận / còn chờ) — tiền hoàn cộng vào khoản đó (L04.01). */
    @Transactional(readOnly = true)
    public boolean hasLostReturn(long refundRequestId) {
        return claims.existsByRefundRequestIdAndKindAndStatusIn(refundRequestId, CarrierClaimKind.LOST_RETURN,
                List.of(CarrierClaimStatus.PENDING_REVIEW, CarrierClaimStatus.OPEN));
    }

    /**
     * Khoản chờ xác minh quá {@code hours} giờ mà chưa nhắc mốc {@code level} (1 = 24 giờ, 2 = 48 giờ — L04.03): đánh dấu đã
     * nhắc và trả về để người gọi báo nhân viên. Mỗi mốc một lần (khóa dòng, bỏ qua dòng đang bị giữ).
     */
    @Transactional
    public List<ClaimView> takeDueReminders(int level, int hours, int limit) {
        List<CarrierClaim> due = claims.lockDueReminders(level, hours, limit);
        for (CarrierClaim c : due) {
            c.setRemindersSent(level);
        }
        claims.saveAll(due);
        return due.stream().map(CarrierClaimFacade::view).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ClaimView> find(long id) {
        return claims.findById(id).map(CarrierClaimFacade::view);
    }

    /** Khoản thất lạc của vận đơn (nếu có). */
    @Transactional(readOnly = true)
    public Optional<ClaimView> lostOf(long shipmentId) {
        return claims.findByShipmentIdAndKindIn(shipmentId, LOST).map(CarrierClaimFacade::view);
    }

    @Transactional(readOnly = true)
    public ClaimPage search(String status, String kind, String carrier, int page, int size) {
        Page<CarrierClaim> p = claims.search(parse(CarrierClaimStatus.class, status), parse(CarrierClaimKind.class, kind),
                carrier == null || carrier.isBlank() ? null : carrier.trim().toUpperCase(Locale.ROOT),
                PageRequest.of(Math.max(page, 1) - 1, Math.min(Math.max(size, 1), 100)));
        return new ClaimPage(p.getContent().stream().map(CarrierClaimFacade::view).toList(), p.getTotalElements());
    }

    @Transactional(readOnly = true)
    public long count(String status) {
        return claims.countByStatus(CarrierClaimStatus.valueOf(status));
    }

    /** Số khoản đòi theo trạng thái, trong cùng bộ lọc loại / hãng của danh sách (số trên các tab). */
    @Transactional(readOnly = true)
    public long count(String status, String kind, String carrier) {
        return search(status, kind, carrier, 1, 1).total();
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Giá trị lọc không hợp lệ: " + raw);
        }
    }

    private static long require(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Thiếu mã yêu cầu trả hàng");
        }
        return id;
    }

    /** Tiền hàng + toàn bộ phí ship của đơn (policy 10.6 — chỉ gợi ý). */
    private BigDecimal suggestedFor(long orderId) {
        return escrows.findByOrderId(orderId)
                .map(e -> e.getGrossAmount().add(e.getRefundedAmount()).add(e.getPlatformShippingFee())
                        .add(e.getShopShippingSubsidy()))
                .orElse(BigDecimal.ZERO);
    }

    private String carrierOfShipment(long shipmentId, long orderId) {
        List<String> c = jdbc.queryForList("SELECT carrier_type FROM shipment_trackings WHERE id = ? AND carrier_type IS NOT NULL",
                String.class, shipmentId);
        return c.isEmpty() ? carrierOfOrder(orderId) : c.getFirst();
    }

    /** Hãng của vận đơn chiều đi mới nhất (read-model — payment không import shipping..domain). */
    private String carrierOfOrder(long orderId) {
        List<String> c = jdbc.queryForList("""
                SELECT carrier_type FROM shipment_trackings
                WHERE order_id = ? AND direction = 'OUTBOUND' AND carrier_type IS NOT NULL ORDER BY id DESC LIMIT 1""",
                String.class, orderId);
        return c.isEmpty() ? "GHN" : c.getFirst();
    }

    static ClaimView view(CarrierClaim c) {
        return new ClaimView(c.getId(), c.getOrderId(), c.getShipmentId(), c.getRefundRequestId(), c.getCarrierType(),
                c.getKind().name(), c.getStatus().name(), whole(c.getAdvancedAmount()), whole(c.getSuggestedAmount()),
                whole(c.getCompensatedAmount()), whole(c.outstanding()), c.getReviewedBy(), c.getReviewedAt(), c.getNote(),
                c.getRemindersSent() == null ? 0 : c.getRemindersSent(), c.getShipmentStatusBefore(), c.getCreatedAt());
    }

    private static long whole(BigDecimal v) {
        return v == null ? 0 : v.longValue();
    }
}
