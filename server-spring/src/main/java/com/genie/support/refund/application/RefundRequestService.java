// Khách gửi / theo dõi yêu cầu trả hàng (UC-SUP-01, UC-SUP-03 khiếu nại; API 7.5–7.8; plan C8 D1–D5, D9, D15, D16, D19)
package com.genie.support.refund.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.idempotency.IdempotencyStore;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.order.order.application.OrderReturnService;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.support.refund.domain.EvidenceRole;
import com.genie.support.refund.domain.MediaType;
import com.genie.support.refund.domain.RefundReasonCode;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestItem;
import com.genie.support.refund.domain.RefundRequestItemRepository;
import com.genie.support.refund.domain.RefundRequestRepository;
import com.genie.support.refund.domain.RefundRequestType;
import com.genie.support.refund.domain.RefundStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mọi thao tác trả về id yêu cầu; controller đọc lại khối {@code refund_request} SAU commit ({@link RefundQueries} đọc bằng
 * SQL). Không phải yêu cầu của đơn người gọi → {@code 404 GNE-SUP-4041} (không lộ tồn tại — IDOR).
 */
@Service
public class RefundRequestService {

    static final String IDEM_SCOPE = "refund-create";
    private static final Set<String> RETURNABLE = Set.of("DELIVERED", "PAID", "PARTIALLY_REFUNDED");

    /** Đầu vào API 7.5 — {@code evidence_keys} là khóa tạm {@code tmp/user/{id}/…} vừa tải lên. */
    public record CreateCommand(Long orderId, String requestType, String reasonCode, String note,
                                List<RefundAmounts.Request> items, List<String> evidenceKeys, String bankCode,
                                String accountNumber, String accountHolder) {
    }

    private final RefundRequestRepository requests;
    private final RefundRequestItemRepository items;
    private final OrderRefundFacade orders;
    private final OrderReturnService orderReturns;
    private final EscrowFacade escrow;
    private final RefundEvidenceFiles files;
    private final RefundBankAccounts banks;
    private final RefundWorkflow workflow;
    private final RefundNotifier notifier;
    private final IdempotencyStore idempotency;
    private final TransactionTemplate tx;
    private final Clock clock;

