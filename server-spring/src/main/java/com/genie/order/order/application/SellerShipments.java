// Shop báo giá hãng, bàn giao, in phiếu (UC-LOG-15, UC-LOG-02; plan C4 D6, D8, D9, N4; plan sửa C4 S01.03, S02.04)
package com.genie.order.order.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.domain.PaymentMethod;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.idempotency.IdempotencyStore;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.shipping.carrier.application.CarrierGateway.Item;
import com.genie.shipping.carrier.application.CarrierGateway.Parcel;
import com.genie.shipping.carrier.application.CarrierGateway.Quote;
import com.genie.shipping.carrier.application.CarrierGateway.Waybill;
import com.genie.shipping.shipment.application.ShipmentFacade;
import com.genie.shipping.shipment.application.WaybillPdfRenderer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Bàn giao (D8) theo 3 bước, gọi hãng <b>ngoài</b> transaction (N4):
 * <ol>
 *   <li>transaction ngắn: khóa đơn, kiểm {@code PREPARING}, đặt "đang bàn giao" ({@code shipment_claim_until}, 2 phút —
 *       shop không từ chối được trong lúc này), dựng kiện hàng;</li>
 *   <li>gọi hãng — lỗi → gỡ claim, {@code 502}; hãng dùng mã đơn làm {@code client_order_code} nên gọi lại không tạo vận đơn
 *       thứ hai;</li>
 *   <li>transaction ngắn: ghi vận đơn + {@code READY_FOR_PICKUP}. Lỗi ở bước này sau khi hãng đã tạo vận đơn → log ERROR kèm
 *       mã để Staff hủy tay trên trang hãng (plan C4 mục 9).</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SellerShipments {

    private static final Duration CLAIM = Duration.ofMinutes(2);
    /** Thiếu thông số sản phẩm → mặc định (D8): 500 g, 20×15×10 cm. */
    private static final int DEFAULT_GRAMS = 500;
    private static final int DEFAULT_LENGTH = 20;
    private static final int DEFAULT_WIDTH = 15;
    private static final int DEFAULT_HEIGHT = 10;

    private final SellerOrderQuery query;
    private final WaybillPdfRenderer pdf;
    private final OrderRepository orders;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ShipmentFacade shipments;
    private final OrderLifecycleService lifecycle;
    private final OrderEscrowGateway escrow;
    private final TransactionTemplate tx;
    private final IdempotencyStore keys;
    private final Clock clock;

    /** Báo giá các hãng shop bật (D6) — chỉ khi đơn đang {@code PREPARING}. */
    public List<Quote> quotes(long vendorId, long orderId) {
        Parcel parcel = tx.execute(status -> parcel(owned(vendorId, orderId)));
        return shipments.quotes(parcel);
    }

    /**
     * 🔁 Tạo vận đơn. Cùng {@code Idempotency-Key} đã xong → trả vận đơn cũ; đã có vận đơn → {@code 409 GNE-LOG-4091};
     * hãng lỗi → {@code 502 GNE-LOG-5021} (đơn giữ {@code PREPARING}).
     */
    public Waybill create(long vendorId, long orderId, String carrier, String key, ClientInfo client) {
        String scope = "shipment-" + orderId;
        if (keys.begin(scope, vendorId, key).isPresent()) {
            return shipments.outbound(orderId).orElseThrow(OrderLifecycleService::invalidStep);
        }
        try {
            OffsetDateTime lease = OffsetDateTime.now(clock).plus(CLAIM);
            ClaimedParcel claimed = tx.execute(status -> claim(owned(vendorId, orderId), lease));
            Waybill bill;
            try {
                // Luôn ưu tiên đúng đơn vị vận chuyển khách hàng đã chọn lúc thanh toán; đơn cũ (NULL) mới dùng router
                if (claimed.buyerCarrier() != null && !claimed.buyerCarrier().isBlank()) {
                    bill = shipments.createForBuyerCarrier(claimed.parcel(), claimed.buyerCarrier());
                } else {
                    bill = shipments.create(claimed.parcel(), carrier);
                }
            } catch (RuntimeException e) {
                jdbc.update("UPDATE orders SET shipment_claim_until = NULL WHERE id = ? AND shipment_claim_until = ?",
                        orderId, lease);
                throw e;
            }
            record(vendorId, orderId, bill, client);
            keys.complete(scope, vendorId, key, bill.trackingCode());
            return bill;
        } catch (RuntimeException e) {
            keys.abort(scope, vendorId, key);
            throw e;
        }
    }

    private record ClaimedParcel(Parcel parcel, String buyerCarrier) {
    }

    private ClaimedParcel claim(Order order, OffsetDateTime lease) {
        if (order.getStatus() != OrderStatus.PREPARING) {
            throw order.getGhnOrderCode() != null ? new BusinessException(ErrorCode.SHIPMENT_EXISTS)
                    : OrderLifecycleService.invalidStep();
        }
        if (order.getShipmentClaimUntil() != null && order.getShipmentClaimUntil().isAfter(OffsetDateTime.now(clock))) {
            throw new BusinessException(ErrorCode.SHIPMENT_EXISTS, "Đơn hàng đang được bàn giao, vui lòng chờ.");
        }
        order.setShipmentClaimUntil(lease);
        return new ClaimedParcel(parcel(order), order.getShippingCarrier());
    }

    private void record(long vendorId, long orderId, Waybill bill, ClientInfo client) {
        try {
            tx.executeWithoutResult(status -> {
                Order order = owned(vendorId, orderId);
                if (order.getStatus() != OrderStatus.PREPARING) {
                    throw new BusinessException(ErrorCode.ORDER_CANNOT_CANCEL,
                            "Đơn hàng đã đổi trạng thái trong lúc tạo vận đơn.");
                }
                boolean redelivery = shipments.hasReturnedOutbound(orderId);
                shipments.recordOutbound(orderId, bill);
                if (redelivery) {
                    escrow.chargeShopShipping(orderId, bill.fee());   // giao lại hàng hoàn về: shop chịu phí (plan 2026-12-18)
                }
                lifecycle.handedOver(order, bill.trackingCode(), client);
            });
        } catch (RuntimeException e) {
            log.error("Hãng {} đã tạo vận đơn {} cho đơn {} nhưng không ghi được — cần hủy tay trên trang hãng: {}",
                    bill.carrier(), bill.trackingCode(), orderId, e.toString());
            throw e;
        }
    }

    /** Phiếu PDF A6 (D9): người gửi, người nhận (SĐT che giữa), mã đơn, hàng (không giá), tiền thu hộ. */
    public byte[] label(long vendorId, long orderId) {
        JsonNode detail = query.detail(vendorId, orderId);   // 404 nếu không phải đơn của shop
        Waybill shipment = shipments.outbound(orderId).orElseThrow(() ->
                new BusinessException(ErrorCode.ORDER_CANNOT_CANCEL, "Đơn hàng chưa có vận đơn."));
        JsonNode address = detail.path("shipping_address");
        List<String> lines = new ArrayList<>();
        lines.add("Đơn hàng " + detail.path("code").asText() + " · " + shipment.carrier());
        jdbc.query("""
                SELECT shop_name, pickup_phone, pickup_address_line, pickup_ward, pickup_province
                FROM vendor_profiles WHERE user_id = ?
                """, rs -> {
            lines.add("Người gửi: " + rs.getString(1) + " " + Objects.toString(rs.getString(2), ""));
            lines.add(String.join(", ", Stream.of(rs.getString(3), rs.getString(4), rs.getString(5))
                    .filter(Objects::nonNull).toList()));
        }, vendorId);
        lines.add("Người nhận: " + address.path("recipient_name").asText());
        lines.add(maskPhone(address.path("phone_number").asText()));
        lines.add(address.path("full_address").asText());
        for (JsonNode item : detail.path("items")) {
            lines.add(item.path("quantity").asText() + " × " + item.path("product_name").asText());
            String variant = item.path("variant_name").asText("");
            String sku = item.path("sku").asText("");
            String detailLine = Stream.of(variant, sku.isEmpty() || sku.equals(variant) ? "" : "SKU " + sku)
                    .filter(s -> !s.isBlank()).collect(Collectors.joining(" · "));
            if (!detailLine.isEmpty()) {
                lines.add("    " + detailLine);   // dòng phụ để người đóng gói lấy đúng biến thể
            }
        }
        if ("COD".equals(detail.path("payment_method").asText())) {
            lines.add("Thu hộ: " + detail.path("grand_total").asLong() + " ₫");
        }
        return pdf.render(shipment.trackingCode(), lines);
    }

    static String maskPhone(String phone) {
        return phone.length() > 6 ? phone.substring(0, 3) + "****" + phone.substring(phone.length() - 3) : "***";
    }

    private Order owned(long vendorId, long orderId) {
        return orders.lockForVendor(orderId, vendorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    /** Dựng kiện hàng từ đơn (đã khóa, đang {@code PREPARING}) + kho shop + kích thước sản phẩm. */
    private Parcel parcel(Order order) {
        if (order.getStatus() != OrderStatus.PREPARING) {
            throw OrderLifecycleService.invalidStep();
        }
        return buildParcel(order);
    }

    /**
     * Kiện hàng chiều về của một yêu cầu trả hàng (plan C8 D7): cùng địa chỉ / kho / kích thước với chiều đi, không thu hộ
     * ({@code cod = 0}). Adapter của hãng tự đảo người gửi / người nhận khi tạo vận đơn {@code RETURN} (TLCN: chế độ stub).
     */
    public Parcel returnParcel(long orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        Parcel p = buildParcel(order);
        return new Parcel(p.orderId(), p.vendorId(), p.code(), p.shopId(), p.origin(), p.destination(), p.address(),
                p.weight(), p.length(), p.width(), p.height(), 0, 0, p.goodsValue(), p.items(), p.from(), p.to());
    }

    private Parcel buildParcel(Order order) {
        Map<String, Object> shop = jdbc.queryForMap(
                "SELECT ghn_shop_id, pickup_province_id FROM vendor_profiles WHERE user_id = ?", order.getVendorId());
        List<Item> items = new ArrayList<>();
        int[] size = {0, 0, 0, 0};   // gram, dài (max), rộng (max), cao (cộng dồn)
        jdbc.query("""
                SELECT i.product_name_snapshot, i.quantity, p.weight, p.length, p.width, p.height,
                       i.variant_name_snapshot, coalesce(i.sku_snapshot, '')
                FROM order_items i
                JOIN product_variants pv ON pv.id = i.product_variant_id
                JOIN products p ON p.id = pv.product_id
                WHERE i.order_id = ? ORDER BY i.id
                """, rs -> {
            int qty = rs.getInt(2);
            String variant = rs.getString(7);
            items.add(new Item(variant == null ? rs.getString(1) : rs.getString(1) + " (" + variant + ")", rs.getString(8), qty));
            size[0] += qty * positive(rs.getDouble(3), DEFAULT_GRAMS);
            size[1] = Math.max(size[1], positive(rs.getDouble(4), DEFAULT_LENGTH));
            size[2] = Math.max(size[2], positive(rs.getDouble(5), DEFAULT_WIDTH));
            size[3] += qty * positive(rs.getDouble(6), DEFAULT_HEIGHT);
        }, order.getId());
        JsonNode address = readAddress(order.getShippingAddressSnapshotJson());
        return new Parcel(order.getId(), order.getVendorId(), order.getOrderCode(), toInt(shop.get("ghn_shop_id")),
                toInt(shop.get("pickup_province_id")), address.path("province_id").asInt(), address,
                size[0], size[1], size[2], size[3],
                order.getPaymentMethod() == PaymentMethod.COD ? money(order.getGrandTotal()) : 0,
                money(order.getShippingFee()), money(order.getSubTotal()), items, null, null);   // TLCN chưa lưu tọa độ → Genie Express bị bỏ qua (D5)
    }

    private JsonNode readAddress(String snapshot) {
        try {
            return json.readTree(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Snapshot địa chỉ hỏng", e);
        }
    }

    private static Integer toInt(Object value) {
        return value instanceof Number n ? n.intValue() : null;
    }

    private static long money(BigDecimal value) {
        return value == null ? 0 : value.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static int positive(double value, int fallback) {
        return value > 0 ? (int) Math.ceil(value) : fallback;
    }
}
