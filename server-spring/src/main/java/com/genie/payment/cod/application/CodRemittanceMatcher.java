package com.genie.payment.cod.application;

import com.genie.payment.sepay.application.BankTransferMatcher;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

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

    public boolean supports(Incoming in) {
        return "IN".equals(in.direction()) && in.codePrefix() == null && in.content() != null
                && carrierPattern.matcher(in.content()).find();
    }

    public Result match(Incoming in) {
        var match = carrierPattern.matcher(in.content());
        if (!match.find()) return Result.unmatched("Unknown COD carrier");
        String carrier = match.group(1).toUpperCase(java.util.Locale.ROOT);
        long id = jdbc.queryForObject("""
                insert into cod_remittances(remittance_code,carrier_type,received_amount,bank_reference,
                    received_at,status,created_at) values (?,?,?,?,?,'WAITING',now()) returning id
                """,Long.class,"COD-"+in.sepayId(),carrier,in.amount(),
                in.referenceCode()==null ? "SEPAY-"+in.sepayId() : in.referenceCode(),
                in.transactionDate()==null ? OffsetDateTime.now(clock) : in.transactionDate());
        return Result.matched("COD_REMITTANCE",id);
    }
}
