// Tiền thu hộ hãng chuyển về tài khoản sàn → mở phiên đối soát WAITING (plan C4 D15, H07.01) — đăng ký vào BankTransferRouter (C3)
package com.genie.payment.cod.application;

import com.genie.payment.sepay.application.BankTransferMatcher;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Tiền <b>vào</b>, không mang mã thanh toán của sàn ({@code TR…}), nội dung có tên hãng theo {@code genie.cod.carrier-patterns}
 * → tạo {@code cod_remittances} {@code WAITING}. Không khớp mẫu → để router xếp {@code UNMATCHED} như C3.
 */
@Component
public class CodRemittanceMatcher implements BankTransferMatcher {

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Pattern carrierPattern;

    public CodRemittanceMatcher(JdbcTemplate jdbc, Clock clock,
            @Value("${genie.cod.carrier-patterns:(?i)\\b(GHN|GHTK|VIETTEL_POST|JNT_EXPRESS)\\b}") String pattern) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.carrierPattern = Pattern.compile(pattern);
    }

    @Override
    public boolean supports(Incoming in) {
        return "IN".equals(in.direction()) && in.codePrefix() == null && in.content() != null
                && carrierPattern.matcher(in.content()).find();
    }

    @Override
    public Result match(Incoming in) {
        var match = carrierPattern.matcher(in.content());
        if (!match.find()) {
            return Result.unmatched("Không nhận ra hãng trong nội dung chuyển khoản");
        }
        String carrier = match.group(1).toUpperCase(Locale.ROOT);
        long id = jdbc.queryForObject("""
                INSERT INTO cod_remittances (remittance_code, carrier_type, received_amount, bank_reference,
                                             received_at, status, created_at)
                VALUES (?, ?, ?, ?, ?, 'WAITING', now()) RETURNING id
                """, Long.class, "COD-" + in.sepayId(), carrier, in.amount(),
                in.referenceCode() == null ? "SEPAY-" + in.sepayId() : in.referenceCode(),
                in.transactionDate() == null ? OffsetDateTime.now(clock) : in.transactionDate());
        return Result.matched("COD_REMITTANCE", id);
    }
}
