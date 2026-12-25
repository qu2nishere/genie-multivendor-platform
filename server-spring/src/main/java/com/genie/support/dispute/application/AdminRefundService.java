// Admin thao tác lệnh hoàn: đồng bộ VNPay, thử lại 🔁, xác nhận chuyển khoản tay (UC-SUP-04; API 11.4; plan C8 D10, D11)
package com.genie.support.dispute.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.idempotency.IdempotencyStore;
import com.genie.common.security.ClientInfo;
import com.genie.payment.refund.application.RefundPaymentFacade;
import com.genie.support.refund.application.RefundBankAccounts;
import com.genie.support.refund.application.RefundQueries;
import com.genie.support.refund.application.RefundViews;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.domain.RefundRequestRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Gọi cổng ngoài transaction (N4) — {@link RefundPaymentFacade} tự mở transaction ngắn trước / sau khi gọi. Hoàn xong →
 * support ghi nhận yêu cầu / đơn / ký quỹ trong cùng transaction ghi lệnh (sự kiện đồng bộ).
 */
@Service
public class AdminRefundService {

    static final String RETRY_SCOPE = "refund-retry";

    private final RefundPaymentFacade payments;
    private final RefundQueries queries;
    private final IdempotencyStore idempotency;
    private final RefundRequestRepository requests;
    private final RefundBankAccounts banks;
    private final AuditLogger audit;
    private final TransactionTemplate tx;

    public AdminRefundService(RefundPaymentFacade payments, RefundQueries queries, IdempotencyStore idempotency,
                              RefundRequestRepository requests, RefundBankAccounts banks, AuditLogger audit,
                              PlatformTransactionManager txManager) {
        this.payments = payments;
        this.queries = queries;
        this.idempotency = idempotency;
        this.requests = requests;
        this.banks = banks;
        this.audit = audit;
        this.tx = new TransactionTemplate(txManager);
    }

    public RefundViews.RefundBlock sync(long paymentRefundId) {
        requireRequestRefund(paymentRefundId);
        payments.sync(paymentRefundId);
        return queries.refundBlock(paymentRefundId);
    }

    /** 🔁 — cùng {@code Idempotency-Key} → không gọi cổng lần hai, trả trạng thái hiện tại. */
    public RefundViews.RefundBlock retry(long staffId, long paymentRefundId, String key) {
        requireRequestRefund(paymentRefundId);
        if (idempotency.begin(RETRY_SCOPE, staffId, key).isPresent()) {
            return queries.refundBlock(paymentRefundId);
        }
        try {
            payments.retry(paymentRefundId);
            idempotency.complete(RETRY_SCOPE, staffId, key, String.valueOf(paymentRefundId));
        } catch (RuntimeException e) {
            idempotency.abort(RETRY_SCOPE, staffId, key);
            throw e;
        }
        return queries.refundBlock(paymentRefundId);
    }

    /**
     * VNPay từ chối hoàn (vd số tiền quá nhỏ) → nhân viên hỏi khách tài khoản ngân hàng rồi chuyển khoản tay {@code TRRF{id}}
     * (policy thanh toán tối thiểu mục hoàn tiền; plan 2026-12-22 P07.07). Hỏi lại VNPay trước: đã hoàn rồi thì ghi nhận luôn.
     *
     * @param gatewayCheck kết quả nhân viên tự kiểm trên cổng VNPay, cần khi hỏi VNPay không ra ({@code null} = chưa kiểm);
     *                     ghi vào nhật ký
     */
    public RefundViews.RefundBlock switchToTransfer(long staffId, long paymentRefundId,
                                                    RefundBankAccounts.Account account, String gatewayCheck,
                                                    ClientInfo client) {
        String check = gatewayCheck(gatewayCheck);
        requireRequestRefund(paymentRefundId);
        RefundPaymentFacade.RefundView v = payments.confirmNotRefunded(paymentRefundId, check != null);
        if ("SUCCESS".equals(v.status())) {
            return queries.refundBlock(paymentRefundId);
        }
        tx.executeWithoutResult(s -> {
            RefundRequest r = requests.lockById(v.refundRequestId()).orElseThrow();
            payments.switchToManual(paymentRefundId);
            r.setRefundBankSnapshotJson(banks.encrypt(account));
            r.setRefundBankMasked(account.masked());
            requests.save(r);
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("refund_code", r.getRefundCode());
            details.put("amount", v.amount());
            details.put("to_account", account.masked());
            details.put("gateway_failure", v.failureReason());
            if (check != null) {
                details.put("gateway_check", check);
            }
            audit.record(AuditAction.REFUND_SWITCHED_TO_TRANSFER, staffId, String.valueOf(r.getId()),
                    details, client, true);
        });
        return queries.refundBlock(paymentRefundId);
    }

    private static String gatewayCheck(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.strip();
        if (text.length() < 10 || text.length() > 500) {
            throw InvalidRequestException.of("gateway_check", "LENGTH", text.length(),
                    "Ghi kết quả kiểm trên cổng VNPay, 10–500 ký tự.");
        }
        return text;
    }

    public RefundViews.RefundBlock markTransferred(long paymentRefundId, String bankReference) {
        requireRequestRefund(paymentRefundId);
        payments.confirmManual(paymentRefundId, bankReference);
        return queries.refundBlock(paymentRefundId);
    }

    /** Màn này chỉ cho lệnh theo yêu cầu trả hàng; lệnh trả trùng / trả trễ (V44) dùng {@code /admin/payment-refunds}. */
    private void requireRequestRefund(long paymentRefundId) {
        if (payments.view(paymentRefundId).refundRequestId() == null) {
            throw new com.genie.common.error.BusinessException(com.genie.common.error.ErrorCode.REFUND_NOT_FOUND);
        }
    }
}
