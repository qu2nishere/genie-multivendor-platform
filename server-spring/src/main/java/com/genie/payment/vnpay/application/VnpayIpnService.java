// Xử lý IPN + Return URL của VNPay (UC-PAY-03 b1–8; API 12.1; plan C3 D5, N4, N5, E05.04)
package com.genie.payment.vnpay.application;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.domain.PaymentMethod;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.payment.escrow.application.EscrowFacade.OnlineChannel;
import com.genie.payment.event.PaymentFailedEvent;
import com.genie.payment.vnpay.domain.PaymentTransaction;
import com.genie.payment.vnpay.domain.PaymentTransactionRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * IPN kiểm theo thứ tự (D5): chữ ký ({@code 97}) → giao dịch theo {@code vnp_TxnRef = TR{id}}, khóa dòng ({@code 01}) → số
 * tiền ({@code 04}) → đã kết thúc ({@code 02}) → kết quả. Thành công khi {@code vnp_ResponseCode = 00} <b>và</b>
 * {@code vnp_TransactionStatus = 00}. Lỗi bất ngờ → rollback + {@code 99} (VNPay gửi lại). Return URL chỉ kiểm chữ ký rồi
 * chuyển hướng (N4) — không đổi trạng thái.
 */
@Service
public class VnpayIpnService {

    private static final Logger log = LoggerFactory.getLogger(VnpayIpnService.class);

    /** Phản hồi đúng định dạng VNPay ({@code {"RspCode":"00","Message":"Confirm Success"}}) — không bọc phong bì API. */
    public record IpnResponse(@JsonProperty("RspCode") String rspCode, @JsonProperty("Message") String message) {
        static final IpnResponse OK = new IpnResponse("00", "Confirm Success");
        static final IpnResponse NOT_FOUND = new IpnResponse("01", "Order not found");
        static final IpnResponse ALREADY = new IpnResponse("02", "Order already confirmed");
        static final IpnResponse BAD_AMOUNT = new IpnResponse("04", "Invalid Amount");
        static final IpnResponse BAD_CHECKSUM = new IpnResponse("97", "Invalid Checksum");
        static final IpnResponse ERROR = new IpnResponse("99", "Unknown error");
    }

    /** Kết quả xử lý Return URL: nơi chuyển hướng trình duyệt. */
    public record ReturnTarget(String location, String result, Long sessionId) {
    }

    private final PaymentProperties props;
    private final PaymentTransactionRepository transactions;
    private final PaymentSuccessHandler success;
    private final OrderPaymentFacade orders;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final String defaultReturnUrl;

    public VnpayIpnService(PaymentProperties props, PaymentTransactionRepository transactions,
                           PaymentSuccessHandler success, OrderPaymentFacade orders, ApplicationEventPublisher events,
                           ObjectMapper json, Clock clock, PlatformTransactionManager txManager,
                           @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.props = props;
        this.transactions = transactions;
        this.success = success;
        this.orders = orders;
        this.events = events;
        this.json = json;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
        this.defaultReturnUrl = (webUrl.endsWith("/") ? webUrl.substring(0, webUrl.length() - 1) : webUrl)
                + "/checkout/result";
    }

    public IpnResponse handleIpn(Map<String, String> params) {
        if (!VnpaySignature.verify(params, props.vnpay().hashSecret())) {
            log.warn("IPN VNPay sai chữ ký — TxnRef {}", params.get("vnp_TxnRef"));
            return IpnResponse.BAD_CHECKSUM;
        }
        try {
            return tx.execute(status -> process(params));
        } catch (RuntimeException e) {
            log.error("IPN VNPay lỗi, đã rollback (VNPay sẽ gửi lại) — TxnRef {}: {}", params.get("vnp_TxnRef"), e.toString());
            return IpnResponse.ERROR;
        }
    }

