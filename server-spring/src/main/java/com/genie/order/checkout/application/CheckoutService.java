package com.genie.order.checkout.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.auth.address.application.AddressSnapshot;
import com.genie.catalog.category.application.CategoryFacade;
import com.genie.common.domain.PaymentMethod;
import com.genie.common.domain.PaymentStatus;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.idempotency.IdempotencyStore;
import com.genie.order.cart.application.PurchaseRules;
import com.genie.order.cart.domain.CartItemRepository;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.AppliedVoucher;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.Discounts;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.LineAllocation;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.PlacedOrder;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.Selection;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.ShopDiscount;
import com.genie.order.checkout.application.CheckoutPricer.Priced;
import com.genie.order.checkout.application.CheckoutPricer.PricedItem;
import com.genie.order.checkout.application.CheckoutPricer.PricedShop;
import com.genie.order.checkout.domain.CheckoutSession;
import com.genie.order.checkout.domain.CheckoutSessionRepository;
import com.genie.order.checkout.domain.SessionStatus;
import com.genie.order.checkout.event.CheckoutCreatedEvent;
import com.genie.order.order.domain.FundingStatus;
import com.genie.common.domain.FundingParty;
import com.genie.common.domain.VoucherType;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderDiscount;
import com.genie.order.order.domain.OrderDiscountRepository;
import com.genie.order.order.domain.OrderItem;
import com.genie.order.order.domain.OrderItemRepository;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.order.reservation.application.ReservationService;
import com.genie.order.reservation.application.ReservationService.Hold;
import com.genie.order.reservation.domain.StockReservation;
import com.genie.vendor.shop.application.ShopFacade;
import com.genie.vendor.shop.application.ShopFacade.ShopBuyInfo;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Đặt hàng — UC-ORD-07 (API_SPEC 6.10, 6.11; plan C2 3.4, D3, D10–D12). Một transaction: tạo phiên {@code INITIATED},
 * mỗi shop một đơn con ({@code PENDING_PAYMENT}) + dòng snapshot + hoa hồng, giữ chỗ tồn kho 15 phút, xóa dòng giỏ đã đặt.
 * COD → phiên {@code COMPLETED}, chốt tồn ngay, đơn chờ shop xác nhận. VNPAY / VIETQR → phiên {@code PAYMENT_PENDING},
 * khối {@code payment} lấy từ cổng {@link PaymentInitiator} (bản thật — chuỗi C3). Chống gửi trùng bằng
 * {@code Idempotency-Key} ({@link IdempotencyStore}).
 */
@Service
public class CheckoutService {

    static final String IDEM_SCOPE = "checkout";
    public static final int NOTE_MAX = 500;

    private final CheckoutPricer pricer;
    private final CheckoutSessionRepository sessions;
    private final OrderRepository orders;
    private final OrderItemRepository orderItems;
    private final CartItemRepository cartItems;
    private final ReservationService reservations;
    private final OrderCodeGenerator codes;
    private final ShopFacade shops;
    private final CategoryFacade categories;
    private final PaymentInitiator payments;
    private final PaymentMethodPolicy methodPolicy;
    private final CheckoutDiscountPolicy discountPolicy;
    private final FlashSaleReservations flashSales;
    private final OrderDiscountRepository orderDiscounts;
    private final IdempotencyStore idempotency;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final Duration ttl;

    public CheckoutService(CheckoutPricer pricer, CheckoutSessionRepository sessions, OrderRepository orders,
                           OrderItemRepository orderItems, CartItemRepository cartItems, ReservationService reservations,
                           OrderCodeGenerator codes, ShopFacade shops, CategoryFacade categories,
                           PaymentInitiator payments, PaymentMethodPolicy methodPolicy,
                           CheckoutDiscountPolicy discountPolicy,
                           FlashSaleReservations flashSales, OrderDiscountRepository orderDiscounts,
                           IdempotencyStore idempotency, ApplicationEventPublisher events,
                           ObjectMapper json, Clock clock, PlatformTransactionManager txManager,
                           @Value("${genie.checkout.reservation-ttl:PT15M}") Duration ttl) {
        this.pricer = pricer;
        this.sessions = sessions;
        this.orders = orders;
        this.orderItems = orderItems;
        this.cartItems = cartItems;
        this.reservations = reservations;
        this.codes = codes;
        this.shops = shops;
        this.categories = categories;
        this.payments = payments;
        this.methodPolicy = methodPolicy;
        this.discountPolicy = discountPolicy;
        this.flashSales = flashSales;
        this.orderDiscounts = orderDiscounts;
        this.idempotency = idempotency;
        this.events = events;
        this.json = json;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
        this.ttl = ttl;
    }

