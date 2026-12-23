// Rút tiền: shop tạo lệnh, sàn duyệt / từ chối / hoàn tất — UC-ADM-04, UC-ADM-05 (API_SPEC 10.10, 11.6; plan C9 D2–D5, D9, D11)
package com.genie.payment.wallet.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.payment.wallet.application.WalletPoster.WalletIntegrityException;
import com.genie.payment.wallet.domain.VendorWallet;
import com.genie.payment.wallet.domain.VendorWalletRepository;
import com.genie.payment.wallet.domain.WalletTransaction;
import com.genie.payment.wallet.domain.WithdrawalRequest;
import com.genie.payment.wallet.domain.WithdrawalRequestRepository;
import com.genie.payment.wallet.domain.WithdrawalStatus;
import com.genie.vendor.shop.application.ShopFacade;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mọi thay đổi ví đi qua {@link WalletPoster} (N1) trong <b>một</b> transaction cùng lệnh rút:
 * <ul>
 *   <li><b>Tạo lệnh</b> (D2–D5): khóa ví → một lệnh mở / ví (D4) → giữ tiền ({@code pending += amount}) → lệnh {@code PENDING}
 *       chụp tài khoản nhận đã xác minh (N2), nhật ký {@code WITHDRAWAL_REQUESTED};</li>
 *   <li><b>Duyệt chi</b> (D9): shop phải {@code VERIFIED}, {@code PENDING → APPROVED}, trả khối chuyển khoản {@code TRWD…};</li>
 *   <li><b>Hoàn tất</b> (D11 — SePay báo tiền ra hoặc xác nhận tay): {@code settleWithdrawal(paid)} + {@code DEBIT_WITHDRAWAL}
 *       + sổ cái {@code PAYOUT_SETTLE} (Nợ {@code VENDOR_PAYABLE} / Có {@code BANK}) + nhật ký {@code PAYOUT_APPROVED};</li>
 *   <li><b>Từ chối</b>: trả tiền giữ về khả dụng + nhật ký {@code PAYOUT_REJECTED}.</li>
 * </ul>
 * Bước {@code PROCESSING} của entity không dùng trong TLCN (API không có bước "đã chuyển" — D9).
 */
@Service
public class WithdrawalService {

    public static final Set<WithdrawalStatus> OPEN = WithdrawalRequest.OPEN_STATUSES;
    public static final Set<String> REJECT_CODES = Set.of("ACCOUNT_MISMATCH", "OPEN_DISPUTE", "SUSPICIOUS", "OTHER");
    public static final Set<String> LIST_STATUSES =
            Set.of("PENDING", "APPROVED", "PROCESSING", "COMPLETED", "REJECTED", "UNCONFIRMED");
    /** Lệnh đã duyệt chi quá chừng này mà SePay chưa báo tiền ra → hàng "chưa xác nhận" (UC-ADM-05 b4). */
    public static final Duration UNCONFIRMED_AFTER = Duration.ofHours(24);
    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final WithdrawalRequestRepository requests;
    private final VendorWalletRepository walletRepo;
    private final WalletPoster wallets;
    private final LedgerPoster ledger;
    private final ShopFacade shops;
    private final AuditLogger audit;
    private final WithdrawalNotifier notifier;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    private final long minWithdrawal;

    public WithdrawalService(WithdrawalRequestRepository requests, VendorWalletRepository walletRepo, WalletPoster wallets,
                             LedgerPoster ledger, ShopFacade shops, AuditLogger audit, WithdrawalNotifier notifier,
                             NamedParameterJdbcTemplate jdbc, Clock clock,
                             @Value("${genie.wallet.min-withdrawal:100000}") long minWithdrawal) {
        this.requests = requests;
        this.walletRepo = walletRepo;
        this.wallets = wallets;
        this.ledger = ledger;
        this.shops = shops;
        this.audit = audit;
        this.notifier = notifier;
        this.jdbc = jdbc;
        this.clock = clock;
        this.minWithdrawal = minWithdrawal;
    }

    // =====================================================================================================
    // UC-ADM-04 — Shop tạo lệnh rút
    // =====================================================================================================

    /** Phản hồi {@code 201} của {@code POST /seller/withdrawals} (API 10.10). */
    public record WithdrawalCreated(long id, String code, long amount, String status, String bankAccountMasked,
                                    OffsetDateTime requestedAt) {
    }

