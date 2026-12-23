import { describe, expect, it } from 'vitest';
import type { OrderDetailDto } from './order.dto';
import { toConfirmResult, toOrderDetail, toOrderSummary } from './order.mapper';

// DTO 7.1 / 7.2 / 7.4 sau C5 (plan 2026-11-30 mục 4.2): mốc của đơn, người hủy, kết quả "Đã nhận hàng".
const base: OrderDetailDto = {
  id: 41,
  code: 'TR-20261130-000041',
  checkout_session_id: 9,
  status: 'DELIVERED',
  payment_method: 'COD',
  shop: { id: 7, name: 'TechZone', is_mall: true },
  items: [
    {
      id: 1,
      product_id: 2,
      variant_id: 3,
      product_slug: 'tai-nghe',
      product_name: 'Tai nghe',
      image_url: 'https://x/y.jpg',
      variant_name: 'Đen',
      quantity: 2,
      unit_price: 150000,
      paid_unit_price: 140000,
    },
  ],
  subtotal: 300000,
  shipping_fee: 30000,
  discount_total: 20000,
  grand_total: 310000,
  payment_expires_at: null,
  delivered_at: '2026-11-29T10:00:00+07:00',
  is_reviewed: false,
  allowed_actions: ['REQUEST_RETURN', 'TRACK', 'CHAT'],
  placed_at: '2026-11-27T09:00:00+07:00',
  money: {
    subtotal: 300000,
    shipping_fee: 30000,
    discount_total: 20000,
    shop_discount: 12000,
    platform_discount: 5000,
    freeship_discount: 2000,
    coin_discount: 1000,
    grand_total: 310000,
  },
  shipping_address: { recipient_name: 'Mai', phone_number: '0901', full_address: 'Q.1' },
  shipment: null,
  escrow_release_at: null,
  return_window_closed: false,
  refund_request: null,
  cancel_reason: null,
  note: null,
};

describe('order.mapper', () => {
  it('chi tiết đơn mang mốc của đơn, xác nhận của khách và người hủy', () => {
    const d = toOrderDetail({
      ...base,
      customer_confirmed_at: '2026-11-29T12:00:00+07:00',
      milestones: [
        {
          status: 'DELIVERED',
          source: 'ORDER',
          description: null,
          location: null,
          occurred_at: '2026-11-29T10:00:00+07:00',
        },
      ],
      cancelled_by: null,
    });
    expect(d.customerConfirmedAt).toBe('2026-11-29T12:00:00+07:00');
    expect(d.milestones).toEqual([
      {
        status: 'DELIVERED',
        source: 'ORDER',
        description: null,
        location: null,
        occurredAt: '2026-11-29T10:00:00+07:00',
      },
    ]);
    expect(d.items[0].paidUnitPrice).toBe(140000);
    expect(d.shop.authentic).toBe(true);
  });

  it('trường mới thiếu (bản mock cũ) → giá trị rỗng an toàn', () => {
    const d = toOrderDetail(base);
    expect(d.milestones).toEqual([]);
    expect(d.cancelledBy).toBeNull();
    expect(d.completedAt).toBeNull();
    expect(toOrderSummary(base).customerConfirmedAt).toBeNull();
  });

  it('sự kiện hãng không ghi source → CARRIER', () => {
    const d = toOrderDetail({
      ...base,
      shipment: {
        carrier: 'GHN',
        tracking_code: 'GHN1',
        estimated_delivery_at: null,
        delivered_at: null,
        events: [
          { status: 'PICKED_UP', description: 'Đã lấy hàng', location: null, occurred_at: 'x' },
        ],
      },
    });
    expect(d.shipment?.events[0].source).toBe('CARRIER');
  });

  it('kết quả đã nhận hàng: hoàn tất + giải ngân / COD chờ đối soát', () => {
    expect(
      toConfirmResult({
        status: 'COMPLETED',
        completed_at: '2026-11-30T09:00:00+07:00',
        escrow_released: true,
      }),
    ).toEqual({
      status: 'COMPLETED',
      completedAt: '2026-11-30T09:00:00+07:00',
      escrowReleased: true,
      message: null,
    });
    expect(
      toConfirmResult({
        status: 'DELIVERED',
        completed_at: null,
        escrow_released: false,
        message: 'COD_AWAITING_REMITTANCE',
      }).message,
    ).toBe('COD_AWAITING_REMITTANCE');
  });
});
