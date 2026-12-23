// Tất toán Gateway Clearing / Shipping Payable / Carrier Claim (UC-PAY-06 luồng phụ; policy 9.4; plan sửa sổ cái L06)
package com.genie.payment.settlement.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.payment.claim.domain.CarrierClaim;
import com.genie.payment.claim.domain.CarrierClaimRepository;
import com.genie.payment.claim.domain.CarrierClaimStatus;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.payment.sepay.domain.BankTransaction;
import com.genie.payment.sepay.domain.BankTransactionRepository;
import com.genie.payment.sepay.domain.BankTransactionStatus;
import com.genie.payment.sepay.domain.BankTransferMatchType;
import com.genie.payment.sepay.domain.TransferType;
import com.genie.payment.settlement.domain.LedgerSettlement;
import com.genie.payment.settlement.domain.LedgerSettlementItem;
import com.genie.payment.settlement.domain.LedgerSettlementItemRepository;
import com.genie.payment.settlement.domain.LedgerSettlementRepository;
import com.genie.payment.settlement.domain.SettlementKind;
import com.genie.payment.settlement.domain.SettlementStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mỗi phiếu gắn đúng một giao dịch ngân hàng thật (UNIQUE) và ghi một nhóm bút toán {@code SETTLEMENT} có {@code order_id =
 * NULL} — {@code ShippingCostLedger} cộng {@code SHIPPING_PAYABLE} theo đơn nên bút toán trả hãng không được gắn đơn. Không tất
 * toán nhiều hơn số dư đang có (kiểm sau khóa tư vấn theo loại phiếu, hai người lập cùng lúc không vượt nhau).
 */
@Service
public class SettlementService {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    public record Balances(long gatewayClearing, long shippingPayable, long carrierClaimReceivable,
                           long customerRefundPayable) {
    }

    /** Một đơn còn nợ phí ship hãng (đã đóng ký quỹ — phí đã chốt). */
    public record Payable(long orderId, String orderCode, long owed) {
    }

    public record Allocation(long claimId, long amount) {
    }

    public record Item(Long orderId, Long carrierClaimId, long amount) {
    }

    public record Entry(String account, long debit, long credit) {
    }

    /** Khối chuyển khoản trả hãng (phiếu {@code PENDING}). */
    public record Transfer(String content, long amount) {
    }

    public record View(long id, String code, String kind, String counterparty, long settledAmount, long bankAmount,
                       long differenceAmount, String differenceReason, Long bankTransactionId, String status,
                       long createdBy, OffsetDateTime createdAt, OffsetDateTime postedAt, Transfer transfer,
                       List<Item> items, List<Entry> entries) {
    }

    public record Rows(List<View> items, long total) {
    }

