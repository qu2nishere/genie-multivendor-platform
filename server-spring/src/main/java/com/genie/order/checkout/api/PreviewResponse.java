package com.genie.order.checkout.api;

import com.genie.auth.address.application.AddressSnapshot;
import com.genie.order.checkout.application.CheckoutDiscountPolicy;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.AppliedVoucher;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.Discounts;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.LineAllocation;
import com.genie.order.checkout.application.CheckoutPricer;
import com.genie.order.checkout.application.CheckoutPricer.Priced;
import com.genie.order.checkout.application.CheckoutPricer.PricedItem;
import com.genie.order.checkout.application.CheckoutPricer.PricedShop;
import com.genie.order.checkout.application.PaymentMethodPolicy;
import com.genie.vendor.shop.application.ShopFacade.ShopMiniView;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Phản hồi {@code POST /me/checkout/preview} (API_SPEC 6.8; plan C2 O06.04, plan C6 D2–D9, D16). Không có cổng giảm
 * giá thật → {@code vouchers_applied} / {@code best_selection} / {@code coins} = {@code null}.
 */
public record PreviewResponse(Address address, List<Shop> shops, VouchersApplied vouchersApplied,
                              BestSelection bestSelection, Coins coins, List<Warning> warnings, boolean capped,
                              Summary summary, List<PaymentMethodPolicy.Option> paymentMethods) {

    /** {@code $Address} rút gọn từ ảnh chụp sổ địa chỉ (địa giới 2 cấp). */
    public record Address(long id, String recipientName, String phoneNumber, Region province, Ward ward,
                          String addressLine, String deliveryNote, String fullAddress) {
    }

    public record Region(int id, String name) {
    }

    public record Ward(String code, String name) {
    }

    /** Ưu đãi Flash Sale của dòng: 1 đơn vị giá {@code flash_price}. */
    public record FlashSale(long flashPrice, int quantity, int remaining, OffsetDateTime endsAt) {
    }

    public record Item(long cartItemId, long variantId, String productName, String imageUrl, String variantName,
                       long unitPrice, int quantity, long lineTotal, long shopDiscount, long platformDiscount,
                       long coinDiscount, FlashSale flashSale, boolean isAvailable, String unavailableReason) {
    }

    public record VoucherRef(long id, String code, long discount) {
    }

    public record CarrierOption(String carrier, long fee, long baseFee, int estimatedDays, boolean isEstimated,
                                boolean isSelected) {
    }

    public record Shop(ShopMiniView shop, List<Item> items, long subtotal, Long shippingFee, Long baseShippingFee,
                       Long freeShipThreshold, boolean isFreeShippingByShop, boolean isEstimatedFee,
                       String selectedCarrier, List<CarrierOption> carriers,
                       VoucherRef shopVoucher, long shopDiscount, long freeshipDiscount, long platformDiscount,
                       long coinDiscount, long total) {
    }

    public record VouchersApplied(VoucherRef platform, VoucherRef freeship) {
    }

    public record ShopVoucherChoice(long shopId, long voucherId) {
    }

    public record Selection(Long platformVoucherId, Long freeshipVoucherId, List<ShopVoucherChoice> shopVouchers) {
    }

    public record BestSelection(boolean isCurrentBest, long extraSaving, Selection vouchers) {
    }

    public record Coins(int balance, long maxUsable, long applied) {
    }

    public record Warning(long voucherId, String code, String reason, String message) {
    }

    public record Summary(long subtotal, long shippingTotal, long platformDiscount, long freeshipDiscount,
                          long shopDiscount, long coinDiscount, long grandTotal, int orderCount, int itemCount) {
    }

    static PreviewResponse of(Priced p, List<PaymentMethodPolicy.Option> methods) {
        Discounts d = p.discounts();
        List<Shop> shops = p.shops().stream().map(s -> shop(s, d)).toList();
        CheckoutPricer.Summary s = p.summary();
        VouchersApplied applied = d.platform() == null && d.freeship() == null ? null
                : new VouchersApplied(ref(d.platform()), ref(d.freeship()));
        BestSelection best = d.best() == null ? null
                : new BestSelection(d.best().isCurrentBest(), d.best().extraSaving(), selection(d.best().vouchers()));
        Coins coins = d.coins() == null ? null
                : new Coins(d.coins().balance(), d.coins().maxUsable(), d.coins().applied());
        List<Warning> warnings = d.warnings().stream()
                .map(w -> new Warning(w.voucherId(), w.code(), w.reason(), w.message())).toList();
        return new PreviewResponse(address(p.address()), shops, applied, best, coins, warnings, d.capped(),
                new Summary(s.subtotal(), s.shippingTotal(), s.platformDiscount(), s.freeshipDiscount(),
                        s.shopDiscount(), s.coinDiscount(), s.grandTotal(), s.orderCount(), s.itemCount()),
                methods);
    }

    static Address address(AddressSnapshot a) {
        if (a == null) {
            return null;
        }
        return new Address(a.addressId(), a.recipientName(), a.phoneNumber(), new Region(a.provinceId(), a.province()),
                new Ward(a.wardCode(), a.ward()), a.addressLine(), a.deliveryNote(), a.fullAddress());
    }

    private static VoucherRef ref(AppliedVoucher v) {
        return v == null ? null : new VoucherRef(v.id(), v.code(), v.discount());
    }

    private static Selection selection(CheckoutDiscountPolicy.Selection s) {
        return s == null ? null : new Selection(s.platformVoucherId(), s.freeshipVoucherId(),
                s.shopVouchers().stream().map(v -> new ShopVoucherChoice(v.shopId(), v.voucherId())).toList());
    }

    private static Shop shop(PricedShop s, Discounts d) {
        List<Item> items = s.items().stream().map(i -> item(i, d.forLine(i.cartItemId()))).toList();
        List<CarrierOption> carriers = s.carriers() == null ? List.of()
                : s.carriers().stream()
                        .map(c -> new CarrierOption(c.carrier(), c.customerFee(), c.carrierFee(), c.estimatedDays(),
                                c.estimated(), c.selected()))
                        .toList();
        return new Shop(CheckoutPricer.mini(s), items, s.subtotal(), s.shippingFee(), s.baseShippingFee(),
                s.freeShipThreshold(), s.freeByShop(), s.estimatedFee(), s.selectedCarrier(), carriers,
                ref(s.shopVoucher()), s.shopDiscount(), s.freeshipDiscount(), s.platformDiscount(), s.coinDiscount(),
                s.total());
    }

    private static Item item(PricedItem i, LineAllocation a) {
        FlashSale flash = i.flashUnits() == 0 ? null
                : new FlashSale(i.flash().price(), i.flashUnits(), i.flash().remaining(), i.flash().endsAt());
        return new Item(i.cartItemId(), i.variantId(), i.productName(), i.imageUrl(), i.variantName(), i.unitPrice(),
                i.quantity(), i.lineTotal(), a.shopDiscount(), a.platformDiscount(), a.coinDiscount(), flash,
                i.isAvailable(), i.unavailableReason());
    }
}
