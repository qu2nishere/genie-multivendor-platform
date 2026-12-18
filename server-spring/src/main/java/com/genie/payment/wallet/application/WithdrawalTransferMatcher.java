// SePay báo tiền RA có nội dung TRWD{id} → hoàn tất lệnh rút (UC-ADM-05 b4–b5; API_SPEC 11.6, 12.1; plan C9 D10)
package com.genie.payment.wallet.application;

import com.genie.common.security.ClientInfo;
import com.genie.payment.sepay.application.BankTransferMatcher;
import com.genie.payment.sepay.application.ContentCodeParser;
import com.genie.payment.wallet.domain.WithdrawalRequest;
import com.genie.payment.wallet.domain.WithdrawalRequestRepository;
import com.genie.payment.wallet.domain.WithdrawalStatus;
import org.springframework.stereotype.Component;

/**
 * Đăng ký vào router webhook SePay của C3 (một webhook duy nhất — README 2026-11-28 mục 4). SePay <b>không</b> chi tiền, chỉ
 * xác nhận tiền đã ra khỏi tài khoản sàn (N3): khớp khi lệnh {@code APPROVED / PROCESSING} và số tiền bằng đúng → hoàn tất
 * như xác nhận tay với {@code bank_reference = referenceCode} (người thực hiện = hệ thống). Lệch số tiền / lệnh chưa duyệt /
 * đã xong → {@code UNMATCHED} (router báo nhân viên), lệnh giữ nguyên — không tự hoàn tất (UC-ADM-05 4b). Webhook gửi lại
 * cùng id SePay đã bị router chặn trước khi tới đây.
 */
@Component
public class WithdrawalTransferMatcher implements BankTransferMatcher {

    private final WithdrawalRequestRepository requests;
    private final WithdrawalService service;

    public WithdrawalTransferMatcher(WithdrawalRequestRepository requests, WithdrawalService service) {
        this.requests = requests;
        this.service = service;
    }

    @Override
    public boolean supports(Incoming in) {
        return "OUT".equals(in.direction()) && ContentCodeParser.WITHDRAWAL.equals(in.codePrefix()) && in.codeId() != null;
    }

    @Override
    public Result match(Incoming in) {
        WithdrawalRequest r = requests.lockById(in.codeId()).orElse(null);
        if (r == null) {
            return Result.unmatched("WITHDRAWAL_NOT_FOUND");
        }
        if (r.getStatus() == WithdrawalStatus.COMPLETED) {
            return Result.unmatched("ALREADY_COMPLETED");
        }
        if (r.getStatus() != WithdrawalStatus.APPROVED && r.getStatus() != WithdrawalStatus.PROCESSING) {
            return Result.unmatched("NOT_APPROVED: " + r.getStatus());
        }
        long expected = r.getAmount().longValueExact();
        if (in.amount() != expected) {
            return Result.unmatched("AMOUNT_MISMATCH: cần " + expected + ", chuyển " + in.amount());
        }
        String ref = in.referenceCode() == null || in.referenceCode().isBlank()
                ? "SEPAY-" + in.sepayId() : in.referenceCode();
        service.complete(r, ref, null, ClientInfo.system(), "SEPAY");
        return Result.matched("WITHDRAWAL", r.getId());
    }
}
