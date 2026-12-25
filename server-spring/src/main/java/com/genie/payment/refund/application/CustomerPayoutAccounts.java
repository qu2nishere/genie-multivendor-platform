// Tài khoản nhận lại tiền trả trùng / trả trễ của khách — kiểm, mã hóa AES-GCM, che số (plan sửa sổ cái L05.06)
package com.genie.payment.refund.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.crypto.AesGcmCipher;
import com.genie.common.error.InvalidRequestException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Cùng danh mục ngân hàng {@code banks/banks.json} với yêu cầu trả hàng (payment không import support). Bản rõ chỉ giải mã cho
 * nhân viên chuyển khoản; khách chỉ thấy bản che.
 */
@Component
public class CustomerPayoutAccounts {

    private static final String AAD = "customer-refund-bank";

    public record Bank(String code, String name) {
    }

    public record Account(String bankCode, String bankName, String accountNumber, String accountHolder) {

        public String masked() {
            String n = accountNumber.trim();
            return bankName + " ••" + (n.length() <= 4 ? n : n.substring(n.length() - 4));
        }
    }

    private final List<Bank> banks;
    private final AesGcmCipher cipher;
    private final ObjectMapper json;

    public CustomerPayoutAccounts(AesGcmCipher cipher, ObjectMapper json) {
        this.cipher = cipher;
        this.json = json;
        try (InputStream in = new ClassPathResource("banks/banks.json").getInputStream()) {
            this.banks = List.copyOf(json.readValue(in, new TypeReference<List<Bank>>() { }));
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được banks/banks.json", e);
        }
    }

    public Account validate(String bankCode, String accountNumber, String accountHolder) {
        Bank bank = banks.stream().filter(b -> b.code().equalsIgnoreCase(bankCode == null ? "" : bankCode.trim()))
                .findFirst().orElseThrow(() -> invalid("bank_code", bankCode, "Ngân hàng không hợp lệ."));
        String number = accountNumber == null ? "" : accountNumber.replaceAll("\\s", "");
        if (!number.matches("\\d{6,20}")) {
            throw invalid("account_number", accountNumber, "Số tài khoản gồm 6–20 chữ số.");
        }
        String holder = accountHolder == null ? "" : accountHolder.trim();
        if (holder.isEmpty() || holder.length() > 100) {
            throw invalid("account_holder", accountHolder, "Nhập tên chủ tài khoản (≤ 100 ký tự).");
        }
        return new Account(bank.code(), bank.name(), number, holder.toUpperCase());
    }

    public String encrypt(Account a) {
        try {
            byte[] plain = json.writeValueAsBytes(Map.of("bank_code", a.bankCode(), "bank_name", a.bankName(),
                    "account_number", a.accountNumber(), "account_holder", a.accountHolder()));
            return Base64.getEncoder().encodeToString(cipher.encrypt(plain, AAD));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public Optional<Account> decrypt(String stored) {
        if (stored == null || stored.isBlank()) {
            return Optional.empty();
        }
        try {
            byte[] plain = cipher.decrypt(Base64.getDecoder().decode(stored), AAD);
            Map<String, String> m = json.readValue(new String(plain, StandardCharsets.UTF_8), new TypeReference<>() { });
            return Optional.of(new Account(m.get("bank_code"), m.get("bank_name"), m.get("account_number"),
                    m.get("account_holder")));
        } catch (RuntimeException | IOException e) {
            return Optional.empty();
        }
    }

    private static InvalidRequestException invalid(String field, Object value, String message) {
        return InvalidRequestException.of(field, "INVALID_VALUE", value, message);
    }
}