    private final LedgerSettlementRepository settlements;
    private final LedgerSettlementItemRepository items;
    private final BankTransactionRepository bank;
    private final CarrierClaimRepository claims;
    private final LedgerPoster ledger;
    private final AuditLogger audit;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public SettlementService(LedgerSettlementRepository settlements, LedgerSettlementItemRepository items,
                             BankTransactionRepository bank, CarrierClaimRepository claims, LedgerPoster ledger,
                             AuditLogger audit, JdbcTemplate jdbc, Clock clock) {
        this.settlements = settlements;
        this.items = items;
        this.bank = bank;
        this.claims = claims;
        this.ledger = ledger;
        this.audit = audit;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    // ===== đọc =====

    @Transactional(readOnly = true)
    public Balances balances() {
        Map<String, Long> net = new LinkedHashMap<>();
        jdbc.query("""
                SELECT account, coalesce(sum(debit), 0) - coalesce(sum(credit), 0) AS net FROM financial_ledger
                WHERE account IN ('GATEWAY_CLEARING', 'SHIPPING_PAYABLE', 'CARRIER_CLAIM_RECEIVABLE', 'CUSTOMER_REFUND_PAYABLE')
                GROUP BY account""", rs -> {
            net.put(rs.getString(1), rs.getBigDecimal(2).longValue());
        });
        return new Balances(net.getOrDefault("GATEWAY_CLEARING", 0L), -net.getOrDefault("SHIPPING_PAYABLE", 0L),
                net.getOrDefault("CARRIER_CLAIM_RECEIVABLE", 0L), -net.getOrDefault("CUSTOMER_REFUND_PAYABLE", 0L));
    }

    /**
     * Đơn của hãng còn nợ phí ship (L06.04): {@code SHIPPING_PAYABLE} của đơn (bút toán gắn đơn) trừ phần đã nằm trong phiếu
     * trả hãng chưa hủy. Chỉ đơn đã đóng ký quỹ vì khi đó phí mới chốt.
     */
    @Transactional(readOnly = true)
    public List<Payable> carrierPayables(String carrier) {
        return jdbc.query(PAYABLES + " ORDER BY o.id LIMIT 500", (rs, n) -> new Payable(rs.getLong(1), rs.getString(2),
                rs.getBigDecimal(3).longValue()), normalize(carrier));
    }

    private static final String PAYABLES = """
            SELECT o.id, o.order_code, sp.owed - coalesce(st.settled, 0) AS owed
            FROM orders o
            JOIN escrow_ledgers e ON e.order_id = o.id AND e.status IN ('RELEASED', 'REFUNDED')
            JOIN (SELECT order_id, sum(credit) - sum(debit) AS owed FROM financial_ledger
                  WHERE account = 'SHIPPING_PAYABLE' AND order_id IS NOT NULL GROUP BY order_id) sp ON sp.order_id = o.id
            LEFT JOIN (SELECT i.order_id, sum(i.amount) AS settled FROM ledger_settlement_items i
                       JOIN ledger_settlements s ON s.id = i.settlement_id
                       WHERE s.kind = 'CARRIER_PAYMENT' AND s.status IN ('PENDING', 'POSTED') AND i.order_id IS NOT NULL
                       GROUP BY i.order_id) st ON st.order_id = o.id
            WHERE coalesce(o.shipping_carrier, (SELECT s.carrier_type FROM shipment_trackings s
                                                WHERE s.order_id = o.id AND s.direction = 'OUTBOUND'
                                                ORDER BY s.id DESC LIMIT 1)) = ?
              AND sp.owed - coalesce(st.settled, 0) > 0""";

    @Transactional(readOnly = true)
    public Rows list(String kind, String status, int page, int size) {
        Page<LedgerSettlement> p = settlements.search(parse(SettlementKind.class, kind), parse(SettlementStatus.class, status),
                PageRequest.of(Math.max(page, 1) - 1, Math.min(Math.max(size, 1), 100)));
        return new Rows(p.getContent().stream().map(s -> view(s, false)).toList(), p.getTotalElements());
    }

    @Transactional(readOnly = true)
    public View detail(long id) {
        return view(settlements.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND)), true);
    }

    // ===== VNPay chuyển tiền về (L06.03) =====

    /**
     * Nhân viên chọn giao dịch tiền vào chưa khớp và nhập số gộp VNPay đã thu ({@code gross}); phần chênh với tiền ngân hàng là
     * phí cổng. Phí cổng đã ghi lúc thanh toán ({@code genie.payment.vnpay.fee-percent}) thì {@code gross} là số sau phí đó.
     */
    @Transactional
    public View gatewayPayout(long staffId, long bankTransactionId, long gross, String reason, ClientInfo client) {
        lockKind(SettlementKind.GATEWAY_PAYOUT);
        BankTransaction b = usableBankTransaction(bankTransactionId, TransferType.IN);
        long received = b.getAmount().longValue();
        if (gross < received) {
            throw InvalidRequestException.of("gross_amount", "TOO_SMALL", gross,
                    "Số gộp không được nhỏ hơn tiền ngân hàng nhận (" + received + "đ).");
        }
        requireBalance(gross, balances().gatewayClearing());
        LedgerSettlement s = create(SettlementKind.GATEWAY_PAYOUT, "VNPAY", gross, received, reason, staffId);
        ledger.post(LedgerGroup.of(s.getCode())
                .debit(FinancialEventType.SETTLEMENT, LedgerAccount.BANK, received)
                .debit(FinancialEventType.SETTLEMENT, LedgerAccount.GATEWAY_FEE_EXPENSE, gross - received)
                .credit(FinancialEventType.SETTLEMENT, LedgerAccount.GATEWAY_CLEARING, gross).build());
        return post(s, b, staffId, client);
    }

    // ===== Trả hãng (L06.04) =====

    /**
     * Lập phiếu trả hãng {@code PENDING} cho các đơn đã chọn (mỗi đơn trả đúng phần còn nợ). {@code invoice} = số tiền theo hóa
     * đơn hãng sẽ chuyển; chênh với số đã ghi đưa vào chi phí khi SePay báo tiền ra {@code TRST{id}}.
     */
    @Transactional
    public View carrierPayment(long staffId, String carrier, List<Long> orderIds, long invoice, String reason,
                               ClientInfo client) {
        lockKind(SettlementKind.CARRIER_PAYMENT);
        if (orderIds == null || orderIds.isEmpty()) {
            throw InvalidRequestException.of("order_ids", "REQUIRED", null, "Chọn ít nhất một đơn.");
        }
        if (invoice <= 0) {
            throw InvalidRequestException.of("invoice_amount", "TOO_SMALL", invoice, "Số tiền hóa đơn phải > 0.");
        }
        Set<Long> wanted = new LinkedHashSet<>(orderIds);
        Map<Long, Payable> owed = carrierPayables(carrier).stream().filter(p -> wanted.contains(p.orderId()))
                .collect(Collectors.toMap(Payable::orderId, p -> p));
        if (owed.size() != wanted.size()) {
            throw InvalidRequestException.of("order_ids", "NOT_PAYABLE", orderIds,
                    "Có đơn không còn nợ phí ship của hãng này hoặc chưa đóng ký quỹ.");
        }
        long settled = owed.values().stream().mapToLong(Payable::owed).sum();
        requireBalance(settled, balances().shippingPayable());
        LedgerSettlement s = create(SettlementKind.CARRIER_PAYMENT, normalize(carrier), settled, invoice, reason, staffId);
        for (Payable p : owed.values()) {
            items.save(LedgerSettlementItem.builder().settlementId(s.getId()).orderId(p.orderId())
                    .amount(BigDecimal.valueOf(p.owed())).build());
        }
        return view(s, true);
    }

    /**
     * SePay báo tiền ra {@code TRST{id}} đúng số hóa đơn (L06.04): ghi Nợ {@code SHIPPING_PAYABLE} số đã ghi, chênh hóa đơn vào
     * {@code MARKETING_EXPENSE}, Có {@code BANK}. Trả {@code null} khi không khớp (người gọi để giao dịch {@code UNMATCHED}).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String postCarrierPayment(long settlementId, BankTransaction b) {
        LedgerSettlement s = settlements.lockById(settlementId).orElse(null);
        if (s == null || s.getKind() != SettlementKind.CARRIER_PAYMENT) {
            return "SETTLEMENT_NOT_FOUND";
        }
        if (s.getStatus() != SettlementStatus.PENDING) {
            return "SETTLEMENT_" + s.getStatus();
        }
        if (b.getAmount().compareTo(s.getBankAmount()) != 0) {
            return "AMOUNT_MISMATCH: cần " + s.getBankAmount().longValue() + ", chuyển " + b.getAmount().longValue();
        }
        long diff = s.getDifferenceAmount().longValue();
        ledger.post(LedgerGroup.of(s.getCode())
                .debit(FinancialEventType.SETTLEMENT, LedgerAccount.SHIPPING_PAYABLE, s.getSettledAmount())
                .debit(FinancialEventType.SETTLEMENT, LedgerAccount.MARKETING_EXPENSE, Math.max(diff, 0))
                .credit(FinancialEventType.SETTLEMENT, LedgerAccount.BANK, s.getBankAmount())
                .credit(FinancialEventType.SETTLEMENT, LedgerAccount.MARKETING_EXPENSE, Math.max(-diff, 0)).build());
        s.post(b.getId(), OffsetDateTime.now(clock));
        settlements.save(s);
        record(AuditAction.SETTLEMENT_POSTED, null, s, ClientInfo.system());
        return null;
    }

    @Transactional
    public View cancel(long staffId, long id, ClientInfo client) {
        LedgerSettlement s = settlements.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (s.getStatus() != SettlementStatus.PENDING) {
            throw new BusinessException(ErrorCode.SETTLEMENT_INVALID_STEP, "Chỉ hủy phiếu chưa chuyển khoản.");
        }
        s.cancel();
        settlements.save(s);
        record(AuditAction.SETTLEMENT_CANCELLED, staffId, s, client);
        return view(s, true);
    }

    // ===== Hãng đền (L06.05) =====

    /**
     * Gắn một giao dịch tiền vào với một hoặc nhiều khoản đòi {@code OPEN}; tổng phân bổ phải bằng tiền ngân hàng. Đền thiếu:
     * {@code acceptShortfall} → ghi phần thiếu vào {@code CARRIER_LOSS_EXPENSE} và đóng khoản; không → giữ {@code OPEN} chờ đền
     * thêm. Đền dư → Có {@code CARRIER_LOSS_EXPENSE}.
     */
    @Transactional
    public View carrierCompensation(long staffId, long bankTransactionId, List<Allocation> allocations,
                                    boolean acceptShortfall, String reason, ClientInfo client) {
        lockKind(SettlementKind.CARRIER_COMPENSATION);
        BankTransaction b = usableBankTransaction(bankTransactionId, TransferType.IN);
        if (allocations == null || allocations.isEmpty()) {
            throw InvalidRequestException.of("allocations", "REQUIRED", null, "Chọn ít nhất một khoản đòi.");
        }
        long received = b.getAmount().longValue();
        long total = allocations.stream().mapToLong(Allocation::amount).sum();
        if (total != received || allocations.stream().anyMatch(a -> a.amount() <= 0)) {
            throw InvalidRequestException.of("allocations", "NOT_BALANCED", total,
                    "Tổng phân bổ phải bằng đúng tiền ngân hàng nhận (" + received + "đ), mỗi khoản > 0.");
        }
        BigDecimal reduction = BigDecimal.ZERO;
        BigDecimal excess = BigDecimal.ZERO;
        BigDecimal shortfall = BigDecimal.ZERO;
        Set<String> carriers = new LinkedHashSet<>();
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<CarrierClaim> touched = new ArrayList<>();
        for (Allocation a : allocations.stream().sorted((x, y) -> Long.compare(x.claimId(), y.claimId())).toList()) {
            CarrierClaim c = claims.lockById(a.claimId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
            if (c.getStatus() != CarrierClaimStatus.OPEN) {
                throw new BusinessException(ErrorCode.CARRIER_CLAIM_INVALID_STEP, "Khoản đòi #" + c.getId() + " không còn mở.");
            }
            CarrierClaim.Compensation r = c.compensate(BigDecimal.valueOf(a.amount()), acceptShortfall, now);
            reduction = reduction.add(r.reduction());
            excess = excess.add(r.excess());
            shortfall = shortfall.add(r.shortfall());
            carriers.add(c.getCarrierType());
            touched.add(c);
        }
        if (carriers.size() > 1) {
            throw InvalidRequestException.of("allocations", "MIXED_CARRIERS", carriers, "Một phiếu chỉ cho một hãng.");
        }
        claims.saveAll(touched);
        LedgerSettlement s = create(SettlementKind.CARRIER_COMPENSATION, carriers.iterator().next(),
                reduction.add(shortfall).longValue(), received, reason, staffId);
        for (Allocation a : allocations) {
            items.save(LedgerSettlementItem.builder().settlementId(s.getId()).carrierClaimId(a.claimId())
                    .amount(BigDecimal.valueOf(a.amount())).build());
        }
        ledger.post(LedgerGroup.of(s.getCode())
                .debit(FinancialEventType.SETTLEMENT, LedgerAccount.BANK, received)
                .debit(FinancialEventType.SETTLEMENT, LedgerAccount.CARRIER_LOSS_EXPENSE, shortfall)
                .credit(FinancialEventType.SETTLEMENT, LedgerAccount.CARRIER_CLAIM_RECEIVABLE, reduction.add(shortfall))
                .credit(FinancialEventType.SETTLEMENT, LedgerAccount.CARRIER_LOSS_EXPENSE, excess).build());
        return post(s, b, staffId, client);
    }

    /** Hãng không đền, sàn chấp nhận mất phần còn lại (API 11.19 {@code write-off}): Nợ Carrier Loss / Có khoản đòi. */
    @Transactional
    public void writeOff(long staffId, long claimId, String reason, ClientInfo client) {
        String why = reason == null ? "" : reason.strip();
        if (why.isEmpty() || why.length() > 500) {
            throw InvalidRequestException.of("reason", "REQUIRED", null, "Nhập lý do (≤ 500 ký tự).");
        }
        CarrierClaim c = claims.lockById(claimId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (c.getStatus() != CarrierClaimStatus.OPEN) {
            throw new BusinessException(ErrorCode.CARRIER_CLAIM_INVALID_STEP);
        }
        BigDecimal out = c.writeOff(why, OffsetDateTime.now(clock));
        claims.save(c);
        ledger.post(LedgerGroup.of("CLAIM-" + c.getId()).order(c.getOrderId())
                .debit(FinancialEventType.SETTLEMENT, LedgerAccount.CARRIER_LOSS_EXPENSE, out)
                .credit(FinancialEventType.SETTLEMENT, LedgerAccount.CARRIER_CLAIM_RECEIVABLE, out).build());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("claim_id", c.getId());
        details.put("order_id", c.getOrderId());
        details.put("carrier", c.getCarrierType());
        details.put("written_off", out.longValue());
        details.put("reason", why);
        audit.record(AuditAction.CARRIER_CLAIM_WRITTEN_OFF, staffId, String.valueOf(c.getId()), details, client, true);
    }

    // ===== nội bộ =====

    private BankTransaction usableBankTransaction(long id, TransferType type) {
        BankTransaction b = bank.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (b.getTransferType() != type) {
            throw InvalidRequestException.of("bank_transaction_id", "WRONG_DIRECTION", id,
                    type == TransferType.IN ? "Chọn giao dịch tiền vào." : "Chọn giao dịch tiền ra.");
        }
        if (b.getStatus() == BankTransactionStatus.MATCHED || settlements.existsByBankTransactionId(id)) {
            throw new BusinessException(ErrorCode.BANK_TRANSACTION_ALREADY_SETTLED);
        }
        return b;
    }

    private static void requireBalance(long amount, long balance) {
        if (amount > balance) {
            throw new BusinessException(ErrorCode.SETTLEMENT_EXCEEDS_BALANCE,
                    "Số tất toán " + amount + "đ vượt số dư " + balance + "đ.", Map.of("balance", balance));
        }
    }

    private LedgerSettlement create(SettlementKind kind, String counterparty, long settled, long bankAmount, String reason,
                                    long staffId) {
        LedgerSettlement s = settlements.saveAndFlush(LedgerSettlement.builder()
                .code("TMP-" + UUID.randomUUID().toString().substring(0, 30)).kind(kind).counterparty(counterparty)
                .settledAmount(BigDecimal.valueOf(settled)).bankAmount(BigDecimal.valueOf(bankAmount))
                .differenceAmount(BigDecimal.valueOf(bankAmount - settled))
                .differenceReason(reason == null || reason.isBlank() ? null : reason.strip())
                .status(SettlementStatus.PENDING).createdBy(staffId).build());
        s.setCode("STL-" + OffsetDateTime.now(clock).atZoneSameInstant(VN).format(DAY) + "-" + s.getId());
        return settlements.save(s);
    }

    private View post(LedgerSettlement s, BankTransaction b, long staffId, ClientInfo client) {
        s.post(b.getId(), OffsetDateTime.now(clock));
        settlements.save(s);
        b.matched(BankTransferMatchType.SETTLEMENT, s.getId());
        bank.save(b);
        record(AuditAction.SETTLEMENT_POSTED, staffId, s, client);
        return view(s, true);
    }

    /** Khóa tư vấn theo loại phiếu: kiểm số dư rồi ghi sổ không bị phiếu khác cùng loại chen giữa. */
    private void lockKind(SettlementKind kind) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtext(?))", rs -> { }, "settlement:" + kind.name());
    }

    private void record(AuditAction action, Long staffId, LedgerSettlement s, ClientInfo client) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("code", s.getCode());
        details.put("kind", s.getKind().name());
        details.put("counterparty", s.getCounterparty());
        details.put("settled_amount", s.getSettledAmount().longValue());
        details.put("bank_amount", s.getBankAmount().longValue());
        details.put("difference", s.getDifferenceAmount().longValue());
        if (staffId == null) {
            audit.record(action, AuditActor.SYSTEM, String.valueOf(s.getId()), details, client, true);
        } else {
            audit.record(action, staffId, String.valueOf(s.getId()), details, client, true);
        }
    }

    private View view(LedgerSettlement s, boolean withLines) {
        List<Item> lines = withLines ? items.findBySettlementIdOrderByIdAsc(s.getId()).stream()
                .map(i -> new Item(i.getOrderId(), i.getCarrierClaimId(), i.getAmount().longValue())).toList() : List.of();
        List<Entry> entries = withLines ? jdbc.query("""
                SELECT account, coalesce(sum(debit), 0), coalesce(sum(credit), 0) FROM financial_ledger
                WHERE reference_id = ? GROUP BY account ORDER BY account""",
                (rs, n) -> new Entry(rs.getString(1), rs.getBigDecimal(2).longValue(), rs.getBigDecimal(3).longValue()),
                s.getCode()) : List.of();
        Transfer transfer = s.getKind() == SettlementKind.CARRIER_PAYMENT && s.getStatus() == SettlementStatus.PENDING
                ? new Transfer(s.transferCode(), s.getBankAmount().longValue()) : null;
        return new View(s.getId(), s.getCode(), s.getKind().name(), s.getCounterparty(), s.getSettledAmount().longValue(),
                s.getBankAmount().longValue(), s.getDifferenceAmount().longValue(), s.getDifferenceReason(),
                s.getBankTransactionId(), s.getStatus().name(), s.getCreatedBy(), s.getCreatedAt(), s.getPostedAt(),
                transfer, lines, entries);
    }

    private static String normalize(String carrier) {
        if (carrier == null || carrier.isBlank()) {
            throw InvalidRequestException.of("carrier", "REQUIRED", null, "Chọn hãng vận chuyển.");
        }
        return carrier.trim().toUpperCase(Locale.ROOT);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Giá trị lọc không hợp lệ: " + raw);
        }
    }
}