    public RefundRequestService(RefundRequestRepository requests, RefundRequestItemRepository items,
                                OrderRefundFacade orders, OrderReturnService orderReturns, EscrowFacade escrow,
                                RefundEvidenceFiles files, RefundBankAccounts banks, RefundWorkflow workflow,
                                RefundNotifier notifier, IdempotencyStore idempotency,
                                PlatformTransactionManager txManager, Clock clock) {
        this.requests = requests;
        this.items = items;
        this.orders = orders;
        this.orderReturns = orderReturns;
        this.escrow = escrow;
        this.files = files;
        this.banks = banks;
        this.workflow = workflow;
        this.notifier = notifier;
        this.idempotency = idempotency;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    /** {@code POST /me/refund-requests} 🔁 — cùng {@code Idempotency-Key} → cùng yêu cầu. Trả id. */
    public long create(long userId, CreateCommand cmd, String idempotencyKey, ClientInfo client) {
        var done = idempotency.begin(IDEM_SCOPE, userId, idempotencyKey);
        if (done.isPresent()) {
            return Long.parseLong(done.get());
        }
        try {
            long id = Objects.requireNonNull(tx.execute(s -> doCreate(userId, cmd, client)));
            idempotency.complete(IDEM_SCOPE, userId, idempotencyKey, String.valueOf(id));
            return id;
        } catch (RuntimeException e) {
            idempotency.abort(IDEM_SCOPE, userId, idempotencyKey);
            throw e;
        }
    }

    private long doCreate(long userId, CreateCommand cmd, ClientInfo client) {
        if (cmd.orderId() == null) {
            throw InvalidRequestException.of("order_id", "REQUIRED", null, "Thiếu đơn hàng.");
        }
        RefundRequestType type = parse(RefundRequestType.class, cmd.requestType(), "request_type");
        RefundReasonCode reason = parse(RefundReasonCode.class, cmd.reasonCode(), "reason_code");
        if (!RefundReasonCode.CUSTOMER.contains(reason)) {
            throw InvalidRequestException.of("reason_code", "INVALID_VALUE", cmd.reasonCode(), "Lý do không hợp lệ.");
        }
        if (reason == RefundReasonCode.NOT_RECEIVED && type == RefundRequestType.RETURN_AND_REFUND) {
            throw InvalidRequestException.of("request_type", "INVALID_VALUE", cmd.requestType(),
                    "Không nhận được hàng thì chỉ yêu cầu hoàn tiền.");
        }
        String note = cmd.note() == null || cmd.note().isBlank() ? null : cmd.note().strip();
        if (note != null && note.length() > 500) {
            throw InvalidRequestException.of("note", "TOO_LONG", null, "Ghi chú tối đa 500 ký tự.");
        }
        OrderRefundFacade.Snapshot order = orders.find(cmd.orderId()).filter(o -> o.customerId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        OffsetDateTime now = OffsetDateTime.now(clock);
        // D1: đã giao, trong 7 ngày, chưa có yêu cầu mở; đơn COMPLETED (đã xác nhận / tự hoàn tất) không trả được
        if (order.deliveredAt() == null || !RETURNABLE.contains(order.status())
                || !now.isBefore(order.deliveredAt().plus(orders.returnWindow()))
                || requests.existsByOrderIdAndStatusIn(order.id(), RefundStatus.OPEN)) {
            throw new BusinessException(ErrorCode.REFUND_NOT_ALLOWED);
        }
        // D2: ≥ 1 ảnh + ≥ 1 video (trừ "không nhận được hàng")
        List<String> keys = cmd.evidenceKeys() == null ? List.of() : cmd.evidenceKeys().stream()
                .filter(k -> k != null && !k.isBlank()).toList();
        RefundEvidenceFiles.checkCount(keys);
        if (!reason.evidenceOptional()) {
            boolean image = keys.stream().anyMatch(k -> RefundEvidenceFiles.typeOf(k) == MediaType.IMAGE);
            boolean video = keys.stream().anyMatch(k -> RefundEvidenceFiles.typeOf(k) == MediaType.VIDEO);
            if (!image || !video) {
                throw new BusinessException(ErrorCode.REFUND_EVIDENCE_MISSING);
            }
        }
        // D9: tài khoản nhận hoàn khi không phải VNPay (chuyển khoản tay)
        RefundBankAccounts.Account account = null;
        if (!"VNPAY".equals(order.paymentMethod())) {
            if (cmd.bankCode() == null && cmd.accountNumber() == null) {
                throw InvalidRequestException.of("refund_bank", "REQUIRED", null,
                        "Nhập tài khoản nhận tiền hoàn (đơn VietQR / COD).");
            }
            account = banks.validate(cmd.bankCode(), cmd.accountNumber(), cmd.accountHolder());
        }
        // Khóa đơn + đổi trạng thái trước (yêu cầu song song chờ khóa rồi bị 4092), rồi mới tính tiền trên số liệu mới nhất
        orderReturns.openReturn(order.id(), userId, client);
        OrderRefundFacade.Snapshot locked = orders.find(order.id()).orElseThrow();
        RefundAmounts.Breakdown b = RefundAmounts.compute(locked, cmd.items(), claimed(order.id(), -1));
        RefundRequest r = RefundRequest.builder().orderId(order.id()).requestedByUserId(userId)
                .refundAmount(BigDecimal.valueOf(b.cash())).reason(reason.name()).requestType(type)
                .status(RefundStatus.REQUESTED).requestedAt(now).shopResponseDueAt(now.plusHours(48))
                .customerNote(note).refundGrossAmount(BigDecimal.valueOf(b.gross()))
                .refundCommissionAmount(BigDecimal.valueOf(b.commission()))
                .platformDiscountRefund(BigDecimal.valueOf(b.platform())).coinRefundAmount(BigDecimal.valueOf(b.coin()))
                .shippingRefundAmount(BigDecimal.valueOf(b.shipping())).build();
        if (account != null) {
            r.setRefundBankSnapshotJson(banks.encrypt(account));
            r.setRefundBankMasked(account.masked());
        }
        r = requests.save(r);
        r.setRefundCode("TRRF" + r.getId());
        requests.save(r);
        saveItems(r.getId(), b);
        if (!keys.isEmpty()) {
            files.attach(userId, r.getId(), EvidenceRole.CUSTOMER, 1, keys);
        }
        escrow.dispute(order.id());
        notifier.opened(r, locked);
        return r.getId();
    }

    /** {@code POST /me/refund-requests/{id}/evidence} (D16) — chỉ khi {@code AWAITING_EVIDENCE}. */
    @Transactional
    public long addEvidence(long userId, long id, List<String> keys) {
        RefundRequest r = owned(userId, id);
        if (r.getStatus() != RefundStatus.AWAITING_EVIDENCE) {
            throw invalidStep();
        }
        List<String> clean = keys == null ? List.of() : keys.stream().filter(k -> k != null && !k.isBlank()).toList();
        files.attach(userId, r.getId(), EvidenceRole.CUSTOMER, 2, clean);
        r.submitAdditionalEvidence(OffsetDateTime.now(clock));
        requests.save(r);
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        notifier.toShop(r, o, "Khách đã bổ sung bằng chứng",
                "Yêu cầu " + r.displayCode() + " (đơn " + o.code() + ") đã có bằng chứng bổ sung — shop có 48 giờ phản hồi.");
        return r.getId();
    }

    /** {@code POST /me/refund-requests/{id}/escalate} (D15) — sau khi shop từ chối (trong 48 giờ) / khi bị yêu cầu bổ sung. */
    @Transactional
    public long escalate(long userId, long id) {
        RefundRequest r = owned(userId, id);
        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean rejectedInTime = r.getStatus() == RefundStatus.SHOP_REJECTED
                && r.getShopRejectedAt().plusHours(48).isAfter(now);
        if (!rejectedInTime && r.getStatus() != RefundStatus.AWAITING_EVIDENCE) {
            throw invalidStep();
        }
        r.escalateToDispute("CUSTOMER", now);
        requests.save(r);
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        notifier.toShop(r, o, "Khách khiếu nại lên Genie",
                "Yêu cầu " + r.displayCode() + " (đơn " + o.code() + ") đã chuyển Genie phân xử. Gửi thêm bằng chứng nếu có.");
        notifier.disputeOpened(r, o);
        return r.getId();
    }

    /** {@code POST /me/refund-requests/{id}/accept-rejection} — đóng yêu cầu, đơn về {@code COMPLETED}. */
    @Transactional
    public long acceptRejection(long userId, long id, ClientInfo client) {
        RefundRequest r = owned(userId, id);
        if (r.getStatus() != RefundStatus.SHOP_REJECTED) {
            throw invalidStep();
        }
        r.acceptRejection(OffsetDateTime.now(clock));
        workflow.closeWithoutRefund(r, OrderReturnService.Actor.CUSTOMER, userId, "ACCEPTED_REJECTION", client);
        OrderRefundFacade.Snapshot o = orders.find(r.getOrderId()).orElseThrow();
        notifier.toShop(r, o, "Khách chấp nhận từ chối trả hàng", "Yêu cầu " + r.displayCode() + " đã đóng.");
        return r.getId();
    }

    /** Nút hợp lệ của khách ở chi tiết yêu cầu. */
    public static List<String> actions(String status, OffsetDateTime shopRejectedAt, OffsetDateTime now) {
        List<String> out = new ArrayList<>();
        if ("AWAITING_EVIDENCE".equals(status)) {
            out.add("ADD_EVIDENCE");
            out.add("ESCALATE");
        }
        if ("SHOP_REJECTED".equals(status)) {
            if (shopRejectedAt != null && shopRejectedAt.plusHours(48).isAfter(now)) {
                out.add("ESCALATE");
            }
            out.add("ACCEPT_REJECTION");
        }
        return out;
    }

    // ===== nội bộ =====

    private RefundRequest owned(long userId, long id) {
        RefundRequest r = requests.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
        if (r.getRequestedByUserId() != userId || r.isSystemGenerated()) {
            throw new BusinessException(ErrorCode.REFUND_NOT_FOUND);
        }
        return r;
    }

    private Map<Long, Integer> claimed(long orderId, long exceptId) {
        Map<Long, Integer> out = new HashMap<>();
        for (Object[] row : items.claimedQuantities(orderId, exceptId)) {
            out.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }
        return out;
    }

    private void saveItems(long refundRequestId, RefundAmounts.Breakdown b) {
        for (RefundAmounts.Line l : b.lines()) {
            items.save(RefundRequestItem.builder().refundRequestId(refundRequestId).orderItemId(l.orderItemId())
                    .quantity(l.quantity()).itemRefundAmount(BigDecimal.valueOf(l.cash())).build());
        }
    }

    static BusinessException invalidStep() {
        return new BusinessException(ErrorCode.REFUND_INVALID_STEP);
    }

    static <E extends Enum<E>> E parse(Class<E> type, String raw, String field) {
        try {
            return Enum.valueOf(type, raw == null ? "" : raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw InvalidRequestException.of(field, "INVALID_VALUE", raw, "Giá trị không hợp lệ.");
        }
    }
}