    @Transactional
    public WithdrawalCreated request(long vendorUserId, long amount, ClientInfo client) {
        if (amount < minWithdrawal) {
            throw new BusinessException(ErrorCode.WITHDRAWAL_BELOW_MINIMUM, Map.of("min_withdrawal", minWithdrawal));
        }
        ShopFacade.PayoutAccount account = shops.payoutAccount(vendorUserId)
                .filter(ShopFacade.PayoutAccount::verified)
                .orElseThrow(PaymentPayoutAccountGuard::accountNotVerified);
        BigDecimal money = BigDecimal.valueOf(amount).setScale(2);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WithdrawalRequest r;
        try {
            VendorWallet w = wallets.lock(vendorUserId);                          // FOR UPDATE — lệnh song song xếp hàng ở đây
            if (requests.existsByWalletIdAndStatusIn(w.getId(), OPEN)) {
                throw new BusinessException(ErrorCode.WITHDRAWAL_ALREADY_OPEN);
            }
            wallets.holdForWithdrawal(vendorUserId, money);                       // khả dụng không đủ → 400 GNE-WAL-4001
            r = requests.saveAndFlush(WithdrawalRequest.builder()
                    .walletId(w.getId())
                    .amount(money)
                    .bankName(account.bankName())
                    .bankAccountNumber(account.accountNumber())
                    .bankAccountName(account.accountHolder())
                    .status(WithdrawalStatus.PENDING)
                    .requestedAt(now)
                    .build());
        } catch (WalletIntegrityException e) {
            throw new BusinessException(ErrorCode.WALLET_UNDER_REVIEW);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.WITHDRAWAL_ALREADY_OPEN);        // uk_withdrawal_requests_open_wallet
        }
        audit.record(AuditAction.WITHDRAWAL_REQUESTED, vendorUserId, String.valueOf(r.getId()), details(r, vendorUserId),
                client, true);
        notifier.requested(r, vendorUserId, shopName(vendorUserId));
        return created(r);
    }

    /** Dựng lại phản hồi tạo lệnh (gửi lại cùng {@code Idempotency-Key}) — chỉ lệnh của chính shop. */
    @Transactional(readOnly = true)
    public WithdrawalCreated createdView(long vendorUserId, long withdrawalId) {
        WithdrawalRequest r = requests.findById(withdrawalId)
                .filter(x -> ownerOf(x) == vendorUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WITHDRAWAL_NOT_FOUND));
        return created(r);
    }

    private static WithdrawalCreated created(WithdrawalRequest r) {
        return new WithdrawalCreated(r.getId(), WithdrawalCodes.code(r.getId()), r.getAmount().longValueExact(),
                r.getStatus().name(), WithdrawalCodes.bankMasked(r.getBankName(), r.getBankAccountNumber()),
                r.getRequestedAt().atZoneSameInstant(VN).toOffsetDateTime());
    }

    // =====================================================================================================
    // UC-ADM-05 — Hàng chờ Admin (read-model) + khối chuyển khoản
    // =====================================================================================================

    public record ShopRef(long id, String name, String logoUrl) {
    }

    /** Một dòng {@code GET /admin/withdrawals} (API 11.6). */
    public record AdminWithdrawalRow(long id, String code, ShopRef shop, String bankAccountMasked, boolean isAccountVerified,
                                     long amount, String shopKycStatus, OffsetDateTime requestedAt, String status,
                                     OffsetDateTime approvedAt, OffsetDateTime processedAt, String bankReference,
                                     String rejectionCode, String rejectionReason, boolean isUnconfirmed) {
    }

    public record AdminList(List<AdminWithdrawalRow> items, long totalItems, Map<String, Object> summary) {
    }

    @Transactional(readOnly = true)
    public AdminList list(String status, int page, int size) {
        String s = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (s != null && !LIST_STATUSES.contains(s)) {
            throw InvalidRequestException.of("status", "ONE_OF", status,
                    "status ∈ PENDING, APPROVED, PROCESSING, COMPLETED, REJECTED, UNCONFIRMED.");
        }
        if (page < 1) {
            throw InvalidRequestException.of("page", "OUT_OF_RANGE", page, "page ≥ 1.");
        }
        if (size < 1 || size > 100) {
            throw InvalidRequestException.of("size", "OUT_OF_RANGE", size, "size 1–100.");
        }
        OffsetDateTime cutoff = OffsetDateTime.now(clock).minus(UNCONFIRMED_AFTER);
        MapSqlParameterSource p = new MapSqlParameterSource("cutoff", Timestamp.from(cutoff.toInstant()))
                .addValue("lim", size).addValue("off", (long) (page - 1) * size);
        String where;
        if (s == null) {
            where = "";
        } else if ("UNCONFIRMED".equals(s)) {
            where = " WHERE r.status = 'APPROVED' AND r.approved_at < :cutoff";
        } else {
            where = " WHERE r.status = :status";
            p.addValue("status", s);
        }
        List<AdminWithdrawalRow> items = jdbc.query(LIST_SELECT + where
                + " ORDER BY CASE r.status WHEN 'PENDING' THEN 0 WHEN 'APPROVED' THEN 1 WHEN 'PROCESSING' THEN 1 ELSE 2 END,"
                + " r.requested_at DESC, r.id DESC LIMIT :lim OFFSET :off", p, (rs, n) -> {
                    OffsetDateTime approvedAt = vn(rs.getObject("approved_at", OffsetDateTime.class));
                    String st = rs.getString("status");
                    return new AdminWithdrawalRow(rs.getLong("id"), WithdrawalCodes.code(rs.getLong("id")),
                            new ShopRef(rs.getLong("shop_id"), rs.getString("shop_name"), shops.mediaUrl(rs.getString("logo_url"))),
                            WithdrawalCodes.bankMasked(rs.getString("bank_name"), rs.getString("bank_account_number")),
                            rs.getBoolean("account_verified"), rs.getBigDecimal("amount").longValue(),
                            rs.getString("kyc_status"), vn(rs.getObject("requested_at", OffsetDateTime.class)), st,
                            approvedAt, vn(rs.getObject("processed_at", OffsetDateTime.class)), rs.getString("bank_reference"),
                            rs.getString("rejection_code"), rs.getString("rejection_reason"),
                            "APPROVED".equals(st) && approvedAt != null && approvedAt.isBefore(cutoff));
                });
        long total = jdbc.queryForObject("SELECT count(*) FROM withdrawal_requests r" + where, p, Long.class);
        Map<String, Object> summary = jdbc.queryForObject("""
                SELECT count(*) FILTER (WHERE r.status = 'PENDING') AS pending_count,
                       coalesce(sum(r.amount) FILTER (WHERE r.status = 'PENDING' AND vp.kyc_status = 'VERIFIED'), 0) AS payable,
                       coalesce(sum(r.amount) FILTER (WHERE r.status = 'PENDING' AND vp.kyc_status <> 'VERIFIED'), 0) AS blocked,
                       count(*) FILTER (WHERE r.status = 'APPROVED' AND r.approved_at < :cutoff) AS unconfirmed
                FROM withdrawal_requests r
                JOIN vendor_wallets w ON w.id = r.wallet_id
                JOIN vendor_profiles vp ON vp.user_id = w.vendor_id""", p, (rs, n) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("pending_count", rs.getLong("pending_count"));
            m.put("payable_amount", rs.getBigDecimal("payable").longValue());
            m.put("blocked_amount", rs.getBigDecimal("blocked").longValue());
            m.put("unconfirmed_count", rs.getLong("unconfirmed"));
            return m;
        });
        return new AdminList(items, total, summary);
    }

    /** Khối "Chờ chuyển khoản" (API 11.6) — số tài khoản đầy đủ, chỉ cho quyền {@code PROCESS_PAYOUT}. */
    public record Transfer(String bankName, String accountNumber, String accountHolder, long amount, String transferContent,
                           String qrPayload, String qrImageUrl) {
    }

    public record Approved(String status, Transfer transfer) {
    }

    @Transactional(readOnly = true)
    public Transfer transfer(long withdrawalId) {
        return transferOf(requests.findById(withdrawalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WITHDRAWAL_NOT_FOUND)));
    }

    static Transfer transferOf(WithdrawalRequest r) {
        long amount = r.getAmount().longValueExact();
        String content = WithdrawalCodes.transferContent(r.getId());
        String bank = r.getBankName() == null ? "" : r.getBankName();
        // Danh mục ngân hàng (UC-VND-07) chưa có mã BIN Napas → không dựng được chuỗi EMVCo đầy đủ; ảnh QR do qr.sepay.vn dựng
        // theo tên ngân hàng (bỏ khoảng trắng: "MB Bank" → "MBBank"). qr_payload giữ thông tin đủ để đối chiếu bằng mắt.
        String image = "https://qr.sepay.vn/img?acc=" + enc(r.getBankAccountNumber()) + "&bank=" + enc(bank.replace(" ", ""))
                + "&amount=" + amount + "&des=" + enc(content);
        String payload = bank + "|" + r.getBankAccountNumber() + "|" + amount + "|" + content;
        return new Transfer(bank, r.getBankAccountNumber(), r.getBankAccountName(), amount, content, payload, image);
    }

    // =====================================================================================================
    // UC-ADM-05 — Duyệt chi / Từ chối / Hoàn tất
    // =====================================================================================================

    @Transactional
    public Approved approve(long withdrawalId, long adminId) {
        WithdrawalRequest r = locked(withdrawalId);
        if (r.getStatus() != WithdrawalStatus.PENDING) {
            throw invalidStep(r);
        }
        long vendor = ownerOf(r);
        if (!shops.isVerified(vendor)) {
            throw new BusinessException(ErrorCode.WITHDRAWAL_SHOP_NOT_VERIFIED);
        }
        r.approve(adminId, OffsetDateTime.now(clock));
        requests.save(r);
        notifier.approved(r, vendor, shopName(vendor));
        return new Approved(r.getStatus().name(), transferOf(r));
    }

    @Transactional
    public String reject(long withdrawalId, String reasonCode, String note, long adminId, ClientInfo client) {
        String code = reasonCode == null ? null : reasonCode.trim().toUpperCase();
        if (code == null || !REJECT_CODES.contains(code)) {
            throw InvalidRequestException.of("reason_code", "ONE_OF", reasonCode,
                    "reason_code ∈ ACCOUNT_MISMATCH, OPEN_DISPUTE, SUSPICIOUS, OTHER.");
        }
        String text = note == null || note.isBlank() ? null : note.trim();
        if ("OTHER".equals(code) && text == null) {
            throw InvalidRequestException.of("note", "REQUIRED", note, "Chọn lý do \"Khác\" thì cần ghi rõ lý do.");
        }
        if (text != null && text.length() > 400) {
            throw InvalidRequestException.of("note", "TOO_LONG", note, "Lý do tối đa 400 ký tự.");
        }
        WithdrawalRequest r = locked(withdrawalId);
        if (!r.isOpen()) {
            throw invalidStep(r);
        }
        long vendor = ownerOf(r);
        String reason = reasonLabel(code) + (text == null ? "" : " — " + text);
        try {
            wallets.settleWithdrawal(vendor, r.getAmount(), false, WithdrawalCodes.code(r.getId()), null);
        } catch (WalletIntegrityException e) {
            throw new BusinessException(ErrorCode.WALLET_UNDER_REVIEW);
        }
        r.reject(code, reason, adminId, OffsetDateTime.now(clock));
        requests.save(r);
        Map<String, Object> details = details(r, vendor);
        details.put("reason_code", code);
        details.put("reason", reason);
        audit.record(AuditAction.PAYOUT_REJECTED, adminId, String.valueOf(r.getId()), details, client, true);
        notifier.rejected(r, vendor, shopName(vendor), reason);
        return r.getStatus().name();
    }

    /** Xác nhận tay (Finance Officer nhập mã giao dịch ngân hàng) — {@code POST /admin/withdrawals/{id}/complete}. */
    @Transactional
    public String completeManually(long withdrawalId, String bankReference, long adminId, ClientInfo client) {
        String ref = bankReference == null ? null : bankReference.trim();
        if (ref == null || ref.isEmpty()) {
            throw InvalidRequestException.of("bank_reference", "REQUIRED", bankReference, "Cần mã giao dịch ngân hàng.");
        }
        if (ref.length() > 100) {
            throw InvalidRequestException.of("bank_reference", "TOO_LONG", bankReference, "Mã giao dịch tối đa 100 ký tự.");
        }
        WithdrawalRequest r = locked(withdrawalId);
        if (r.getStatus() != WithdrawalStatus.APPROVED && r.getStatus() != WithdrawalStatus.PROCESSING) {
            throw invalidStep(r);
        }
        complete(r, ref, adminId, client, "MANUAL");
        return r.getStatus().name();
    }

    /**
     * Hoàn tất một lệnh đã khóa (D11) — dùng chung cho xác nhận tay và {@link WithdrawalTransferMatcher} (SePay, {@code adminId
     * = null}). Chạy trong transaction của người gọi.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void complete(WithdrawalRequest r, String bankReference, Long adminId, ClientInfo client, String source) {
        long vendor = ownerOf(r);
        String code = WithdrawalCodes.code(r.getId());
        OffsetDateTime now = OffsetDateTime.now(clock);
        WalletTransaction debit;
        try {
            debit = wallets.settleWithdrawal(vendor, r.getAmount(), true, code, "Rút tiền " + code + " — " + bankReference);
        } catch (WalletIntegrityException e) {
            throw new BusinessException(ErrorCode.WALLET_UNDER_REVIEW);
        }
        r.complete(debit.getId(), bankReference, adminId, now);
        requests.save(r);
        ledger.post(LedgerGroup.of(code).vendor(vendor)
                .debit(FinancialEventType.PAYOUT_SETTLE, LedgerAccount.VENDOR_PAYABLE, r.getAmount())
                .credit(FinancialEventType.PAYOUT_SETTLE, LedgerAccount.BANK, r.getAmount())
                .build());
        Map<String, Object> details = details(r, vendor);
        details.put("bank_reference", bankReference);
        details.put("source", source);
        if (adminId == null) {
            audit.record(AuditAction.PAYOUT_APPROVED, AuditActor.SYSTEM, String.valueOf(r.getId()), details,
                    ClientInfo.system(), true);
        } else {
            audit.record(AuditAction.PAYOUT_APPROVED, adminId, String.valueOf(r.getId()), details,
                    client == null ? ClientInfo.system() : client, true);
        }
        notifier.completed(r, vendor, shopName(vendor));
    }

    // ---------- nội bộ ----------

    WithdrawalRequest locked(long withdrawalId) {
        return requests.lockById(withdrawalId).orElseThrow(() -> new BusinessException(ErrorCode.WITHDRAWAL_NOT_FOUND));
    }

    /** {@code users.id} của chủ ví (chủ shop). */
    long ownerOf(WithdrawalRequest r) {
        return walletRepo.findById(r.getWalletId())
                .orElseThrow(() -> new IllegalStateException("Lệnh rút " + r.getId() + " trỏ tới ví không tồn tại"))
                .getVendorId();
    }

    private String shopName(long vendorUserId) {
        return shops.findByVendorUserId(vendorUserId).map(ShopFacade.ShopView::name).orElse("");
    }

    private static BusinessException invalidStep(WithdrawalRequest r) {
        return new BusinessException(ErrorCode.WITHDRAWAL_INVALID_STEP, Map.of("status", r.getStatus().name()));
    }

    private static Map<String, Object> details(WithdrawalRequest r, long vendor) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("code", WithdrawalCodes.code(r.getId()));
        d.put("vendor_id", vendor);
        d.put("amount", r.getAmount().longValueExact());
        d.put("bank_name", r.getBankName());
        d.put("account_number_masked", SellerWalletQuery.maskAccount(r.getBankAccountNumber()));
        return d;
    }

    /** Nhãn tiếng Việt của mã lý do (API 16.4) — ghi vào {@code rejection_reason} cho shop đọc. */
    static String reasonLabel(String code) {
        return switch (code) {
            case "ACCOUNT_MISMATCH" -> "Thông tin tài khoản nhận không khớp chủ shop";
            case "OPEN_DISPUTE" -> "Shop đang có khiếu nại chưa giải quyết";
            case "SUSPICIOUS" -> "Giao dịch cần kiểm tra thêm";
            default -> "Lý do khác";
        };
    }

    private static OffsetDateTime vn(OffsetDateTime t) {
        return t == null ? null : t.atZoneSameInstant(VN).toOffsetDateTime();
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }

    private static final String LIST_SELECT = """
            SELECT r.id, r.amount, r.bank_name, r.bank_account_number, r.status, r.requested_at, r.approved_at,
                   r.processed_at, r.bank_reference, r.rejection_code, r.rejection_reason,
                   vp.id AS shop_id, vp.shop_name, vp.logo_url, vp.kyc_status,
                   (vp.payout_account_verified_at IS NOT NULL
                        AND vp.payout_bank_account_number = r.bank_account_number) AS account_verified
            FROM withdrawal_requests r
            JOIN vendor_wallets w ON w.id = r.wallet_id
            JOIN vendor_profiles vp ON vp.user_id = w.vendor_id""";
}
