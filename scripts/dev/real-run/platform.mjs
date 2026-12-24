// Trả hàng theo từng phán quyết, tài khoản, khuyến mãi, quản trị (plan 2026-12-23 quét toàn diện K05, K08).
import { randomUUID } from 'node:crypto';
import {
  ADMIN,
  FINANCE,
  JPG,
  SHOP,
  call,
  carrier,
  check,
  ctx,
  deliver,
  escrow,
  evidence,
  login,
  mail,
  must,
  newBuyer,
  num,
  openReturn,
  order,
  otpIn,
  payVietqr,
  payVnpay,
  ship,
  sql,
  statusOf,
  stepUp,
  tokens,
  transfer,
  until,
  variantNear,
  wallet,
} from './lib.mjs';

const requestStatus = (id) => sql(`SELECT status FROM refund_requests WHERE id = ${id}`);
const isoIn = (hours) => new Date(Date.now() + hours * 3600e3).toISOString();
const resolve = async (id, outcome) =>
  must('POST', `/admin/disputes/${id}/resolve`, {
    token: await login(ADMIN),
    body: { outcome, verdict: `Chạy thử ${outcome}` },
  });

/** Đơn đã giao, trả tiền trước. */
async function delivered(method, opts) {
  const o = await order(method, opts);
  await (method === 'VNPAY' ? payVnpay(o) : payVietqr(o));
  return deliver(await ship(o));
}
async function disputed(o, opts) {
  const rr = await openReturn(o, opts);
  await must('POST', `/seller/refund-requests/${rr.id}/reject`, {
    token: await login(SHOP.email),
    body: { reason: 'Hàng nguyên vẹn khi giao' },
  });
  await must('POST', `/me/refund-requests/${rr.id}/escalate`, { token: ctx.buyer.token });
  return rr;
}

