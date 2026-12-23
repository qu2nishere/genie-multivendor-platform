package com.genie.order.checkout.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Cổng giảm giá của checkout — voucher Shop / Sàn / Freeship và Điểm Genie (API 6.8; plan C2 D2, plan C6 D1–D3, D9).
 * Bản mặc định ({@link CheckoutPorts}) trả {@link Discounts#NONE}; module {@code promotion} cài bản thật
 * (UC-PRO-04, UC-PRO-10). Cùng một cổng dùng cho xem trước (6.8) và đặt hàng (6.10) qua {@link CheckoutPricer};
 * {@link #commit} chạy trong transaction đặt hàng để trừ lượt voucher / Điểm (N3). {@code order} KHÔNG import
 * {@code promotion} — mọi kiểu trao đổi khai ở đây.
 */
public interface CheckoutDiscountPolicy {

    /** Một dòng hàng mua được: {@code amount} = thành tiền dòng (đã tính giá Flash Sale nếu có). */
    record LineAmount(long cartItemId, long variantId, long productId, Long categoryId, long amount) {
    }

    /**
     * Tiền hàng của một shop trước giảm giá. {@code shopId} = {@code vendor_profiles.id} (khớp {@code shop_vouchers});
     * {@code freeByShop} = shop tự miễn trọn phí ship.
     */
    record ShopAmount(long vendorUserId, long shopId, long subtotal, long shippingFee, boolean freeByShop,
                      List<LineAmount> lines) {

        /** Giữ chữ ký cũ của C2 (không có dòng — mọi voucher có phạm vi đều không áp được). */
        public ShopAmount(long vendorUserId, long subtotal, long shippingFee) {
            this(vendorUserId, 0, subtotal, shippingFee, false, List.of());
        }
    }

    /**
     * Lựa chọn voucher của khách (API 6.8 {@code vouchers}). {@code auto = true} khi client không gửi {@code vouchers}
     * → server tự chọn bộ giảm nhiều nhất (plan C6 D2, D6). {@code coinLimit} = số Điểm tối đa khách muốn dùng
     * ({@code null} = dùng hết mức cho phép) — để đủ mức tối thiểu của phương thức thanh toán.
     */
    record Selection(Long platformVoucherId, Long freeshipVoucherId, List<ShopVoucher> shopVouchers, boolean useCoins,
                     boolean auto, Long coinLimit) {

        public static final Selection EMPTY = new Selection(null, null, List.of(), false, false);

        public Selection(Long platformVoucherId, Long freeshipVoucherId, List<ShopVoucher> shopVouchers,
                         boolean useCoins) {
            this(platformVoucherId, freeshipVoucherId, shopVouchers, useCoins, false, null);
        }

        public Selection(Long platformVoucherId, Long freeshipVoucherId, List<ShopVoucher> shopVouchers,
                         boolean useCoins, boolean auto) {
            this(platformVoucherId, freeshipVoucherId, shopVouchers, useCoins, auto, null);
        }

        public Selection {
            shopVouchers = shopVouchers == null ? List.of() : List.copyOf(shopVouchers);
        }
    }

    record ShopVoucher(long shopId, long voucherId) {
    }

    /** Một mã đã áp. {@code type} ∈ SHOP / PLATFORM / FREESHIP; {@code fundedBy} ∈ PLATFORM / VENDOR. */
    record AppliedVoucher(long id, String code, String type, String fundedBy, long discount) {
    }

    /** Phần giảm phân bổ xuống một dòng (theo {@code cartItemId}) — ghi vào {@code order_items} (plan C6 D3). */
    record LineAllocation(long cartItemId, long shopDiscount, long platformDiscount, long coinDiscount) {

        public long total() {
            return shopDiscount + platformDiscount + coinDiscount;
        }
    }

    /** Ví Điểm ở 6.8: số dư, tối đa dùng được cho đơn này, số đang áp. */
    record CoinInfo(int balance, long maxUsable, long applied) {
    }

    /** Gợi ý bộ mã tốt nhất ở 6.8. */
    record BestSelection(boolean isCurrentBest, long extraSaving, Selection vouchers) {
    }

    /** Voucher khách chọn nhưng không áp được (6.8 {@code warnings}). */
    record Warning(long voucherId, String code, String reason, String message) {
    }

    /**
     * Khoản giảm. {@code shops} theo shop (cùng thứ tự đầu vào), {@code lines} phân bổ theo dòng, {@code coinDiscount} =
     * tổng Điểm dùng. {@code applied = false} → mọi khối voucher / Điểm ở API = {@code null}.
     */
    record Discounts(boolean applied, List<ShopDiscount> shops, long coinDiscount, List<LineAllocation> lines,
                     AppliedVoucher platform, AppliedVoucher freeship, BestSelection best, CoinInfo coins,
                     List<Warning> warnings, boolean capped) {

        public static final Discounts NONE = new Discounts(false, List.of(), 0);

        public Discounts(boolean applied, List<ShopDiscount> shops, long coinDiscount) {
            this(applied, shops, coinDiscount, List.of(), null, null, null, null, List.of(), false);
        }

        public Discounts {
            shops = shops == null ? List.of() : List.copyOf(shops);
            lines = lines == null ? List.of() : List.copyOf(lines);
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
        }

        public ShopDiscount forShop(long vendorUserId) {
            return shops.stream().filter(s -> s.vendorUserId() == vendorUserId).findFirst()
                    .orElse(new ShopDiscount(vendorUserId, 0, 0, 0));
        }

        public LineAllocation forLine(long cartItemId) {
            return lines.stream().filter(l -> l.cartItemId() == cartItemId).findFirst()
                    .orElse(new LineAllocation(cartItemId, 0, 0, 0));
        }

        /** Mọi mã đã áp (shop + sàn + freeship). */
        public List<AppliedVoucher> allVouchers() {
            List<AppliedVoucher> out = new ArrayList<>();
            shops.stream().map(ShopDiscount::shopVoucher).filter(Objects::nonNull).forEach(out::add);
            if (platform != null) {
                out.add(platform);
            }
            if (freeship != null) {
                out.add(freeship);
            }
            return out;
        }
    }

    /**
     * Khoản giảm của một shop. {@code shopDiscount} do shop chịu (trừ vào tiền shop nhận);
     * {@code platformDiscount} (phần của voucher sàn) / {@code freeshipDiscount} (phần của mã freeship sàn) do sàn chịu
     * 100%; {@code coinDiscount} = phần Điểm của đơn con này.
     */
    record ShopDiscount(long vendorUserId, long shopDiscount, long platformDiscount, long freeshipDiscount,
                        long coinDiscount, AppliedVoucher shopVoucher) {

        public ShopDiscount(long vendorUserId, long shopDiscount, long platformDiscount, long freeshipDiscount) {
            this(vendorUserId, shopDiscount, platformDiscount, freeshipDiscount, 0, null);
        }

        public long voucherTotal() {
            return shopDiscount + platformDiscount + freeshipDiscount;
        }
    }

    /** Một đơn con vừa tạo trong phiên. */
    record PlacedOrder(long orderId, long vendorUserId) {
    }

    /** Lệnh ghi khi đặt hàng: trừ lượt voucher, ghi lượt dùng, trừ Điểm cho đúng {@code discounts} vừa tính. */
    record CommitRequest(long sessionId, long userId, Discounts discounts, List<PlacedOrder> orders) {
    }

    Discounts apply(long userId, List<ShopAmount> shops, Selection selection);

    /**
     * Gọi TRONG transaction {@code CheckoutService.place}, sau khi tạo đơn. Mã vừa hết lượt / ngân sách → ném lỗi
     * {@code 422 GNE-VCH-4221} {@code details.voucher_id} (rollback cả phiên). Bản mặc định không làm gì.
     */
    default void commit(CommitRequest request) {
    }
}
