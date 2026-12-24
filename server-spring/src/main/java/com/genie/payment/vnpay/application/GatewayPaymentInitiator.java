// Bản thật của cổng PaymentInitiator (C2) — VNPay + VietQR qua SePay (UC-PAY-01; plan C3 D1–D3, D6, E05.03)
package com.genie.payment.vnpay.application;

import com.genie.common.domain.PaymentMethod;
import com.genie.common.domain.PaymentStatus;
import com.genie.common.security.SecurityProperties;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.order.checkout.application.PaymentInitiator;
import com.genie.payment.sepay.application.VietQrBuilder;
import com.genie.payment.vnpay.domain.PaymentTransaction;
import com.genie.payment.vnpay.domain.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mỗi lần khởi tạo là một {@code payment_transactions} gắn phiên; gọi lại cùng phương thức khi giao dịch mới nhất còn chờ →
 * trả lại đúng giao dịch đó (6.10 gửi lại cùng Idempotency-Key, 6.11 vẽ lại QR). Đổi phương thức / lần trước thất bại →
 * hủy giao dịch đang chờ, tạo giao dịch mới (mã {@code TR} mới — VNPay không nhận {@code TxnRef} trùng).
 */
@Component
public class GatewayPaymentInitiator implements PaymentInitiator {

    private static final Logger log = LoggerFactory.getLogger(GatewayPaymentInitiator.class);
    private static final List<PaymentStatus> OPEN = List.of(PaymentStatus.PENDING, PaymentStatus.REQUIRES_ACTION);

    private final PaymentTransactionRepository transactions;
    private final OrderPaymentFacade sessions;
    private final VnpayUrlBuilder vnpay;
    private final VietQrBuilder vietqr;
    private final Clock clock;
    private final List<String> allowedOrigins;
    private final String defaultReturnUrl;
    private final PaymentProperties props;

    public GatewayPaymentInitiator(PaymentTransactionRepository transactions, OrderPaymentFacade sessions,
                                   VnpayUrlBuilder vnpay, VietQrBuilder vietqr, Clock clock, SecurityProperties security,
                                   PaymentProperties props,
                                   @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.transactions = transactions;
        this.sessions = sessions;
        this.vnpay = vnpay;
        this.vietqr = vietqr;
        this.clock = clock;
        this.props = props;
        this.allowedOrigins = security.corsOrigins().stream().map(GatewayPaymentInitiator::origin).toList();
        this.defaultReturnUrl = trimSlash(webUrl) + "/checkout/result";
    }

    @Override
    public long minAmount(PaymentMethod method) {
        return switch (method) {
            case VNPAY -> props.vnpay().minAmount();
            case VIETQR -> props.sepay().minAmount();
            case COD -> 0;
        };
    }

    @Override
    @Transactional
    public Payment initiate(PaymentRequest req) {
        if (req.method() == PaymentMethod.COD) {
            return Payment.cod();
        }
        PaymentTransaction latest = transactions.findFirstByCheckoutSessionIdOrderByIdDesc(req.sessionId()).orElse(null);
        PaymentTransaction tx;
        if (latest != null && latest.isPending() && latest.getPaymentMethod() == req.method()
                && latest.getAmount().compareTo(BigDecimal.valueOf(req.amount())) == 0) {
            tx = latest;
        } else {
            cancelPending(req.sessionId(), "SUPERSEDED");
            tx = transactions.saveAndFlush(PaymentTransaction.forSession(req.sessionId(), req.method(),
                    BigDecimal.valueOf(req.amount()), safeReturnUrl(req.returnUrl())));
        }
        return block(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public Payment current(long sessionId, PaymentMethod method) {
        // Phiên đã trả rồi khách chuyển thêm lần nữa thì giao dịch mới nhất là khoản chờ hoàn — vẫn báo theo lần trả đầu.
        boolean waiting = sessions.session(sessionId).map(OrderPaymentFacade.SessionInfo::awaitingPayment).orElse(false);
        List<PaymentStatus> paid = waiting ? List.of() : List.of(PaymentStatus.SUCCESS);
        return transactions.findByCheckoutSessionIdAndStatusIn(sessionId, paid).stream()
                .filter(tx -> method == null || tx.getPaymentMethod() == method)
                .min(Comparator.comparing(PaymentTransaction::getId))
                .or(() -> transactions.findFirstByCheckoutSessionIdOrderByIdDesc(sessionId))
                .map(tx -> tx.isPending() ? block(tx)
                        : new Payment(tx.getPaymentMethod().name(), null, null, tx.getStatus().name()))
                .orElse(method == null ? null : new Payment(method.name(), null, null, null));
    }

    @Override
    @Transactional
    public void cancelPending(long sessionId, String reason) {
        for (PaymentTransaction t : transactions.findByCheckoutSessionIdAndStatusIn(sessionId, OPEN)) {
            t.cancel(reason);
            transactions.save(t);
        }
    }

    /**
     * Khối payment chỉ dựng từ dữ liệu đã lưu (giao dịch + phiên) nên gọi lại luôn ra cùng URL / QR: {@code vnp_CreateDate}
     * = lúc tạo giao dịch, {@code vnp_ExpireDate} = hạn giữ chỗ của phiên.
     */
    private Payment block(PaymentTransaction tx) {
        OrderPaymentFacade.SessionInfo s = sessions.session(tx.getCheckoutSessionId()).orElse(null);
        OffsetDateTime created = tx.getCreatedAt() == null ? OffsetDateTime.now(clock) : tx.getCreatedAt();
        OffsetDateTime exp = s != null && s.expiresAt() != null ? s.expiresAt() : created.plusMinutes(15);
        String sessionCode = s != null ? s.code() : "CS" + tx.getCheckoutSessionId();
        long amount = tx.getAmount().longValueExact();
        return switch (tx.getPaymentMethod()) {
            case VNPAY -> new Payment(PaymentMethod.VNPAY.name(), vnpay.url(vnpay.params(tx.paymentCode(), amount,
                    sessionCode, created, exp, null)), null, tx.getStatus().name());
            case VIETQR -> new Payment(PaymentMethod.VIETQR.name(), null, vietqr.build(tx.paymentCode(), amount, exp),
                    tx.getStatus().name());
            case COD -> Payment.cod();
        };
    }

    /** Chỉ chuyển hướng về origin của sàn (chống chuyển hướng mở); khác → trang kết quả mặc định của web. */
    String safeReturnUrl(String url) {
        if (url == null || url.isBlank()) {
            return defaultReturnUrl;
        }
        String o = origin(url);
        if (o != null && allowedOrigins.contains(o)) {
            return url;
        }
        log.warn("return_url ngoài origin của sàn bị thay bằng trang mặc định: {}", url);
        return defaultReturnUrl;
    }

    private static String origin(String url) {
        try {
            URI u = URI.create(url.trim());
            if (u.getScheme() == null || u.getHost() == null) {
                return null;
            }
            String port = u.getPort() == -1 ? "" : ":" + u.getPort();
            return (u.getScheme() + "://" + u.getHost() + port).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
