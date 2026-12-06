// Cổng của vendor + auth do payment cài: chặn xóa tài khoản nhận tiền khi còn lệnh rút; chặn xin OTP rút khi chưa có
// tài khoản đã xác minh (UC-VND-07, UC-ADM-04; API_SPEC 3.5, 10.10, 10.11; plan C9 D3, D5, D12)
package com.genie.payment.wallet.application;

import com.genie.auth.otp.application.OtpPurpose;
import com.genie.auth.otp.application.StepUpPrecondition;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.payment.wallet.domain.VendorWalletRepository;
import com.genie.payment.wallet.domain.WithdrawalRequest;
import com.genie.payment.wallet.domain.WithdrawalRequestRepository;
import com.genie.vendor.settings.application.PayoutAccountGuard;
import com.genie.vendor.shop.application.ShopFacade;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * <ul>
 *   <li>{@link PayoutAccountGuard} (vendor): còn lệnh {@code PENDING / APPROVED / PROCESSING} → vendor trả
 *       {@code 409 GNE-WAL-4091} khi xóa tài khoản nhận tiền (và khi xin OTP {@code PAYOUT_ACCOUNT_DELETE});</li>
 *   <li>{@link StepUpPrecondition} (auth) mục đích {@code WITHDRAWAL}: chưa có tài khoản nhận tiền đã xác minh →
 *       {@code 403 GNE-WAL-4032} ngay khi xin mã, kèm {@code details.next} trỏ tới Cài đặt.</li>
 * </ul>
 */
@Component
public class PaymentPayoutAccountGuard implements PayoutAccountGuard, StepUpPrecondition {

    /** Màn Cài đặt › Tài khoản nhận tiền của Seller Center (web dẫn người dùng tới đây khi gặp 4032). */
    public static final String SETTINGS_PATH = "/seller/settings";

    private final VendorWalletRepository wallets;
    private final WithdrawalRequestRepository requests;
    private final ShopFacade shops;

    public PaymentPayoutAccountGuard(VendorWalletRepository wallets, WithdrawalRequestRepository requests, ShopFacade shops) {
        this.wallets = wallets;
        this.requests = requests;
        this.shops = shops;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPendingWithdrawal(long vendorUserId) {
        return wallets.findByVendorId(vendorUserId)
                .map(w -> requests.existsByWalletIdAndStatusIn(w.getId(), WithdrawalRequest.OPEN_STATUSES))
                .orElse(false);
    }

    @Override
    public boolean supports(OtpPurpose purpose) {
        return purpose == OtpPurpose.WITHDRAWAL;
    }

    @Override
    @Transactional(readOnly = true)
    public void check(long userId, OtpPurpose purpose) {
        boolean verified = shops.payoutAccount(userId).map(ShopFacade.PayoutAccount::verified).orElse(false);
        if (!verified) {
            throw accountNotVerified();
        }
    }

    static BusinessException accountNotVerified() {
        return new BusinessException(ErrorCode.PAYOUT_ACCOUNT_NOT_VERIFIED, Map.of("next", SETTINGS_PATH));
    }
}
