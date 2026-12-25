// Shop trễ bàn giao và shop bị đình chỉ khi đang có đơn (policy 10.7; plan 2026-12-24 đồng bộ SL01, SL07, NT00.02).
// Lùi hạn bằng đúng câu SQL ở docs/kiem-thu/toan-dien/README.md mục 4, rồi gọi tác vụ thật.
import { randomUUID } from 'node:crypto';
import {
  ADMIN,
  SHOP,
  call,
  check,
  ctx,
  login,
  mail,
  must,
  num,
  order,
  payVietqr,
  sql,
  statusOf,
  until,
} from './lib.mjs';

/** Có thông báo trong ứng dụng gửi tới `user` (email), nhắc mã đơn, tiêu đề đúng `title`. */
const told = (email, o, title) =>
  until(
    async () =>
      num(`SELECT count(*) FROM notifications n JOIN users u ON u.id = n.user_id
        WHERE u.email = '${email}' AND n.channel = 'IN_APP' AND n.title = '${title}'
          AND (n.body LIKE '%${o.code}%' OR n.metadata_json::text LIKE '%${o.code}%')`) === 1,
  );
const job = async () => must('POST', '/dev/orders/handover', { token: ctx.buyer.token });
const dueAgo = (o, ago, more = '') =>
  sql(
    `UPDATE orders SET shipping_expected_at = now() - interval '${ago}'${more} WHERE id = ${o.id}`,
  );
const cancel = (o, token = ctx.buyer.token) =>
  call('POST', `/me/orders/${o.id}/cancel`, {
    token,
    key: randomUUID(),
    body: { reason_code: 'CHANGE_OF_MIND', note: null },
  });