export const platformFlows = {
  /** Các nhánh còn lại của trả hàng: bác, chuyển khoản tay, gửi hàng về, lỗi hãng, shop im lặng, đơn có mã giảm và Điểm. */
  async SUPPORT() {
    const seller = await login(SHOP.email);
    const buyer = ctx.buyer.token;

    const denied = await delivered('VNPAY');
    const items = (await must('GET', `/me/orders/${denied.id}`, { token: buyer })).items;
    const img = await evidence(buyer, 'REFUND_EVIDENCE', 'image/jpeg', JPG());
    const noVideo = await call('POST', '/me/refund-requests', {
      token: buyer,
      key: randomUUID(),
      body: {
        order_id: denied.id,
        request_type: 'REFUND_ONLY',
        reason_code: 'DEFECTIVE',
        items: [{ order_item_id: items[0].id, quantity: 1 }],
        evidence: [{ object_key: img, media_type: 'IMAGE' }],
      },
    });
    check(
      'SUP-1',
      'Thiếu video bằng chứng thì không tạo yêu cầu',
      noVideo.code === 'GNE-SUP-4221',
      noVideo.text,
    );
    const huge = await call('POST', '/uploads/presigned-urls', {
      token: buyer,
      body: {
        purpose: 'REFUND_EVIDENCE',
        file_name: 'a.mp4',
        content_type: 'video/mp4',
        content_length: 900e6,
      },
    });
    check(
      'SUP-2',
      'Video 900 MB bị từ chối trước khi tải lên',
      huge.status >= 400 && huge.status < 500,
      huge.text,
    );
    const r1 = await disputed(denied);
    await resolve(r1.id, 'DENY');
    check(
      'SUP-3',
      'Bác yêu cầu: đơn hoàn tất, không có lệnh hoàn',
      statusOf(denied) === 'COMPLETED' &&
        num(`SELECT count(*) FROM payment_refunds WHERE refund_request_id = ${r1.id}`) === 0,
      statusOf(denied),
    );
    const reopen = await call('POST', `/admin/disputes/${r1.id}/reopen`, {
      token: await login(ADMIN),
    });
    check('SUP-4', 'Đã bác thì không mở lại được', reopen.code === 'GNE-SUP-4093', reopen.text);

    const manual = await delivered('VIETQR');
    const r2 = await openReturn(manual);
    await must('POST', `/seller/refund-requests/${r2.id}/approve`, {
      token: seller,
      body: { resolution: 'APPROVE_REFUND_ONLY' },
    });
    const due = num(`SELECT amount FROM payment_refunds WHERE refund_request_id = ${r2.id}`);
    check(
      'SUP-5',
      'Đơn VietQR: chờ nhân viên chuyển khoản',
      due > 0 && requestStatus(r2.id) !== 'REFUNDED',
      requestStatus(r2.id),
    );
    await transfer(`MB TRRF${r2.id}`, due - 1000, 'out');
    const still = requestStatus(r2.id);
    await transfer(`MB TRRF${r2.id}`, due, 'out');
    check(
      'SUP-6',
      'Tiền ra sai số thì vẫn chờ, đúng số thì xong',
      still !== 'REFUNDED' && requestStatus(r2.id) === 'REFUNDED',
      `${still} → ${requestStatus(r2.id)}`,
    );

    const back = await delivered('VNPAY');
    const variant = sql(`SELECT product_variant_id FROM order_items WHERE order_id = ${back.id}`);
    const stock = num(`SELECT stock_count FROM product_variants WHERE id = ${variant}`);
    const r3 = await openReturn(back, { type: 'RETURN_AND_REFUND' });
    await must('POST', `/seller/refund-requests/${r3.id}/approve`, {
      token: seller,
      body: { resolution: 'APPROVE_WITH_RETURN' },
    });
    const tracking = sql(
      `SELECT tracking_code FROM shipment_trackings WHERE order_id = ${back.id} AND direction = 'RETURN'`,
    );
    check(
      'SUP-7',
      'Shop đồng ý nhận lại hàng: có vận đơn chiều về, chưa hoàn tiền',
      tracking && requestStatus(r3.id) === 'AWAITING_RETURN_SHIPMENT',
      requestStatus(r3.id),
    );
    await carrier({ tracking }, 'picked', 'transporting', 'delivering', 'delivered');
    await until(() => requestStatus(r3.id) === 'REFUNDED');
    check(
      'SUP-8',
      'Hàng về tới shop: hoàn tiền và cộng lại kho',
      requestStatus(r3.id) === 'REFUNDED' &&
        num(`SELECT stock_count FROM product_variants WHERE id = ${variant}`) === stock + 1,
      `${requestStatus(r3.id)}, kho ${stock}`,
    );

    const broken = await delivered('VNPAY');
    const r4 = await disputed(broken, { reason: 'DAMAGED_IN_TRANSIT' });
    const before = wallet();
    await resolve(r4.id, 'CARRIER_FAULT');
    await until(() => requestStatus(r4.id) === 'REFUNDED' && wallet() > before);
    check(
      'SUP-9',
      'Lỗi hãng: khách được hoàn, shop vẫn nhận đủ, có khoản đòi hãng',
      requestStatus(r4.id) === 'REFUNDED' &&
        wallet() - before === escrow(broken).net &&
        num(`SELECT count(*) FROM carrier_claims WHERE order_id = ${broken.id}`) === 1,
      { delta: wallet() - before, e: escrow(broken) },
    );

    const silent = await delivered('VNPAY');
    const r5 = await openReturn(silent);
    sql(
      `UPDATE refund_requests SET shop_response_due_at = now() - interval '1 minute' WHERE id = ${r5.id}`,
    );
    const auto = await until(() => requestStatus(r5.id) === 'REFUNDED', 15000);
    check(
      'SUP-10',
      'Shop im lặng quá 48 giờ: tự chấp thuận và hoàn',
      auto,
      `${requestStatus(r5.id)} (đặt GENIE_REFUND_DEADLINE_CRON ngắn như e2e.env.example)`,
    );

    // Trả 1 trong 2 món của đơn có mã giảm: tiền hoàn đúng một nửa phần đã trả cho hàng.
    const platform = sql(`SELECT id FROM vouchers WHERE code = 'GENIE50K'`);
    const half = await delivered('VNPAY', {
      quantity: 2,
      price: 400000,
      vouchers: {
        platform_voucher_id: Number(platform),
        freeship_voucher_id: null,
        shop_vouchers: [],
      },
    });
    const [paidGoods, ship2, disc] = sql(
      `SELECT grand_total - shipping_fee + shipping_discount_amount, shipping_fee, platform_discount_amount FROM orders WHERE id = ${half.id}`,
    )
      .split('|')
      .map(Number);
    const r6 = await openReturn(half, { quantity: 1 });
    const refund = num(`SELECT refund_amount FROM refund_requests WHERE id = ${r6.id}`);
    check(
      'SUP-11',
      'Trả một phần đơn có mã sàn: hoàn đúng nửa tiền hàng đã trả',
      disc > 0 && Math.abs(refund - paidGoods / 2) <= 1,
      { refund, paidGoods, ship2, disc },
    );
    await must('POST', `/seller/refund-requests/${r6.id}/approve`, {
      token: seller,
      body: { resolution: 'APPROVE_REFUND_ONLY' },
    });
    check(
      'SUP-12',
      'Shop đồng ý hoàn: xong ngay, ký quỹ giữ phần còn lại',
      (await until(() => requestStatus(r6.id) === 'REFUNDED')) && escrow(half).status === 'HELD',
      escrow(half),
    );
  },

  /** Đổi mật khẩu, thiết bị, đổi email, xóa tài khoản. */
  async ACCOUNT() {
    const me = await newBuyer();
    await must('POST', '/auth/sessions', {
      body: { email: me.email, password: 'Genie@123' },
    });
    const sessions = await must('GET', '/me/sessions', { token: me.token });
    check('ACC-1', 'Thấy đủ hai thiết bị đang đăng nhập', sessions.length === 2, sessions);
    const noOtp = await call('PUT', '/me/password', {
      token: me.token,
      body: { current_password: 'Genie@123', new_password: 'Genie@1234' },
    });
    check(
      'ACC-2',
      'Đổi mật khẩu mà không có mã xác minh thì bị chặn',
      noOtp.status === 422,
      noOtp.text,
    );
    const headers = await stepUp(me.token, me.email, 'PASSWORD_CHANGE');
    const changed = await call('PUT', '/me/password', {
      token: me.token,
      headers,
      body: { current_password: 'Genie@123', new_password: 'Genie@1234' },
    });
    const old = await call('POST', '/auth/sessions', {
      body: { email: me.email, password: 'Genie@123' },
    });
    check(
      'ACC-3',
      'Đổi xong: mật khẩu cũ không dùng được nữa',
      changed.status < 300 && old.status === 401,
      `${changed.text} / ${old.status}`,
    );
    // Access token của thiết bị kia còn dùng được tới khi hết hạn (tối đa 15 phút), nên chỉ xét refresh token.
    const left = await must('GET', '/me/sessions', { token: me.token });
    const mine = `user_id = (SELECT id FROM users WHERE email = '${me.email}')`;
    check(
      'ACC-4',
      'Thiết bị kia không gia hạn phiên được nữa, thiết bị đang dùng thì không sao',
      left.length === 1 &&
        num(`SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NULL AND ${mine}`) === 1 &&
        num(
          `SELECT count(*) FROM refresh_tokens WHERE revoked_reason = 'PASSWORD_CHANGED' AND ${mine}`,
        ) === 1,
      left,
    );

    const next = `moi.${Date.now()}@example.com`;
    const taken = await call('POST', '/me/email-change-requests', {
      token: me.token,
      body: { new_email: ADMIN },
    });
    check(
      'ACC-5',
      'Không đổi được sang email người khác đang dùng',
      taken.code === 'GNE-AUTH-4094',
      taken.text,
    );
    const c = await must('POST', '/me/email-change-requests', {
      token: me.token,
      body: { new_email: next },
    });
    const otp = otpIn(await mail(next));
    const wrong = await call('POST', `/me/email-change-requests/${c.challenge_id}/confirm`, {
      token: me.token,
      body: { otp: '000000' },
    });
    const done = await call('POST', `/me/email-change-requests/${c.challenge_id}/confirm`, {
      token: me.token,
      body: { otp },
    });
    check(
      'ACC-6',
      'Mã gửi tới email mới; sai thì từ chối, đúng thì đổi',
      wrong.status === 422 && done.data?.email === next,
      done.text,
    );
    const warned = await mail(
      me.email,
      (m) =>
        m.Text.includes('email') &&
        !/\b\d{6}\b/.test(m.Text) &&
        new Date(m.Date) > Date.now() - 60e3,
    );
    check('ACC-7', 'Email cũ nhận thư báo', warned, 'Không thấy thư');

    const busy = ctx.buyer;
    await order('COD');
    const blocked = await call('POST', '/me/otp-challenges', {
      token: busy.token,
      body: { purpose: 'ACCOUNT_DELETION' },
    });
    check(
      'ACC-8',
      'Còn đơn đang xử lý thì chưa xóa được tài khoản',
      blocked.status === 409,
      blocked.text,
    );
    const rich = await call('POST', '/me/otp-challenges', {
      token: await login(SHOP.email),
      body: { purpose: 'ACCOUNT_DELETION' },
    });
    check('ACC-9', 'Chủ shop còn tiền thì chưa xóa được tài khoản', rich.status === 409, rich.text);
    const del = await stepUp(me.token, next, 'ACCOUNT_DELETION');
    const asked = await call('PUT', '/me/deletion-request', { token: me.token, headers: del });
    const cancelled = await call('DELETE', '/me/deletion-request', { token: me.token });
    check(
      'ACC-10',
      'Xin xóa có hạn 30 ngày, đổi ý thì hủy được',
      asked.data?.anonymize_at && cancelled.status === 204,
      asked.text,
    );
  },

  /** Mã giảm ba tầng, điểm danh, Flash Sale hai người tranh một suất. */
  async PROMO() {
    const buyer = ctx.buyer.token;
    const id = (code) => Number(sql(`SELECT id FROM vouchers WHERE code = '${code}'`));
    const used = (code) => num(`SELECT used_count FROM vouchers WHERE code = '${code}'`);
    const day = await must('POST', '/me/coins/check-ins', { token: buyer });
    const again = await call('POST', '/me/coins/check-ins', { token: buyer });
    check(
      'KM-1',
      'Điểm danh một lần mỗi ngày',
      day.reward > 0 && again.code === 'GNE-PRO-4091',
      again.text,
    );
    sql(
      `UPDATE vouchers SET usage_per_user = 50, usage_limit = greatest(usage_limit, used_count + 50) WHERE code IN ('GENIE50K', 'FREESHIP30K', 'TECHZONE5')`,
    );
    const count = ['GENIE50K', 'FREESHIP30K', 'TECHZONE5'].map(used);
    // Shop mẫu tự miễn phí ship từ 199.000đ nên mã freeship của sàn bị từ chối (đúng luật): tắt mức đó và chọn món khách trả ship.
    const shipping = `vendor_id = (SELECT user_id FROM vendor_profiles WHERE id = ${SHOP.id})`;
    const threshold = sql(
      `SELECT freeship_threshold FROM vendor_shipping_config WHERE ${shipping}`,
    );
    sql(`UPDATE vendor_shipping_config SET freeship_threshold = NULL WHERE ${shipping}`);
    const buyerPays = Number(
      sql(`SELECT v.id FROM product_variants v JOIN products p ON p.id = v.product_id
        WHERE p.${shipping} AND p.status = 'PUBLISHED' AND p.shipping_payer = 'BUYER' AND v.deleted_at IS NULL
          AND v.stock_count - v.reserved_count > 5 ORDER BY abs(v.price - 1500000) LIMIT 1`),
    );
    const o = await order('COD', {
      variant: buyerPays,
      use_coins: true,
      vouchers: {
        platform_voucher_id: id('GENIE50K'),
        freeship_voucher_id: id('FREESHIP30K'),
        shop_vouchers: [{ shop_id: SHOP.id, voucher_id: id('TECHZONE5') }],
      },
    });
    const m = sql(
      `SELECT sub_total, discount_amount, platform_discount_amount, shipping_fee, shipping_discount_amount, coin_discount_amount, grand_total FROM orders WHERE id = ${o.id}`,
    )
      .split('|')
      .map(Number);
    const shopPart = num(
      `SELECT sum(discount_amount) FROM order_discounts WHERE order_id = ${o.id} AND funded_by = 'VENDOR'`,
    );
    check(
      'KM-2',
      'Đủ ba tầng mã và Điểm trên một đơn',
      shopPart > 0 && m[2] === 50000 && m[4] > 0 && m[5] === day.reward,
      { m, shopPart },
    );
    sql(
      `UPDATE vendor_shipping_config SET freeship_threshold = ${threshold || 'NULL'} WHERE ${shipping}`,
    );
    const goods = num(
      `SELECT sum(line_total - shop_discount - platform_discount - coin_discount) FROM order_items WHERE order_id = ${o.id}`,
    );
    const shipPaid = m[3] - m[4];
    check(
      'KM-3',
      'Tổng khách trả bằng hàng trừ mã trừ Điểm cộng ship',
      goods + shipPaid === m[6] || goods + m[3] === m[6],
      { goods, m },
    );
    check(
      'KM-4',
      'Mỗi mã trừ đúng một lượt',
      ['GENIE50K', 'FREESHIP30K', 'TECHZONE5'].every((c, i) => used(c) === count[i] + 1),
      count,
    );
    await must('POST', `/me/orders/${o.id}/cancel`, {
      token: buyer,
      body: { reason_code: 'CHANGE_OF_MIND', note: null },
    });
    const balance = (await must('GET', '/me/coins', { token: buyer })).balance;
    check(
      'KM-5',
      'Hủy đơn trả lại lượt mã và Điểm',
      used('GENIE50K') === count[0] && balance === day.reward,
      { used: used('GENIE50K'), balance },
    );

    const variant = Number(variantNear(500000));
    const price = num(`SELECT price FROM product_variants WHERE id = ${variant}`);
    const flash = Math.floor((price * 0.5) / 1000) * 1000;
    sql(
      `UPDATE flash_sale_campaigns SET status = 'ENDED', ends_at = now() WHERE status = 'ACTIVE'`,
    );
    const camp = sql(
      `INSERT INTO flash_sale_campaigns (title, starts_at, ends_at, status, created_at) VALUES ('Chạy thử', now() - interval '1 minute', now() + interval '20 minutes', 'ACTIVE', now()) RETURNING id`,
    ).split('\n')[0];
    sql(`INSERT INTO flash_sale_items (campaign_id, product_id, product_variant_id, vendor_id, flash_price, flash_stock, status)
         SELECT ${camp}, product_id, id, (SELECT vendor_id FROM products p WHERE p.id = product_id), ${flash}, 1, 'APPROVED' FROM product_variants WHERE id = ${variant}`);
    const rival = await newBuyer();
    const attempts = await Promise.allSettled(
      [ctx.buyer, rival].map((b) => order('COD', { variant, buyer: b })),
    );
    const wins = attempts.filter(
      (a) =>
        a.status === 'fulfilled' &&
        num(`SELECT line_total FROM order_items WHERE order_id = ${a.value.id}`) === flash,
    ).length;
    const sold = sql(
      `SELECT reserved_count + sold_count, flash_stock FROM flash_sale_items WHERE campaign_id = ${camp}`,
    );
    check(
      'KM-6',
      'Hai người mua cùng lúc, còn một suất: đúng một người được giá Flash',
      wins === 1 && sold === '1|1',
      {
        wins,
        sold,
        kq: attempts.map(
          (a) =>
            a.reason?.message ??
            num(`SELECT line_total FROM order_items WHERE order_id = ${a.value.id}`),
        ),
      },
    );
    sql(`UPDATE flash_sale_campaigns SET status = 'ENDED', ends_at = now() WHERE id = ${camp}`);
  },

  /** Banner, danh mục, nhật ký, hoa hồng riêng, chiến dịch, tìm nhanh, yêu thích. */
  async ADMIN() {
    const admin = await login(ADMIN);
    const seller = await login(SHOP.email);
    const stamp = Date.now().toString(36).toUpperCase();
    const logs = (type) => num(`SELECT count(*) FROM system_logs WHERE action_type = '${type}'`);

    const banner = {
      title: `Banner ${stamp}`,
      image_object_key: await evidence(admin, 'BANNER_IMAGE', 'image/jpeg', JPG()),
      mobile_image_object_key: null,
      target_url: '/flash-sale',
      position: 'HOME_MIDDLE',
      category_id: null,
      sort_order: 3,
      starts_at: isoIn(0.01),
      ends_at: isoIn(48),
      is_active: true,
    };
    const past = await call('POST', '/admin/banners', {
      token: admin,
      body: { ...banner, starts_at: isoIn(-49) },
    });
    check(
      'AD-1',
      'Banner bắt đầu từ hôm trước bị từ chối',
      past.status === 422 && past.text.includes('IN_PAST'),
      past.text,
    );
    const evil = await call('POST', '/admin/banners', {
      token: admin,
      body: { ...banner, target_url: '//evil.com' },
    });
    check('AD-2', 'Banner không dẫn ra trang lạ', evil.status === 422, evil.text);
    const b = await must('POST', '/admin/banners', { token: admin, body: banner });
    await must('PATCH', `/admin/banners/${b.id}`, { token: admin, body: { is_active: false } });
    const gone = await call('DELETE', `/admin/banners/${b.id}`, { token: admin });
    check(
      'AD-3',
      'Banner tạo, tắt, xóa đều có nhật ký',
      gone.status === 204 &&
        num(
          `SELECT count(DISTINCT action_type) FROM system_logs WHERE reference_id = '${b.id}' AND action_type LIKE 'BANNER_%'`,
        ) >= 3,
      gone.text,
    );

    const cat = await must('POST', '/admin/categories', {
      token: admin,
      body: { name: `Ngành ${stamp}`, icon: 'heart', commission_rate: 6, is_active: true },
    });
    await must('PATCH', `/admin/categories/${cat.id}`, {
      token: admin,
      body: { name: `Ngành ${stamp} mới` },
    });
    await must('DELETE', `/admin/categories/${cat.id}`, { token: admin });
    check(
      'AD-4',
      'Danh mục tạo, sửa, xóa đều có nhật ký',
      ['CATEGORY_CREATED', 'CATEGORY_UPDATED', 'CATEGORY_DELETED'].every((t) => logs(t) > 0),
    );
    let frozen = 0;
    for (const q of ['UPDATE system_logs SET ip_address = NULL', 'DELETE FROM system_logs']) {
      try {
        sql(`BEGIN; ${q} WHERE id = (SELECT id FROM system_logs LIMIT 1); ROLLBACK;`);
      } catch {
        frozen++;
      }
    }
    check('AD-5', 'Nhật ký không sửa, không xóa được cả khi vào thẳng CSDL', frozen === 2, frozen);

    const [parent, child] = sql(
      `SELECT p.id, c.id FROM categories p JOIN categories c ON c.parent_id = p.id WHERE p.parent_id IS NULL ORDER BY 1, 2 LIMIT 1`,
    )
      .split('|')
      .map(Number);
    const others = sql(
      `SELECT id FROM categories WHERE parent_id = ${parent} AND id <> ${child} ORDER BY id LIMIT 3`,
    )
      .split('\n')
      .map(Number);
    const v = {
      title: `Mã ${stamp}`,
      code: `T${stamp}`,
      discount_type: 'FIXED_AMOUNT',
      discount_value: 20000,
      min_order_value: 100000,
      usage_limit: 10,
      usage_per_user: 1,
      valid_from: isoIn(24),
      valid_to: isoIn(48),
      scope: 'CATEGORY',
      category_ids: [parent],
      excluded_category_ids: others.slice(0, 2),
    };
    const saved = await must('POST', '/admin/vouchers', { token: admin, body: v });
    await must('PUT', `/admin/vouchers/${saved.id}`, {
      token: admin,
      body: { ...v, excluded_category_ids: others },
    });
    const read = await must('GET', `/admin/vouchers/${saved.id}`, { token: admin });
    check(
      'AD-6',
      'Voucher loại trừ hai ngành, thêm ngành thứ ba: đọc lại còn đủ',
      (read.excluded_category_ids ?? []).length === others.length,
      read,
    );
    const overlap = await call('POST', '/admin/vouchers', {
      token: admin,
      body: { ...v, code: `U${stamp}`, category_ids: [child], excluded_category_ids: [parent] },
    });
    check(
      'AD-7',
      'Áp dụng ngành con mà loại trừ ngành cha thì không cho lưu',
      overlap.status === 422 && overlap.text.includes('OVERLAP'),
      overlap.text,
    );

    const setRate = (rate) =>
      call('PATCH', `/admin/shops/${SHOP.id}/commission`, {
        token: admin,
        body: { rate, reason: 'Chạy thử' },
      });
    const rateOf = (o) => num(`SELECT commission_rate FROM order_items WHERE order_id = ${o.id}`);
    const o1 = await order('COD');
    const high = await setRate(9);
    await setRate(3);
    const o2 = await order('COD');
    await setRate(null);
    const o3 = await order('COD');
    check(
      'AD-8',
      'Hoa hồng riêng: 9% bị từ chối, đơn sau đổi dùng 3%, bỏ đi thì về mức ngành',
      high.status === 422 &&
        rateOf(o2) === 0.03 &&
        rateOf(o1) !== 0.03 &&
        rateOf(o3) === rateOf(o1),
      [high.status, rateOf(o1), rateOf(o2), rateOf(o3)],
    );

    const find = async (q) =>
      must('GET', `/seller/search?q=${encodeURIComponent(q)}`, { token: seller });
    const [odd, byCode] = [await find('%%'), await find(o1.code)];
    check(
      'AD-9',
      'Ô tìm nhanh của shop: % không ra cả danh sách, mã đơn ra đúng đơn',
      !odd.orders.length && !odd.products.length && byCode.orders[0]?.code === o1.code,
      { odd, byCode },
    );
    check(
      'AD-10',
      'Chiến dịch lạ trả 404',
      (await call('GET', '/public/campaigns/khong-co')).status === 404,
    );
    // Mã của trang chiến dịch: tạo thì vé hiện, tắt thì vé mất (nội dung trang được nhớ tối đa 1 phút).
    sql(`UPDATE vouchers SET code = code || id WHERE code = 'SALE1212'`);
    const ticket = async () =>
      (await call('GET', '/public/campaigns/sieu-sale-12-12')).data?.voucher?.code ?? null;
    const bare = await until(async () => (await ticket()) === null, 70000);
    const sale = await must('POST', '/admin/vouchers', {
      token: admin,
      body: {
        ...v,
        code: 'SALE1212',
        title: 'Siêu sale',
        valid_from: isoIn(0.002),
        scope: 'ALL',
        category_ids: [],
        excluded_category_ids: [],
      },
    });
    const shown = await until(async () => (await ticket()) === 'SALE1212', 70000);
    await must('PATCH', `/admin/vouchers/${sale.id}`, { token: admin, body: { is_active: false } });
    const hidden = await until(async () => (await ticket()) === null, 70000);
    check(
      'AD-13',
      'Trang chiến dịch: tạo mã thì hiện vé, tắt mã thì vé mất',
      bare && shown && hidden,
      {
        bare,
        shown,
        hidden,
      },
    );
    const product = Number(sql(`SELECT id FROM products WHERE status = 'PUBLISHED' LIMIT 1`));
    await must('PUT', `/me/wishlist/${product}`, { token: ctx.buyer.token });
    await must('PUT', `/me/wishlist/${product}`, { token: ctx.buyer.token });
    const liked = (await must('GET', '/me/wishlist?limit=20', { token: ctx.buyer.token })).length;
    await must('DELETE', `/me/wishlist/${product}`, { token: ctx.buyer.token });
    check(
      'AD-11',
      'Yêu thích hai lần chỉ có một dòng, bỏ thích thì hết',
      liked === 1 &&
        (await must('GET', '/me/wishlist?limit=20', { token: ctx.buyer.token })).length === 0,
      liked,
    );
    check(
      'AD-12',
      'Lệnh rút tiền có trong nhật ký, không lộ số tài khoản',
      num(`SELECT count(*) FROM system_logs WHERE action_type = 'WITHDRAWAL_REQUESTED'`) > 0 &&
        num(
          `SELECT count(*) FROM system_logs WHERE action_type LIKE '%WITHDRAWAL%' AND details::text ~ '[0-9]{9,}'`,
        ) === 0,
      'Chạy luồng WITHDRAW trước',
    );
    tokens.delete(SHOP.email);
  },
};