    /** Yêu cầu đặt hàng (6.10). {@code notes} / {@code carriers}: {@code shop_id} (= vendor_profiles.id) → giá trị. */
    public record PlaceCommand(List<Long> cartItemIds, Long addressId, Selection selection, Map<Long, String> notes,
                               Map<Long, String> carriers, PaymentMethod paymentMethod, String returnUrl) {

        public PlaceCommand(List<Long> cartItemIds, Long addressId, Selection selection, Map<Long, String> notes,
                            PaymentMethod paymentMethod, String returnUrl) {
            this(cartItemIds, addressId, selection, notes, Map.of(), paymentMethod, returnUrl);
        }
    }

    /**
     * {@code POST /me/checkout-sessions}. Gửi lại cùng {@code Idempotency-Key} → trả phiên đã tạo (không tạo đơn trùng).
     */
    public CheckoutView place(long userId, PlaceCommand cmd, String idempotencyKey) {
        Optional<String> done = idempotency.begin(IDEM_SCOPE, userId, idempotencyKey);
        if (done.isPresent()) {
            CheckoutView v = get(userId, Long.parseLong(done.get()));
            return v.withPayment(paymentFor(v, userId, cmd.returnUrl()));
        }
        try {
            CheckoutView v = Objects.requireNonNull(tx.execute(status -> doPlace(userId, cmd)));
            idempotency.complete(IDEM_SCOPE, userId, idempotencyKey, String.valueOf(v.id()));
            return v.withPayment(paymentFor(v, userId, cmd.returnUrl()));
        } catch (RuntimeException e) {
            idempotency.abort(IDEM_SCOPE, userId, idempotencyKey);
            throw e;
        }
    }

