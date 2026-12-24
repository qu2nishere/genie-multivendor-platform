import { describe, expect, it } from 'vitest';
import {
  allowedActions,
  cancelNoteKey,
  countByGroup,
  groupOrders,
  statusGroupOf,
  statusTone,
  stepOf,
  stepOverride,
  sumOrders,
  timelineOf,
} from './order.rules';
import type { OrderStatus, OrderSummary } from './order.types';

const o = (over: Partial<OrderSummary> = {}): OrderSummary => ({
  id: 1,
  code: 'TR-20260608-000001',
  sessionId: null,
  status: 'DELIVERING',
  paymentMethod: 'VNPAY',
  shop: { id: 1, name: 'TechZone', authentic: true },
  items: [],
  subtotal: 100,
  shippingFee: 10,
  discountTotal: 5,
  grandTotal: 105,
  paymentExpiresAt: null,
  deliveredAt: null,
  reviewed: false,
  actions: [],
  ...over,
});

describe('order.rules', () => {
  it('ánh xạ tab theo 16.3', () => {
    expect(statusGroupOf(o({ status: 'PENDING_PAYMENT' }))).toBe('TO_PAY');
    expect(statusGroupOf(o({ status: 'PREPARING' }))).toBe('SHIPPING');
    expect(statusGroupOf(o({ status: 'DELIVERED' }))).toBe('TO_RECEIVE');
    expect(
      statusGroupOf(o({ status: 'PAID', paymentMethod: 'COD', deliveredAt: '2026-06-01' })),
    ).toBe('TO_RECEIVE');
    expect(statusGroupOf(o({ status: 'PAID' }))).toBe('SHIPPING');
    expect(statusGroupOf(o({ status: 'REFUNDED' }))).toBe('RETURN');
    expect(statusGroupOf(o({ status: 'AUTO_CANCELLED' }))).toBe('CANCELLED');
    const c = countByGroup([o(), o({ status: 'COMPLETED' }), o({ status: 'CANCELLED' })]);
    expect(c).toMatchObject({ SHIPPING: 1, COMPLETED: 1, CANCELLED: 1, TO_PAY: 0 });
  });

  it('bước tiến trình và tông màu', () => {
    expect(stepOf('PENDING_PAYMENT')).toBe(0);
    expect(stepOf('DELIVERING')).toBe(4);
    expect(stepOf('COMPLETED')).toBe(6);
    expect(stepOf('RETURN_REQUESTED')).toBe(5);
    expect(stepOf('RETURNED_TO_VENDOR', null)).toBe(4);
    expect(stepOf('RETURNED_TO_VENDOR', '2026-12-18T12:00:00+07:00')).toBe(5);
    expect(statusTone('PREPARING')).toBe('PENDING');
    expect(statusTone('REFUNDED')).toBe('PENDING');
    expect(statusTone('DELIVERING')).toBe('SHIPPED');
    expect(statusTone('AUTO_CANCELLED')).toBe('CANCELLED');
  });

  it('ghi đè hiển thị bước hiện tại khi thất bại / hoàn hàng / thất lạc / hủy', () => {
    expect(stepOverride({ status: 'DELIVERING' })).toBeNull();
    expect(stepOverride({ status: 'DELIVERED' })).toBeNull();
    expect(stepOverride({ status: 'DELIVERY_FAILED' })).toEqual({
      tone: 'error',
      icon: 'triangle-alert',
      labelKey: 'orders.status.DELIVERY_FAILED',
    });
    expect(stepOverride({ status: 'RETURNING' })).toEqual({
      tone: 'warning',
      icon: 'undo-2',
      labelKey: 'orders.status.RETURNING',
    });
    expect(stepOverride({ status: 'RETURNED_AWAITING_ACTION' })).toEqual({
      tone: 'warning',
      icon: 'undo-2',
      labelKey: 'orders.status.RETURNED_AWAITING_ACTION',
    });
    expect(stepOverride({ status: 'CANCELLED_BY_VENDOR' })).toEqual({
      tone: 'muted',
      icon: 'ban',
      labelKey: 'orders.status.CANCELLED_BY_VENDOR',
    });
    expect(
      stepOverride({
        status: 'DELIVERING',
        shipment: { events: [{ status: 'lost' }, { status: 'picked' }] },
      }),
    ).toEqual({
      tone: 'error',
      icon: 'triangle-alert',
      labelKey: 'orders.timeline.lost',
    });
  });

  it('nút hợp lệ theo trạng thái', () => {
    const a = (over: Partial<Parameters<typeof allowedActions>[0]>) =>
      allowedActions({
        status: 'PAID',
        paymentMethod: 'VNPAY',
        deliveredAt: null,
        reviewed: false,
        ...over,
      });
    expect(a({ status: 'PENDING_PAYMENT' })).toEqual(['PAY', 'CANCEL']);
    expect(a({ status: 'PENDING_PAYMENT', paymentMethod: 'COD' })).toEqual([
      'TRACK',
      'CHAT',
      'CANCEL',
    ]);
    expect(a({ status: 'PREPARING' })).toContain('CANCEL');
    expect(a({ status: 'READY_FOR_PICKUP' })).not.toContain('CANCEL');
    expect(a({ status: 'DELIVERED' })).toEqual([
      'CONFIRM_RECEIPT',
      'REQUEST_RETURN',
      'TRACK',
      'CHAT',
    ]);
    expect(a({ status: 'DELIVERED', returnWindowClosed: true })).not.toContain('REQUEST_RETURN');
    expect(a({ status: 'COMPLETED' })).toEqual(['REVIEW', 'BUY_AGAIN', 'CHAT']);
    expect(a({ status: 'COMPLETED', reviewed: true })).toEqual(['BUY_AGAIN', 'CHAT']);
    expect(a({ status: 'RETURN_REQUESTED' })).toEqual(['VIEW_RETURN', 'CHAT']);
    expect(a({ status: 'CANCELLED' })).toEqual(['BUY_AGAIN', 'CHAT']);
  });

  it('nút hợp lệ khớp bảng OrderActions của server (plan C5 mục 3.2)', () => {
    const a = (over: Partial<Parameters<typeof allowedActions>[0]>) =>
      allowedActions({
        status: 'PAID',
        paymentMethod: 'VNPAY',
        deliveredAt: null,
        reviewed: false,
        ...over,
      });
    // đã có vận đơn → hết hủy
    expect(a({ status: 'PREPARING', hasShipment: true })).toEqual(['TRACK', 'CHAT']);
    expect(a({ status: 'PENDING_PAYMENT', paymentMethod: 'COD', hasShipment: true })).toEqual([
      'TRACK',
      'CHAT',
    ]);
    // COD đã xác nhận, chờ đối soát
    expect(
      a({
        status: 'DELIVERED',
        paymentMethod: 'COD',
        deliveredAt: '2026-06-01T10:00:00+07:00',
        customerConfirmedAt: '2026-06-01T12:00:00+07:00',
      }),
    ).toEqual(['REVIEW', 'REQUEST_RETURN', 'TRACK', 'CHAT']);
    // đã đánh giá, hoặc đang trả hàng → không còn nút đánh giá
    const confirmed = {
      status: 'DELIVERED',
      paymentMethod: 'COD',
      deliveredAt: '2026-06-01T10:00:00+07:00',
      customerConfirmedAt: '2026-06-01T12:00:00+07:00',
    } as const;
    expect(a({ ...confirmed, reviewed: true })).toEqual(['REQUEST_RETURN', 'TRACK', 'CHAT']);
    expect(a({ ...confirmed, openRefund: true })).not.toContain('REVIEW');
    expect(a({ ...confirmed, returnWindowClosed: true })).toEqual(['REVIEW', 'TRACK', 'CHAT']);
    // COD đã đối soát (PAID + đã giao)
    expect(
      a({ status: 'PAID', paymentMethod: 'COD', deliveredAt: '2026-06-01T10:00:00+07:00' }),
    ).toEqual(['CONFIRM_RECEIPT', 'REQUEST_RETURN', 'TRACK', 'CHAT']);
    // có yêu cầu trả hàng đang mở
    expect(a({ status: 'DELIVERED', openRefund: true })).toEqual(['VIEW_RETURN', 'TRACK', 'CHAT']);
    expect(a({ status: 'RETURNING', hasRefund: false })).toEqual(['TRACK', 'CHAT']);
    // hàng hoàn về shop, chờ shop giao lại (plan 2026-12-18)
    expect(a({ status: 'RETURNED_AWAITING_ACTION', hasShipment: true })).toEqual([
      'REFUND_RETURNED',
      'TRACK',
      'CHAT',
    ]);
    expect(stepOf('RETURNED_AWAITING_ACTION', null)).toBe(4);
  });

  it('dòng hành trình: vận đơn (đã trộn) hoặc mốc của đơn, mới nhất trước', () => {
    const ev = (status: string, at: string, source: 'ORDER' | 'CARRIER' = 'ORDER') => ({
      status,
      source,
      description: null,
      location: null,
      occurredAt: at,
    });
    const milestones = [
      ev('PLACED', '2026-06-01T08:00:00+07:00'),
      ev('PAID', '2026-06-01T09:00:00+07:00'),
    ];
    expect(timelineOf({ shipment: null, milestones }).map((e) => e.status)).toEqual([
      'PAID',
      'PLACED',
    ]);
    const shipment = {
      events: [ev('PICKED_UP', '2026-06-02T03:00:00Z', 'CARRIER'), ...milestones],
    };
    expect(timelineOf({ shipment, milestones }).map((e) => e.status)).toEqual([
      'PICKED_UP',
      'PAID',
      'PLACED',
    ]);
  });

  it('gộp nhóm đơn cùng phiên chờ thanh toán', () => {
    const rows = groupOrders([
      o({ id: 1 }),
      o({ id: 2, sessionId: 9, status: 'PENDING_PAYMENT' }),
      o({ id: 3, sessionId: 9, status: 'PENDING_PAYMENT' }),
      o({ id: 4, sessionId: 9, status: 'PENDING_PAYMENT', paymentMethod: 'COD' }),
      o({ id: 5, sessionId: 7, status: 'CANCELLED' }),
    ]);
    expect(rows.map((r) => r.kind)).toEqual(['single', 'group', 'single', 'single']);
    const g = rows[1];
    expect(g.kind === 'group' && g.orders.map((x) => x.id)).toEqual([2, 3]);
    expect(sumOrders([o(), o()], 'grandTotal')).toBe(210);
  });

  it('câu báo đơn đã hủy theo đúng nguyên nhân', () => {
    const note = (status: OrderStatus, cancelledBy: 'CUSTOMER' | 'VENDOR' | 'SYSTEM', r: string) =>
      cancelNoteKey({ status, cancelledBy, cancelReason: r });
    expect(note('CANCELLED_BY_VENDOR', 'SYSTEM', 'HANDOVER_TIMEOUT')).toBe(
      'orders.cancelled_note.HANDOVER_TIMEOUT',
    );
    expect(note('CANCELLED_BY_VENDOR', 'VENDOR', 'OUT_OF_STOCK')).toBe(
      'orders.cancelled_note.VENDOR',
    );
    expect(note('CANCELLED', 'CUSTOMER', 'OTHER')).toBe('orders.cancelled_note.CUSTOMER');
    expect(note('AUTO_CANCELLED', 'SYSTEM', 'PAYMENT_TIMEOUT')).toBe(
      'orders.cancelled_note.PAYMENT_TIMEOUT',
    );
    expect(note('PREPARING', 'SYSTEM', '')).toBeNull();
  });
});