export const handoverFlows = {
  async HANDOVER() {
    const seller = await login(SHOP.email);
    const [o, kept] = [await order('VIETQR'), await order('VIETQR')];
    for (const x of [o, kept]) {
      await payVietqr(x);
      await must('POST', `/seller/orders/${x.id}/confirm`, { token: seller });
    }
    const detail = () => must('GET', `/me/orders/${o.id}`, { token: ctx.buyer.token });
    const fresh = (await detail()).handover;
    check('BG-1', 'Vừa xác nhận: có hạn bàn giao, chưa trễ', fresh && !fresh.overdue, fresh);

    dueAgo(o, '1 hour');
    await job();
    check('BG-2', 'Trễ 1 giờ: nhắc shop', await told(SHOP.email, o, 'Đơn đã trễ hạn bàn giao'));
    check('BG-3', 'Trễ 1 giờ: báo khách', await told(ctx.buyer.email, o, 'Shop giao hàng trễ'));
    check(
      'BG-4',
      'Khách nhận email giao trễ',
      await mail(ctx.buyer.email, (m) => m.Subject.includes(o.code) && /trễ/.test(m.Subject)),
    );
    const late = (await detail()).handover;
    check('BG-5', 'Trang đơn của khách ghi đã trễ', late?.overdue === true, late);
    await job();
    check(
      'BG-6',
      'Chạy lại không nhắc lần hai',
      await told(SHOP.email, o, 'Đơn đã trễ hạn bàn giao'),
    );

    dueAgo(o, '6 days 1 hour');
    await job();
    check(
      'BG-7',
      'Trễ 6 ngày: cảnh báo shop',
      await told(SHOP.email, o, 'Đơn sắp tự hủy vì chưa bàn giao'),
    );
    check(
      'BG-8',
      'Trễ 6 ngày: cảnh báo khách',
      await told(ctx.buyer.email, o, 'Đơn hàng sắp tự hủy'),
    );

    dueAgo(o, '7 days 1 hour');
    await job();
    check('BG-9', 'Cảnh báo chưa đủ 24 giờ thì chưa hủy', statusOf(o) === 'CONFIRMED', statusOf(o));

    dueAgo(o, '7 days 1 hour', `, handover_final_notice_at = now() - interval '25 hours'`);
    await job();
    const row = sql(`SELECT status, cancelled_by, cancel_reason FROM orders WHERE id = ${o.id}`);
    check(
      'BG-10',
      'Trễ 7 ngày: tự hủy, ghi do hệ thống',
      row === 'CANCELLED_BY_VENDOR|SYSTEM|HANDOVER_TIMEOUT',
      row,
    );
    check(
      'BG-11',
      'Khách được lập lệnh hoàn đủ tiền',
      await until(
        async () =>
          num(
            `SELECT coalesce(sum(p.amount), 0) FROM payment_refunds p JOIN refund_requests r ON r.id = p.refund_request_id WHERE r.order_id = ${o.id}`,
          ) === o.total,
      ),
      sql(
        `SELECT r.order_id, p.amount, p.status FROM payment_refunds p LEFT JOIN refund_requests r ON r.id = p.refund_request_id ORDER BY p.id DESC LIMIT 5`,
      ),
    );
    check('BG-12', 'Đơn còn hạn không bị đụng tới', statusOf(kept) === 'CONFIRMED', statusOf(kept));
    const lateShip = await call('POST', `/seller/orders/${o.id}/prepare`, { token: seller });
    check(
      'BG-13',
      'Shop không làm tiếp được đơn đã tự hủy',
      lateShip.status === 409,
      lateShip.text,
    );
  },

  async SUSPENDED_SHOP() {
    const admin = await login(ADMIN);
    const [shopId, userId, variant, product] = sql(`SELECT s.id, s.user_id, v.id, p.id
      FROM product_variants v JOIN products p ON p.id = v.product_id JOIN vendor_profiles s ON s.user_id = p.vendor_id
        JOIN users u ON u.id = s.user_id
      WHERE s.id <> ${SHOP.id} AND s.kyc_status = 'VERIFIED' AND u.status = 'ACTIVE' AND p.status = 'PUBLISHED'
        AND v.deleted_at IS NULL AND v.stock_count - v.reserved_count >= 5 AND v.price BETWEEN 50000 AND 2000000
      ORDER BY v.id LIMIT 1`).split('|');
    const { token } = ctx.buyer;
    const o = await order('VIETQR', { variant: Number(variant) });
    await payVietqr(o);
    const open = () =>
      Promise.all(
        [`/public/products/${product}`, `/public/shops/${shopId}`].map(
          async (p) => (await call('GET', p)).status,
        ),
      );
    const add = () =>
      call('POST', '/me/cart/items', { token, body: { variant_id: Number(variant), quantity: 1 } });
    const inCart = await must('POST', '/me/cart/items', {
      token,
      body: { variant_id: Number(variant), quantity: 1 },
    });
    await open(); // có người mở trang trước khi khóa: bản nhớ đệm không được giữ trang tiếp tục mở
    try {
      await must('POST', `/admin/users/${userId}/suspend`, {
        token: admin,
        body: { reason_code: 'FRAUD', note: 'Chạy thử', duration: 'P7D' },
      });
      check(
        'DC-1',
        'Khóa shop: trang sản phẩm và trang shop đóng ngay',
        await until(async () => (await open()).every((s) => s === 404)),
        await open(),
      );
      const refused = await add();
      check(
        'DC-2',
        'Không thêm được hàng của shop bị khóa vào giỏ',
        refused.code === 'GNE-CAT-4042',
        refused.text,
      );
      const checkout = await call('POST', '/me/checkout-sessions', {
        token,
        key: randomUUID(),
        body: { ...o.body, cart_item_ids: [inCart.item.id] },
      });
      check(
        'DC-3',
        'Hàng đã nằm trong giỏ cũng không đặt được',
        checkout.status >= 400 && checkout.status < 500,
        checkout.text,
      );
      const got = await until(
        async () =>
          num(`SELECT count(*) FROM notifications n JOIN users u ON u.id = n.user_id WHERE u.email = '${ctx.buyer.email}'
            AND n.channel = 'IN_APP' AND n.title LIKE 'Shop % tạm ngừng hoạt động' AND n.body LIKE '%${o.code}%'`) ===
          1,
      );
      check('DC-4', 'Khách có đơn chờ giao được báo một lần', got);
      check('DC-5', 'Đơn cũ không tự hủy theo', !statusOf(o).startsWith('CANCELLED'), statusOf(o));
      const cancelled = await cancel(o);
      check(
        'DC-6',
        'Khách tự hủy đơn của shop bị khóa được',
        cancelled.status < 300,
        cancelled.text,
      );
    } finally {
      await must('POST', `/admin/users/${userId}/reactivate`, {
        token: admin,
        body: { reason: 'Hết chạy thử' },
      });
    }
    check(
      'DC-7',
      'Mở khóa: bán lại bình thường',
      (await until(async () => (await open()).every((s) => s === 200))) &&
        (await add()).status < 300,
      await open(),
    );
  },
};
