// Ví & Escrow của shop — UC-VND-20, UC-ADM-04 (API_SPEC 10.10; plan C9 I02.03, I03.02)
package com.genie.payment.wallet.api;

import com.genie.auth.otp.application.OtpPurpose;
import com.genie.auth.otp.application.RequireStepUp;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.idempotency.IdempotencyStore;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.common.security.RateLimiter;
import com.genie.payment.wallet.application.SellerWalletQuery;
import com.genie.payment.wallet.application.SellerWalletQuery.StatementRow;
import com.genie.payment.wallet.application.SellerWalletQuery.WalletOverview;
import com.genie.payment.wallet.application.WithdrawalService;
import com.genie.payment.wallet.application.WithdrawalService.WithdrawalCreated;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chỉ VENDOR có shop {@code VERIFIED} (Spring Security + {@code KycGateInterceptor} của vendor chặn trước). Mọi dữ liệu theo
 * {@code me.id()} — không nhận id shop từ client (IDOR).
 */
@RestController
@RequestMapping("/api/v1/seller")
public class SellerWalletController {

    static final String IDEM_SCOPE = "withdrawal";
    static final int EXPORT_PER_MINUTE = 10;

    private final SellerWalletQuery wallet;
    private final WithdrawalService withdrawals;
    private final IdempotencyStore idempotency;
    private final RateLimiter rateLimiter;
    private final ApiResponseFactory responses;

    public SellerWalletController(SellerWalletQuery wallet, WithdrawalService withdrawals, IdempotencyStore idempotency,
                                  RateLimiter rateLimiter, ApiResponseFactory responses) {
        this.wallet = wallet;
        this.withdrawals = withdrawals;
        this.idempotency = idempotency;
        this.rateLimiter = rateLimiter;
        this.responses = responses;
    }

    /** Thân {@code POST /seller/withdrawals} — số tiền nguyên VND. */
    public record WithdrawalRequestBody(@NotNull Long amount) {
    }

    @Operation(summary = "UC-VND-20 — Tổng quan ví shop",
            description = "Số dư khả dụng (= balance − đang rút), đang giữ escrow (HELD / FROZEN / DISPUTED), chờ đối soát COD, "
                    + "đang rút, doanh thu 30 ngày so 30 ngày trước, ví dụ cách tính tiền về ví (đơn gần nhất), tài khoản "
                    + "nhận tiền (số tài khoản che), mức rút tối thiểu.")
    @GetMapping("/wallet")
    public ResponseEntity<ApiResponse<WalletOverview>> overview(@CurrentUser AuthUser me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(wallet.overview(me.id())));
    }

    @Operation(summary = "UC-VND-20 — Sổ giao dịch ví (hợp nhất escrow + ví + lệnh rút đang mở)",
            description = "month=YYYY-MM (giờ VN, mặc định tháng hiện tại), type ∈ SALE / RELEASE / PAYOUT / REFUND, q = mã "
                    + "tham chiếu (mã đơn TR-…, PAYOUT-…), page ≥ 1, size 1–100 (mặc định 20). summary: available_months, "
                    + "total_in, total_out. Sai tham số → 422 GNE-VAL-4220.")
    @GetMapping("/wallet/transactions")
    public ResponseEntity<PageResponse<StatementRow>> transactions(@CurrentUser AuthUser me,
                                                                   @RequestParam(required = false) String month,
                                                                   @RequestParam(required = false) String type,
                                                                   @RequestParam(required = false) String q,
                                                                   @RequestParam(defaultValue = "1") int page,
                                                                   @RequestParam(defaultValue = "20") int size) {
        SellerWalletQuery.Filter f = wallet.filter(month, type, q);
        SellerWalletQuery.Statement s = wallet.statement(me.id(), f, page, size);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("month", f.month().toString());
        summary.put("available_months", s.availableMonths());
        summary.put("total_in", s.totalIn());
        summary.put("total_out", s.totalOut());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.pageBody(s.items(),
                PageResponse.Pagination.of(page, size, s.totalItems()), summary));
    }

    @Operation(summary = "UC-VND-20 — Xuất sổ giao dịch ví ra CSV",
            description = "Cùng bộ lọc month / type / q. UTF-8 có BOM (Excel đọc đúng tiếng Việt), tối đa 10.000 dòng, tên tệp "
                    + "so-giao-dich-vi-MM-YYYY.csv. Giới hạn 10 lần / phút (429 GNE-RAT-4290).")
    @GetMapping("/wallet/transactions/export")
    public void export(@CurrentUser AuthUser me, @RequestParam(required = false) String month,
                       @RequestParam(required = false) String type, @RequestParam(required = false) String q,
                       HttpServletResponse response) throws IOException {
        rateLimiter.check("rl:walletexport:" + me.id(), EXPORT_PER_MINUTE, Duration.ofMinutes(1));
        SellerWalletQuery.Filter f = wallet.filter(month, type, q);
        response.setStatus(200);
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(SellerWalletQuery.csvFileName(f.month())).build().toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Content-Disposition");
        wallet.exportCsv(me.id(), f, response.getWriter());
    }

    @Operation(summary = "UC-ADM-04 — Gửi yêu cầu rút tiền (🔁 Idempotency-Key, 🔐 OTP WITHDRAWAL)",
            description = "Header X-OTP-Challenge-Id + X-OTP-Code của challenge purpose=WITHDRAWAL (thiếu / sai → 422 / 410 "
                    + "GNE-AUTH-*). Tiền chuyển từ khả dụng sang \"đang rút\" (balance giữ nguyên — ENTITY 6.4). 422 "
                    + "GNE-WAL-4221 dưới 100.000₫; 400 GNE-WAL-4001 vượt khả dụng; 403 GNE-WAL-4032 chưa có tài khoản nhận "
                    + "tiền đã xác minh (details.next); 409 GNE-WAL-4093 đã có lệnh đang chờ; 409 GNE-WAL-4095 ví đang khóa "
                    + "kiểm tra. Gửi lại cùng khóa → trả lệnh đã tạo.")
    @PostMapping("/withdrawals")
    @RequireStepUp(OtpPurpose.WITHDRAWAL)
    public ResponseEntity<ApiResponse<WithdrawalCreated>> withdraw(@CurrentUser AuthUser me,
                                                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                                                   String idempotencyKey,
                                                                   @Valid @RequestBody WithdrawalRequestBody body,
                                                                   ClientInfo client) {
        if (body.amount() == null || body.amount() <= 0) {
            throw InvalidRequestException.of("amount", "POSITIVE", body.amount(), "Số tiền rút phải lớn hơn 0.");
        }
        Optional<String> done = idempotency.begin(IDEM_SCOPE, me.id(), idempotencyKey);
        if (done.isPresent()) {
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                    .body(responses.created(withdrawals.createdView(me.id(), Long.parseLong(done.get()))).getBody());
        }
        try {
            WithdrawalCreated created = withdrawals.request(me.id(), body.amount(), client);
            idempotency.complete(IDEM_SCOPE, me.id(), idempotencyKey, String.valueOf(created.id()));
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                    .body(responses.created(created).getBody());
        } catch (RuntimeException e) {
            idempotency.abort(IDEM_SCOPE, me.id(), idempotencyKey);
            throw e;
        }
    }
}