    private IpnResponse process(Map<String, String> params) {
        Optional<Long> id = txnId(params.get("vnp_TxnRef"));
        PaymentTransaction t = id.flatMap(transactions::lockById).orElse(null);
        if (t == null || t.getPaymentMethod() != PaymentMethod.VNPAY) {
            return IpnResponse.NOT_FOUND;
        }
        long amount;
        try {
            amount = Long.parseLong(params.getOrDefault("vnp_Amount", ""));
        } catch (NumberFormatException e) {
            return IpnResponse.BAD_AMOUNT;
        }
        if (amount != Math.multiplyExact(t.getAmount().longValueExact(), 100L)) {
            return IpnResponse.BAD_AMOUNT;
        }
        boolean paid = "00".equals(params.get("vnp_ResponseCode")) && "00".equals(params.get("vnp_TransactionStatus"));
        if (!t.isPending()) {
            if (!paid || t.isReceived()) {
                return IpnResponse.ALREADY;
            }
            if (stillWantsVnpay(t)) {
                // Khách trả xong ở trang trước rồi bấm trả lại vì tin báo tới chậm: tính luôn cho đơn, không bắt trả lần nữa
                transactions.findFirstByCheckoutSessionIdOrderByIdDesc(t.getCheckoutSessionId()).ifPresent(newer -> {
                    newer.cancel("PAID_BY_" + t.paymentCode());
                    transactions.save(newer);
                });
                success.onPaid(t, "VNPAY:" + params.get("vnp_TransactionNo"), payload(params), OnlineChannel.VNPAY,
                        OffsetDateTime.now(clock));
                return IpnResponse.OK;
            }
            log.warn("VNPay báo trả tiền cho giao dịch {} đang {} — mở lệnh hoàn", t.paymentCode(), t.getStatus());
            success.onSuperseded(t, "VNPAY:" + params.get("vnp_TransactionNo"), payload(params));
            return IpnResponse.OK;
        }
        String payload = payload(params);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (paid) {
            success.onPaid(t, "VNPAY:" + params.get("vnp_TransactionNo"), payload, OnlineChannel.VNPAY, now);
        } else {
            t.markFailed(payload);
            transactions.save(t);
            orders.markSessionPaymentFailed(t.getCheckoutSessionId());
            long userId = orders.session(t.getCheckoutSessionId()).map(OrderPaymentFacade.SessionInfo::userId).orElse(0L);
            events.publishEvent(new PaymentFailedEvent(t.getCheckoutSessionId(), userId, PaymentMethod.VNPAY.name(),
                    t.paymentCode(), params.get("vnp_ResponseCode")));
        }
        return IpnResponse.OK;
    }

    /** Đơn vẫn đang chờ trả bằng VNPay đúng số tiền này, chỉ là khách đã xin mã mới hơn. */
    private boolean stillWantsVnpay(PaymentTransaction t) {
        return transactions.findFirstByCheckoutSessionIdOrderByIdDesc(t.getCheckoutSessionId())
                .flatMap(x -> transactions.lockById(x.getId()))
                .filter(x -> !x.getId().equals(t.getId()) && x.isPending() && x.getPaymentMethod() == PaymentMethod.VNPAY
                        && x.getAmount().compareTo(t.getAmount()) == 0)
                .isPresent();
    }

    /** Return URL: kiểm chữ ký rồi chuyển hướng về trang kết quả của giao dịch (`?session=…&session_id=…&result=…`). */
    public ReturnTarget handleReturn(Map<String, String> params) {
        boolean valid = VnpaySignature.verify(params, props.vnpay().hashSecret());
        PaymentTransaction t = txnId(params.get("vnp_TxnRef")).flatMap(transactions::findById).orElse(null);
        String base = t != null && t.getReturnUrl() != null ? t.getReturnUrl() : defaultReturnUrl;
        String result = !valid ? "invalid" : "00".equals(params.get("vnp_ResponseCode")) ? "success" : "failed";
        Long sessionId = t == null ? null : t.getCheckoutSessionId();
        String sep = base.contains("?") ? "&" : "?";
        String location = base + sep + (sessionId == null ? "" : "session=" + sessionId + "&session_id=" + sessionId + "&")
                + "result=" + result;
        return new ReturnTarget(location, result, sessionId);
    }

    static Optional<Long> txnId(String ref) {
        if (ref == null || !ref.startsWith(PaymentTransaction.CODE_PREFIX)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(ref.substring(PaymentTransaction.CODE_PREFIX.length())));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private String payload(Map<String, String> params) {
        Map<String, String> copy = new TreeMap<>(params);
        copy.remove(VnpaySignature.SECURE_HASH);
        copy.remove(VnpaySignature.SECURE_HASH_TYPE);
        try {
            return json.writeValueAsString(copy);
        } catch (JsonProcessingException e) {
            return copy.toString();
        }
    }
}