    /** {@code GET /me/checkout-sessions/{id}} — chỉ chủ phiên; người khác / không có → {@code 404}. */
    @Transactional(readOnly = true)
    public CheckoutView get(long userId, long sessionId) {
        CheckoutSession s = sessions.findById(sessionId).filter(x -> x.getUserId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên đặt hàng."));
        CheckoutView v = view(s, orders.findByCheckoutSessionIdOrderByIdAsc(s.getId()));
        return v.withPayment(currentPayment(v));
    }

    /** Khối payment chỉ đọc của 6.11 (plan C3 D6): COD → chỉ method; online → giao dịch mới nhất (không tạo giao dịch). */
    private PaymentInitiator.Payment currentPayment(CheckoutView v) {
        if (v.paymentMethod() == null) {
            return null;
        }
        if (PaymentMethod.COD.name().equals(v.paymentMethod())) {
            return PaymentInitiator.Payment.cod();
        }
        return payments.current(v.id(), PaymentMethod.valueOf(v.paymentMethod()));
    }

    // ===================== đặt hàng =====================

    private CheckoutView doPlace(long userId, PlaceCommand cmd) {
        if (cmd.paymentMethod() == null) {
            throw InvalidRequestException.of("payment_method", "REQUIRED", null, "Chọn phương thức thanh toán.");
        }
        validateNotes(cmd.notes());
        Priced priced = pricer.price(userId, cmd.cartItemIds(), cmd.addressId(), cmd.selection(), cmd.carriers());
        if (priced.address() == null) {
            throw InvalidRequestException.of("address_id", "REQUIRED", null, "Chọn địa chỉ giao hàng.");
        }
        Set<Long> found = new LinkedHashSet<>();
        priced.shops().forEach(s -> s.items().forEach(i -> found.add(i.cartItemId())));
        List<Long> missing = cmd.cartItemIds().stream().filter(id -> !found.contains(id)).distinct().toList();
        if (!missing.isEmpty()) {
            throw InvalidRequestException.of("cart_item_ids", "NOT_FOUND", missing,
                    "Một số sản phẩm không còn trong giỏ hàng — vui lòng tải lại giỏ.");
        }
        rejectUnavailable(userId, priced);
        rejectDroppedVouchers(cmd.selection(), priced.discounts());
        methodPolicy.require(cmd.paymentMethod(), priced.summary().grandTotal());   // trước khi tạo phiên / giữ hàng / trừ mã

        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime expiresAt = now.plus(ttl);
        CheckoutSession session = sessions.save(CheckoutSession.builder().userId(userId)
                .totalAmount(BigDecimal.valueOf(priced.summary().grandTotal())).status(SessionStatus.INITIATED)
                .cartSnapshotJson(snapshot(priced)).expiresAt(expiresAt).build());

        String address = addressJson(priced.address());
        Discounts disc = priced.discounts();
        Map<Long, BigDecimal> categoryRates = new HashMap<>();
        List<Order> created = new ArrayList<>();
        List<Hold> holds = new ArrayList<>();
        List<FlashSaleReservations.Claim> claims = new ArrayList<>();
        List<OrderDiscount> discountRows = new ArrayList<>();
        Map<Long, List<Long>> cartItemsByVariant = new HashMap<>();
        for (PricedShop s : priced.shops()) {
            ShopDiscount d = disc.forShop(s.vendorUserId());
            Order o = orders.save(Order.builder().orderCode(codes.nextOrderCode()).customerId(userId)
                    .vendorId(s.vendorUserId()).checkoutSessionId(session.getId()).shippingAddressSnapshotJson(address)
                    .subTotal(BigDecimal.valueOf(s.subtotal()))
                    .shippingFee(BigDecimal.valueOf(s.shippingFee() == null ? 0 : s.shippingFee()))
                    .discountAmount(BigDecimal.valueOf(s.shopDiscount()))
                    .platformDiscountAmount(BigDecimal.valueOf(s.platformDiscount()))
                    .shippingDiscountAmount(BigDecimal.valueOf(s.freeshipDiscount()))
                    .coinUsedCount((int) s.coinDiscount()).coinDiscountAmount(BigDecimal.valueOf(s.coinDiscount()))
                    .grandTotal(BigDecimal.valueOf(s.total())).paymentMethod(cmd.paymentMethod())
                    .paymentStatus(PaymentStatus.PENDING).fundingStatus(FundingStatus.UNFUNDED)
                    .status(OrderStatus.PENDING_PAYMENT).buyerNote(note(cmd.notes(), s))
                    .shippingCarrier(s.selectedCarrier()).build());
            created.add(o);
            discountRows.addAll(discountRows(o.getId(), d, disc));
            List<OrderItem> items = new ArrayList<>();
            for (PricedItem i : s.items()) {
                BigDecimal rate = commissionRate(s.vendorUserId(), i.line().categoryId(), categoryRates);
                LineAllocation a = disc.forLine(i.cartItemId());
                // Dòng có suất Flash Sale tách 2 dòng đơn: 1 đơn vị giá Flash + phần còn lại giá thường (plan C6 D16)
                List<long[]> parts = new ArrayList<>();   // {unitPrice, quantity, lineTotal}
                if (i.flashUnits() > 0) {
                    parts.add(new long[] {i.flash().price(), i.flashUnits(), i.flash().price() * i.flashUnits()});
                    claims.add(new FlashSaleReservations.Claim(i.flash().itemId(), i.variantId(), o.getId()));
                }
                int normalQty = i.quantity() - i.flashUnits();
                if (normalQty > 0) {
                    parts.add(new long[] {i.unitPrice(), normalQty, i.unitPrice() * normalQty});
                }
                long[] weights = parts.stream().mapToLong(x -> x[2]).toArray();
                long[] shopPart = split(a.shopDiscount(), weights);
                long[] platformPart = split(a.platformDiscount(), weights);
                long[] coinPart = split(a.coinDiscount(), weights);
                for (int k = 0; k < parts.size(); k++) {
                    long[] part = parts.get(k);
                    BigDecimal lineTotal = BigDecimal.valueOf(part[2]);
                    BigDecimal gross = BigDecimal.valueOf(part[2] - shopPart[k]);   // tiền hàng sau voucher shop
                    BigDecimal commission = gross.multiply(rate).setScale(0, RoundingMode.HALF_UP);
                    items.add(OrderItem.builder().orderId(o.getId()).productVariantId(i.variantId())
                            .productNameSnapshot(i.productName()).skuSnapshot(i.line().sku())
                            .variantNameSnapshot(shorten(i.variantName())).quantity((int) part[1])
                            .unitPrice(BigDecimal.valueOf(part[0])).lineTotal(lineTotal)
                            .shopDiscount(BigDecimal.valueOf(shopPart[k]))
                            .platformDiscount(BigDecimal.valueOf(platformPart[k]))
                            .coinDiscount(BigDecimal.valueOf(coinPart[k]))
                            .proratedDiscount(BigDecimal.valueOf(shopPart[k] + platformPart[k] + coinPart[k]))
                            .grossAmount(gross).commissionRate(rate).commissionAmount(commission)
                            .vendorReceivable(gross.subtract(commission)).build());
                    holds.add(new Hold(o.getId(), i.variantId(), (int) part[1]));
                }
                cartItemsByVariant.computeIfAbsent(i.variantId(), k -> new ArrayList<>()).add(i.cartItemId());
            }
            orderItems.saveAll(items);
        }
        orderDiscounts.saveAll(discountRows);

        List<StockReservation> held;
        try {
            held = reservations.reserveAll(holds, now, expiresAt);
        } catch (ReservationService.OutOfStockException e) {
            // Vừa hết hàng giữa xem trước và đặt (người khác mua trước) — rollback toàn bộ phiên
            throw new BusinessException(ErrorCode.OUT_OF_STOCK, Map.of("out_of_stock_cart_item_ids",
                    cartItemsByVariant.getOrDefault(e.variantId(), List.of())));
        }
        cartItems.deleteAllByIdInBatch(found);
        if (!claims.isEmpty()) {
            flashSales.reserve(session.getId(), userId, claims);   // 409 GNE-INV-4091 / GNE-PRO-4093 → rollback cả phiên
        }
        if (disc.applied()) {
            // Trừ lượt voucher / ngân sách / Điểm trong cùng transaction (plan C6 D1, D8, D9) — lỗi → rollback cả phiên
            discountPolicy.commit(new CheckoutDiscountPolicy.CommitRequest(session.getId(), userId, disc,
                    created.stream().map(o -> new PlacedOrder(o.getId(), o.getVendorId())).toList()));
        }

        if (cmd.paymentMethod() == PaymentMethod.COD) {
            reservations.confirmAll(held);
            flashSales.confirm(session.getId());   // COD chốt suất Flash Sale ngay khi đặt (plan C6 D17)
            session.complete(now);
        } else {
            session.markPaymentPending();
        }
        sessions.save(session);
        events.publishEvent(new CheckoutCreatedEvent(session.getId(), userId,
                created.stream().map(Order::getId).toList(), cmd.paymentMethod().name(),
                priced.summary().grandTotal()));
        return view(session, created);
    }

    /** Lỗi theo đúng loại (API 6.10): shop nghỉ / không giao được → 4093, hàng của chính mình → 4094, không còn bán → 4042, còn lại → 4090. */
    private static void rejectUnavailable(long userId, Priced priced) {
        List<Long> restingShops = new ArrayList<>();
        List<Long> outOfStock = new ArrayList<>();
        List<Long> unavailable = new ArrayList<>();
        boolean own = false;
        for (PricedShop s : priced.shops()) {
            for (PricedItem i : s.items()) {
                if (i.isAvailable()) {
                    continue;
                }
                if (i.line().vendorUserId() == userId) {
                    own = true;
                } else if ("SHOP_ON_VACATION".equals(i.unavailableReason())
                        || CheckoutPricer.SHIPPING_UNAVAILABLE.equals(i.unavailableReason())) {
                    if (s.shop() != null && !restingShops.contains(s.shop().shopId())) {
                        restingShops.add(s.shop().shopId());
                    }
                } else if (PurchaseRules.Reason.PRODUCT_UNAVAILABLE.name().equals(i.unavailableReason())) {
                    unavailable.add(i.cartItemId());
                } else {
                    outOfStock.add(i.cartItemId());
                }
            }
        }
        if (own) {
            throw new BusinessException(ErrorCode.OWN_SHOP_PRODUCT);
        }
        if (!unavailable.isEmpty()) {
            throw new BusinessException(ErrorCode.PRODUCT_UNAVAILABLE, Map.of("unavailable_cart_item_ids", unavailable));
        }
        if (!restingShops.isEmpty()) {
            throw new BusinessException(ErrorCode.SHOP_ON_VACATION, Map.of("shop_ids", restingShops));
        }
        if (!outOfStock.isEmpty()) {
            throw new BusinessException(ErrorCode.OUT_OF_STOCK, Map.of("out_of_stock_cart_item_ids", outOfStock));
        }
    }

    /**
     * Đặt hàng với lựa chọn tay mà một mã không còn áp được (hết lượt / hết hạn giữa xem trước và đặt) → {@code 422
     * GNE-VCH-4221 details{voucher_id, reason}}; web tính lại không có mã đó (plan C6 D11). Chế độ tự chọn không lỗi.
     */
    private static void rejectDroppedVouchers(Selection selection, Discounts disc) {
        if (selection == null || selection.auto() || disc.warnings().isEmpty()) {
            return;
        }
        CheckoutDiscountPolicy.Warning w = disc.warnings().get(0);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("voucher_id", w.voucherId());
        details.put("reason", w.reason());
        throw new BusinessException(ErrorCode.VOUCHER_NOT_APPLICABLE, w.message(), details);
    }

    /** Dòng {@code order_discounts} của một đơn con: một dòng / mã có phần giảm > 0 (plan C6 D8). */
    private static List<OrderDiscount> discountRows(long orderId, ShopDiscount d, Discounts disc) {
        List<OrderDiscount> rows = new ArrayList<>();
        if (d.shopVoucher() != null && d.shopDiscount() > 0) {
            rows.add(discountRow(orderId, d.shopVoucher(), d.shopDiscount()));
        }
        if (disc.platform() != null && d.platformDiscount() > 0) {
            rows.add(discountRow(orderId, disc.platform(), d.platformDiscount()));
        }
        if (disc.freeship() != null && d.freeshipDiscount() > 0) {
            rows.add(discountRow(orderId, disc.freeship(), d.freeshipDiscount()));
        }
        if (d.coinDiscount() > 0) {
            rows.add(OrderDiscount.builder().orderId(orderId).discountAmount(BigDecimal.valueOf(d.coinDiscount()))
                    .fundedBy(FundingParty.PLATFORM).build());   // voucher_type NULL = dòng Điểm
        }
        return rows;
    }

    private static OrderDiscount discountRow(long orderId, AppliedVoucher v, long amount) {
        return OrderDiscount.builder().orderId(orderId).voucherId(v.id()).voucherCodeSnapshot(v.code())
                .discountAmount(BigDecimal.valueOf(amount)).voucherType(VoucherType.valueOf(v.type()))
                .fundedBy(v.fundedBy() == null ? null : FundingParty.valueOf(v.fundedBy())).build();
    }

    /** Chia {@code total} theo trọng số (làm tròn xuống, phần dư dồn phần lớn nhất — tổng đúng bằng {@code total}). */
    static long[] split(long total, long[] weights) {
        long[] out = new long[weights.length];
        if (weights.length == 0 || total <= 0) {
            return out;
        }
        long sum = 0;
        int biggest = 0;
        for (int k = 0; k < weights.length; k++) {
            sum += weights[k];
            if (weights[k] > weights[biggest]) {
                biggest = k;
            }
        }
        if (sum <= 0) {
            out[biggest] = total;
            return out;
        }
        long given = 0;
        for (int k = 0; k < weights.length; k++) {
            out[k] = BigDecimal.valueOf(total).multiply(BigDecimal.valueOf(weights[k]))
                    .divide(BigDecimal.valueOf(sum), 0, RoundingMode.DOWN).longValue();
            given += out[k];
        }
        out[biggest] += total - given;
        return out;
    }

    /** Hoa hồng chụp vào dòng đơn (D12): thỏa thuận riêng của shop → ngành → 5%. */
    private BigDecimal commissionRate(long vendorUserId, Long categoryId, Map<Long, BigDecimal> cache) {
        BigDecimal categoryRate = categoryId == null ? null
                : cache.computeIfAbsent(categoryId, categories::effectiveCommissionRate);
        return shops.effectiveCommissionRate(vendorUserId, categoryRate);
    }

    private static void validateNotes(Map<Long, String> notes) {
        if (notes == null) {
            return;
        }
        notes.forEach((shopId, n) -> {
            if (n != null && n.length() > NOTE_MAX) {
                throw InvalidRequestException.of("notes", "TOO_LONG", shopId, "Lời nhắn tối đa 500 ký tự.");
            }
        });
    }

    private static String note(Map<Long, String> notes, PricedShop s) {
        if (notes == null || s.shop() == null) {
            return null;
        }
        String n = notes.get(s.shop().shopId());
        return n == null || n.isBlank() ? null : n.trim();
    }

    private String addressJson(AddressSnapshot a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("address_id", a.addressId());
        m.put("recipient_name", a.recipientName());
        m.put("phone_number", a.phoneNumber());
        m.put("address_line", a.addressLine());
        m.put("ward_code", a.wardCode());
        m.put("ward", a.ward());
        m.put("province_id", a.provinceId());
        m.put("province", a.province());
        m.put("delivery_note", a.deliveryNote());
        m.put("full_address", a.fullAddress());
        return write(m);
    }

    private String snapshot(Priced p) {
        List<Map<String, Object>> lines = new ArrayList<>();
        p.shops().forEach(s -> s.items().forEach(i -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("cart_item_id", i.cartItemId());
            m.put("variant_id", i.variantId());
            m.put("vendor_id", s.vendorUserId());
            m.put("quantity", i.quantity());
            m.put("unit_price", i.unitPrice());
            if (i.flashUnits() > 0) {
                m.put("flash_sale_item_id", i.flash().itemId());
                m.put("flash_price", i.flash().price());
            }
            lines.add(m);
        }));
        // Phí ship shop tự chịu khi đạt ngưỡng freeship của shop — ký quỹ trừ vào tiền shop (UC-PAY-05; plan C3 D12)
        List<Map<String, Object>> shopsJson = new ArrayList<>();
        p.shops().forEach(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("vendor_id", s.vendorUserId());
            m.put("shipping_fee", s.shippingFee() == null ? 0 : s.shippingFee());
            m.put("base_shipping_fee", s.baseShippingFee() == null ? 0 : s.baseShippingFee());
            m.put("free_by_shop", s.freeByShop());
            shopsJson.add(m);
        });
        return write(Map.of("lines", lines, "shops", shopsJson, "grand_total", p.summary().grandTotal()));
    }

    private String write(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    // ===================== đọc =====================

    private CheckoutView view(CheckoutSession s, List<Order> list) {
        Map<Long, ShopBuyInfo> info = shops.buyInfo(list.stream().map(Order::getVendorId).toList(),
                OffsetDateTime.now(clock));
        long sub = 0, ship = 0, disc = 0, coin = 0;
        List<CheckoutView.OrderLine> lines = new ArrayList<>();
        for (Order o : list) {
            ShopBuyInfo si = info.get(o.getVendorId());
            lines.add(new CheckoutView.OrderLine(o.getId(), o.getOrderCode(),
                    new CheckoutView.Shop(si == null ? 0 : si.shopId(), si == null ? "" : si.mini().name()),
                    money(o.getGrandTotal())));
            sub += money(o.getSubTotal());
            ship += money(o.getShippingFee());
            disc += money(o.getDiscountAmount()) + money(o.getPlatformDiscountAmount())
                    + money(o.getShippingDiscountAmount());
            coin += money(o.getCoinDiscountAmount());
        }
        String method = list.isEmpty() || list.get(0).getPaymentMethod() == null ? null
                : list.get(0).getPaymentMethod().name();
        return new CheckoutView(s.getId(), OrderCodeGenerator.sessionCode(s.getId()), s.getStatus().name(), method,
                s.getCreatedAt(), s.getExpiresAt(), lines,
                new CheckoutView.Summary(sub, ship, disc, coin, money(s.getTotalAmount())), null,
                methodPolicy.options(money(s.getTotalAmount()), 0));   // đã đặt xong: không đổi được Điểm
    }

    /** Khối payment: COD → chỉ method; online còn chờ → hỏi cổng thanh toán; đã kết thúc → null. */
    private PaymentInitiator.Payment paymentFor(CheckoutView v, long userId, String returnUrl) {
        if (PaymentMethod.COD.name().equals(v.paymentMethod())) {
            return PaymentInitiator.Payment.cod();
        }
        if (!SessionStatus.PAYMENT_PENDING.name().equals(v.status()) || v.paymentMethod() == null) {
            return null;
        }
        return payments.initiate(new PaymentInitiator.PaymentRequest(v.id(), v.code(), userId,
                v.summary().grandTotal(), PaymentMethod.valueOf(v.paymentMethod()), v.reservationExpiresAt(),
                returnUrl));
    }

    private static long money(BigDecimal v) {
        return v == null ? 0 : v.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /** Tên ghép từ thuộc tính có thể dài hơn cột {@code variant_name_snapshot}; cắt bớt chứ không làm hỏng việc đặt hàng. */
    private static String shorten(String name) {
        return name == null || name.length() <= 255 ? name : name.substring(0, 254) + "…";
    }
}
