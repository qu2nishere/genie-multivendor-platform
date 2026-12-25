// Duyệt sản phẩm bằng người, đề xuất danh mục, chat, thông báo, theo dõi shop (plan 2026-12-23 quét toàn diện K04.03, K07).
import { randomUUID } from 'node:crypto';
import {
  ADMIN,
  FINANCE,
  JPG,
  SHOP,
  call,
  check,
  ctx,
  evidence,
  login,
  mail,
  must,
  newBuyer,
  num,
  order,
  sql,
  until,
} from './lib.mjs';

const MODERATOR = 'phat.nt@genie.example';

export const shopFlows = {
  /** Shop đăng, nhân viên từ chối, shop sửa gửi lại, duyệt, đưa lại hàng chờ, khóa. Tắt AI để chỉ xét phần người làm. */
  async PRODUCT() {
    const seller = await login(SHOP.email);
    const staff = await login(MODERATOR);
    const admin = await login(ADMIN);
    const stamp = Date.now().toString(36);
    await must('PUT', '/admin/product-moderation/ai-settings', {
      token: admin,
      body: { enabled: false },
    });
    const staffToggle = await call('PUT', '/admin/product-moderation/ai-settings', {
      token: staff,
      body: { enabled: true },
    });
    check(
      'SP-1',
      'Chỉ Admin được bật, tắt kiểm duyệt bằng AI',
      staffToggle.status === 403,
      staffToggle.text,
    );

    const category = Number(
      sql(`SELECT p.category_id FROM products p JOIN vendor_profiles v ON v.user_id = p.vendor_id
        WHERE v.id = ${SHOP.id} AND p.status = 'PUBLISHED' LIMIT 1`),
    );
    const rules = await must('GET', `/seller/categories/${category}/listing-rules`, {
      token: seller,
    });
    const body = {
      submit: true,
      name: `Tai nghe chạy thử ${stamp}`,
      category_id: category,
      brand_id: null,
      condition: 'NEW',
      origin: 'Việt Nam',
      image_object_keys: [await evidence(seller, 'PRODUCT_IMAGE', 'image/jpeg', JPG())],
      specs: (rules.attributes ?? [])
        .filter((a) => a.is_required)
        .map((a) => ({ name: a.name, value: a.options?.[0] ?? 'Có' })),
      description_html:
        '<p>Hàng chạy thử.</p><script>alert(1)</script><img src=x onerror="alert(1)"><a href="javascript:alert(1)">xem</a>',
      option_groups: [],
      variant_image_group: null,
      variants: [{ id: null, options: [], sku: null, price: 250000, stock: 5 }],
      weight_grams: 350,
      dimensions_cm: { length: 30, width: 20, height: 10 },
      shipping_payer: 'BUYER',
      is_pre_order: false,
    };
    const id = (await must('POST', '/seller/products', { token: seller, body })).id;
    const status = () => sql(`SELECT status FROM products WHERE id = ${id}`);
    const publicStatus = async () => (await call('GET', `/public/products/${id}`)).status;
    check(
      'SP-2',
      'Gửi duyệt xong: khách chưa xem được',
      status() === 'PENDING_APPROVAL' && (await publicStatus()) === 404,
      status(),
    );
    const html = sql(`SELECT description FROM products WHERE id = ${id}`);
    check(
      'SP-3',
      'Mô tả bị gỡ mã độc trước khi lưu',
      !/script|onerror|javascript:/i.test(html),
      html,
    );

    const queue = await must('GET', `/admin/product-moderation?tab=PENDING&q=${stamp}`, {
      token: staff,
    });
    const finance = await call('GET', '/admin/product-moderation?tab=PENDING', {
      token: await login(FINANCE),
    });
    check(
      'SP-4',
      'Nằm ở hàng chờ của kiểm duyệt viên; nhân viên tài chính không vào được',
      queue.some((p) => p.product_id === id) && finance.status === 403,
      { queue, finance: finance.status },
    );
    const noReason = await call('POST', `/admin/products/${id}/reject`, {
      token: staff,
      body: { reason_code: 'LY_DO_LA', note: null },
    });
    check('SP-5', 'Từ chối phải có lý do trong danh sách', noReason.status === 422, noReason.text);
    await must('POST', `/admin/products/${id}/reject`, {
      token: staff,
      body: { reason_code: 'BAD_IMAGE', note: 'Ảnh không đúng sản phẩm' },
    });
    const seen = await must('GET', `/seller/products/${id}`, { token: seller });
    const letter = await mail(SHOP.email, (m) => m.Text.includes(stamp));
    check(
      'SP-6',
      'Shop thấy lý do từ chối trên màn hình và trong thư',
      JSON.stringify(seen).includes('Ảnh không đúng sản phẩm') && letter,
      { seen, letter: Boolean(letter) },
    );

    const variants = seen.variants.map((v) => ({
      id: v.id,
      options: v.options ?? [],
      sku: v.sku,
      price: v.price,
      stock: v.stock,
    }));
    // Ảnh đã chuyển từ khu tạm sang thư mục sản phẩm nên phải dùng khóa mới, như màn sửa của web.
    const fixed = {
      ...body,
      name: `Túi chạy thử ${stamp}`,
      image_object_keys: seen.images.map((i) => i.object_key),
      variants,
    };
    await must('PUT', `/seller/products/${id}`, { token: seller, body: fixed });
    check(
      'SP-7',
      'Sửa rồi gửi lại: về hàng chờ, lý do cũ được xóa',
      status() === 'PENDING_APPROVAL' &&
        sql(`SELECT coalesce(moderation_reason, '') FROM products WHERE id = ${id}`) === '',
      status(),
    );
    const both = await Promise.all(
      [staff, admin].map((token) => call('POST', `/admin/products/${id}/approve`, { token })),
    );
    check(
      'SP-8',
      'Hai người cùng bấm duyệt: một người được, người kia nhận báo đã xử lý',
      both.filter((r) => r.status === 200).length === 1 && both.some((r) => r.status === 409),
      both.map((r) => r.text),
    );
    check('SP-9', 'Duyệt xong khách xem được ngay', (await publicStatus()) === 200, status());

    // Sửa giá không phải duyệt lại; sửa tên thì phải.
    await must('PUT', `/seller/products/${id}`, {
      token: seller,
      body: { ...fixed, variants: variants.map((v) => ({ ...v, price: 260000 })) },
    });
    const afterPrice = status();
    await must('PUT', `/seller/products/${id}`, {
      token: seller,
      body: { ...fixed, name: `Túi chạy thử đổi tên ${stamp}` },
    });
    check(
      'SP-10',
      'Đổi giá thì vẫn bán; đổi tên thì phải duyệt lại và tạm gỡ khỏi sàn',
      afterPrice === 'PUBLISHED' &&
        status() === 'PENDING_APPROVAL' &&
        (await publicStatus()) === 404,
      `${afterPrice} → ${status()}`,
    );
    await must('POST', `/admin/products/${id}/approve`, { token: staff });
    await must('POST', `/admin/products/${id}/requeue`, { token: staff });
    const requeued = sql(`SELECT status, is_requeued FROM products WHERE id = ${id}`);
    check(
      'SP-11',
      'Nhân viên đưa sản phẩm đã duyệt về hàng chờ',
      requeued === 'PENDING_APPROVAL|t',
      requeued,
    );
    await must('POST', `/admin/products/${id}/approve`, { token: staff });

    await must('POST', `/admin/products/${id}/lock`, {
      token: staff,
      body: { reason_code: 'BAD_IMAGE', note: 'Khóa thử' },
    });
    const reopen = await call('PATCH', `/seller/products/${id}`, {
      token: seller,
      body: { status: 'PUBLISHED' },
    });
    check(
      'SP-12',
      'Sàn khóa: khách không xem được, shop không tự mở lại được',
      (await publicStatus()) === 404 && reopen.status === 409,
      reopen.text,
    );
    await must('POST', `/admin/products/${id}/unlock`, { token: staff });
    check('SP-13', 'Sàn mở khóa: bán lại ngay', (await publicStatus()) === 200, status());
    const logs = num(
      `SELECT count(*) FROM system_logs WHERE action_type = 'PRODUCT_MODERATED' AND reference_id = '${id}'`,
    );
    check('SP-14', 'Mỗi quyết định có một dòng nhật ký', logs === 7, logs);
    await call('DELETE', `/seller/products/${id}`, { token: seller });

    const parent = Number(sql(`SELECT parent_id FROM categories WHERE id = ${category}`)) || null;
    const propose = (name) =>
      must('POST', '/seller/category-proposals', {
        token: seller,
        body: { name, parent_id: parent, reason: 'Shop có nhiều hàng loại này' },
      });
    const p1 = await propose(`Ngành thử ${stamp}`);
    const p2 = await propose(`Ngành bỏ ${stamp}`);
    const ok = await must('POST', `/admin/category-proposals/${p1.id}/approve`, {
      token: staff,
      body: { commission_rate: null },
    });
    await must('POST', `/admin/category-proposals/${p2.id}/reject`, {
      token: staff,
      body: { reason: 'Đã có ngành tương tự' },
    });
    const mine = await must('GET', '/seller/category-proposals', { token: seller });
    check(
      'SP-15',
      'Đề xuất danh mục: duyệt thì có ngành mới, từ chối thì shop thấy lý do',
      num(`SELECT count(*) FROM categories WHERE id = ${ok.category.id}`) === 1 &&
        mine.find((x) => x.id === p2.id)?.reject_reason === 'Đã có ngành tương tự',
      mine.slice(0, 2),
    );
  },

  /** Khách và shop nhắn tin, gửi lại khi mất mạng, thẻ đơn hàng, quyền xem; theo dõi shop; hộp thư thông báo. */
  async CHAT() {
    const buyer = ctx.buyer.token;
    const seller = await login(SHOP.email);
    const own = await call('POST', '/me/conversations', {
      token: seller,
      body: { shop_id: SHOP.id },
    });
    check(
      'CHAT-1',
      'Không nhắn được cho shop của chính mình',
      own.code === 'GNE-SOC-4096',
      own.text,
    );
    const c = await must('POST', '/me/conversations', { token: buyer, body: { shop_id: SHOP.id } });
    const text = (t, key = randomUUID()) => ({ type: 'TEXT', text: t, client_message_id: key });
    const key = randomUUID();
    const send = (token, side, body) =>
      call('POST', `/${side}/conversations/${c.id}/messages`, { token, body });
    const [a, b] = await Promise.all(
      [1, 2].map(() => send(buyer, 'me', text('Shop còn hàng không?', key))),
    );
    const copies = num(
      `SELECT count(*) FROM messages WHERE conversation_id = ${c.id} AND content = 'Shop còn hàng không?'`,
    );
    check(
      'CHAT-2',
      'Mạng chập chờn gửi lại cùng một tin: chỉ có một tin',
      copies === 1 && a.data.id === b.data.id,
      { copies, a: a.text, b: b.text },
    );
    const inbox = await must('GET', '/seller/conversations', { token: seller });
    const row = inbox.find((x) => x.id === c.id);
    check('CHAT-3', 'Shop thấy hội thoại với một tin chưa đọc', (row?.unread_count ?? 0) >= 1, row);
    await must('POST', `/seller/conversations/${c.id}/messages`, {
      token: seller,
      body: text('Còn bạn nhé'),
    });
    await must('POST', `/seller/conversations/${c.id}/read`, { token: seller });
    const image = await evidence(buyer, 'CHAT_IMAGE', 'image/jpeg', JPG());
    const pic = await send(buyer, 'me', {
      type: 'IMAGE',
      image_object_key: image,
      client_message_id: randomUUID(),
    });
    const history = await must('GET', `/me/conversations/${c.id}/messages`, { token: buyer });
    const url = JSON.stringify(history)
      .match(/https?:[^"]+/)?.[0]
      ?.replaceAll('\\u0026', '&');
    const opened = url ? (await fetch(url)).status : 0;
    check('CHAT-4', 'Gửi ảnh: hai bên mở được ảnh', pic.status === 201 && opened === 200, {
      pic: pic.text,
      opened,
    });

    const mineOrder = await order('COD');
    const card = (id) => ({ type: 'ORDER_CARD', order_id: id, client_message_id: randomUUID() });
    const good = await send(buyer, 'me', card(mineOrder.id));
    const foreign = Number(
      sql(
        `SELECT id FROM orders WHERE customer_id <> (SELECT id FROM users WHERE email = '${ctx.buyer.email}') LIMIT 1`,
      ),
    );
    const bad = await send(buyer, 'me', card(foreign));
    check(
      'CHAT-5',
      'Gửi thẻ đơn của mình được, đơn của người khác thì không',
      good.status === 201 && bad.code === 'GNE-SOC-4031',
      bad.text,
    );
    const stranger = await newBuyer();
    const peek = await call('GET', `/me/conversations/${c.id}/messages`, { token: stranger.token });
    check(
      'CHAT-6',
      'Người ngoài không đọc được hội thoại',
      peek.status === 404 || peek.status === 403,
      peek.text,
    );
    const xss = await send(buyer, 'me', text('<img src=x onerror=alert(1)>'));
    check(
      'CHAT-7',
      'Tin có thẻ HTML được giữ nguyên dạng chữ',
      xss.data?.text === '<img src=x onerror=alert(1)>',
      xss.text,
    );

    const followers = () =>
      num(
        `SELECT count(*) FROM shop_follows f JOIN vendor_profiles v ON v.user_id = f.vendor_id WHERE v.id = ${SHOP.id}`,
      );
    const before = followers();
    await must('PUT', `/me/following/${SHOP.id}`, { token: buyer });
    await must('PUT', `/me/following/${SHOP.id}`, { token: buyer });
    const during = followers();
    await must('DELETE', `/me/following/${SHOP.id}`, { token: buyer });
    check(
      'TD-1',
      'Theo dõi hai lần tính một, bỏ theo dõi thì hết',
      during === before + 1 && followers() === before,
      `${before} → ${during} → ${followers()}`,
    );

    const unread = async () =>
      (await call('GET', '/me/notifications', { token: buyer })).json.summary.unread_count;
    await until(async () => (await unread()) > 0, 8000);
    const list = await must('GET', '/me/notifications', { token: buyer });
    const first = list.find((n) => !n.is_read);
    const had = await unread();
    await must('PATCH', `/me/notifications/${first.id}`, { token: buyer, body: { is_read: true } });
    const left = await unread();
    const steal = await call('PATCH', `/me/notifications/${first.id}`, {
      token: stranger.token,
      body: { is_read: true },
    });
    await must('POST', '/me/notifications/mark-all-read', {
      token: buyer,
      body: { category: null },
    });
    check(
      'TB-1',
      'Đọc một thông báo giảm một, đọc hết về 0, không đọc hộ được người khác',
      left === had - 1 && (await unread()) === 0 && steal.status === 404,
      { had, left, steal: steal.status },
    );
  },
};
