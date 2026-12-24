#!/usr/bin/env node
// Chạy trọn các luồng tiền trên backend thật rồi đối chiếu sổ cái (plan 2026-12-23 quét toàn diện N10.03, K01, K02, K05, K06).
// Cách dựng môi trường riêng: scripts/dev/e2e-stack.md. Cổng thanh toán, hãng vận chuyển ở chế độ giả lập (stub).
//   BASE=http://localhost:18080 MAILPIT=http://localhost:58025 PG=genie-e2e-postgres-1 node scripts/dev/real-run.mjs [mã luồng…]
// Script TẠO đơn, tài khoản, giao dịch thật trong CSDL nó trỏ tới — chỉ chạy với CSDL thử.
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const { BASE, MAILPIT, PG, GHN_SECRET = 'whs' } = process.env;
if (!BASE || !MAILPIT || !PG) {
  console.error(
    'Thiếu BASE, MAILPIT hoặc PG (tên container Postgres của CSDL thử). Xem scripts/dev/e2e-stack.md.',
  );
  process.exit(2);
}
const only = process.argv.slice(2);
const PASSWORD = 'Genie@123';
// Mỗi lần chạy là một khách khác nhau, để không chạm giới hạn đăng nhập của lần chạy trước.
const VISITOR = `203.0.113.${1 + Math.floor(Math.random() * 250)}`;
const results = [];

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const sql = (q) =>
  execFileSync(
    'docker',
    [
      'exec',
      '-i',
      PG,
      'psql',
      '-U',
      'genie',
      '-d',
      'genie',
      '-v',
      'ON_ERROR_STOP=1',
      '-At',
      '-F',
      '|',
    ],
    {
      input: q,
      encoding: 'utf8',
    },
  ).trim();
const num = (q) => Number(sql(q) || 0);

function check(id, name, ok, detail = '') {
  results.push({ id, ok: Boolean(ok) });
  console.log(
    `${ok ? '☑' : '☒'} ${id}  ${name}${ok ? '' : `\n     ${typeof detail === 'string' ? detail : JSON.stringify(detail)}`}`,
  );
}

async function call(method, path, { token, body, key, headers = {}, raw } = {}) {
  const res = await fetch(`${BASE}/api/v1${path}`, {
    method,
    headers: {
      'X-Forwarded-For': VISITOR,
      ...(raw ? {} : { 'Content-Type': 'application/json' }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(key ? { 'Idempotency-Key': key } : {}),
      ...headers,
    },
    redirect: 'manual', // trang giả lập VNPay trả 302 về web, web không chạy ở đây
    body: raw ?? (body === undefined ? undefined : JSON.stringify(body)),
  });
  const text = await res.text();
  let json;
  try {
    json = JSON.parse(text);
  } catch {
    json = undefined;
  }
  return { status: res.status, code: json?.code, data: json?.data, json, text };
}

/** Gọi và bắt buộc thành công: bước chuẩn bị hỏng thì cả luồng dừng, không chạy tiếp trên dữ liệu sai. */
async function must(method, path, opts) {
  const r = await call(method, path, opts);
  if (r.status >= 300)
    throw new Error(`${method} ${path} → ${r.status} ${r.code}: ${r.text.slice(0, 400)}`);
  return r.data;
}

const tokens = new Map();
async function login(email) {
  if (!tokens.has(email)) {
    tokens.set(
      email,
      (await must('POST', '/auth/sessions', { body: { email, password: PASSWORD } })).access_token,
    );
  }
  return tokens.get(email);
}

/** Thư mới nhất gửi tới một địa chỉ (chờ tối đa 15 giây vì thư gửi trên luồng khác). */
async function mail(to, test = () => true) {
  for (let i = 0; i < 30; i++) {
    const list = await (
      await fetch(`${MAILPIT}/api/v1/search?query=${encodeURIComponent(`to:${to}`)}&limit=20`)
    ).json();
    for (const m of list.messages ?? []) {
      const full = await (await fetch(`${MAILPIT}/api/v1/message/${m.ID}`)).json();
      if (test(full)) return full;
    }
    await sleep(500);
  }
  return null;
}
const otpIn = (m) => m?.Text.match(/\b\d{6}\b/)?.[0];

async function stepUp(token, email, purpose) {
  const since = Date.now() - 1000;
  // Mỗi phút chỉ xin được một mã: chạy lại script liền tay thì phải chờ.
  const early = await call('POST', '/me/otp-challenges', { token, body: { purpose } });
  if (early.status === 429) await sleep((early.json.details.retry_after + 1) * 1000);
  const c =
    early.status === 429
      ? await must('POST', '/me/otp-challenges', { token, body: { purpose } })
      : early.data;
  const m = await mail(
    email,
    (x) => new Date(x.Date).getTime() >= since - 1000 && /\b\d{6}\b/.test(x.Text),
  );
  return { 'X-OTP-Challenge-Id': c.challenge_id, 'X-OTP-Code': otpIn(m) };
}

// ===== Nhân vật =====
const SHOP = { email: 'mai.tran@gmail.com', id: 1 }; // TechZone: đã có tài khoản nhận tiền được xác nhận
const ADMIN = 'yen.dh@genie.example';
const FINANCE = 'linh.tm@genie.example';
let buyer;

async function newBuyer() {
  const email = `khach.${Date.now()}@example.com`;
  const reg = await must('POST', '/auth/registrations', {
    body: {
      email,
      password: PASSWORD,
      full_name: 'Khách Chạy Thử',
      phone_number: `09${Math.floor(10000000 + Math.random() * 89999999)}`,
      accept_terms: true,
    },
  });
  const otp = otpIn(await mail(email));
  const s = await must('POST', `/auth/otp-challenges/${reg.challenge_id}/verify`, {
    body: { otp },
  });
  const address = await must('POST', '/me/addresses', {
    token: s.access_token,
    body: {
      recipient_name: 'Khách Chạy Thử',
      phone_number: '0912345678',
      province_id: 79,
      ward_code: '26740',
      address_line: '1 Lê Lợi',
      label: 'HOME',
      is_default: true,
    },
  });
  tokens.set(email, s.access_token);
  return { email, token: s.access_token, address: address.id };
}

/** Biến thể đang bán, còn hàng, giá gần {@code price} nhất của shop thử. */
const variantNear = (price, minStock = 5) =>
  sql(`SELECT v.id FROM product_variants v JOIN products p ON p.id = v.product_id JOIN vendor_profiles s ON s.user_id = p.vendor_id
       WHERE s.id = ${SHOP.id} AND p.status = 'PUBLISHED' AND v.deleted_at IS NULL AND v.stock_count - v.reserved_count >= ${minStock}
       ORDER BY abs(v.price - ${price}) LIMIT 1`);

async function order(method, { quantity = 1, price = 300000, key = randomUUID() } = {}) {
  const token = buyer.token;
  const added = await must('POST', '/me/cart/items', {
    token,
    body: { variant_id: Number(variantNear(price)), quantity },
  });
  const body = {
    cart_item_ids: [added.item.id],
    address_id: buyer.address,
    payment_method: method,
    return_url: 'http://localhost:4321/checkout/result',
  };
  const s = await must('POST', '/me/checkout-sessions', { token, key, body });
  return {
    session: s.id,
    id: s.orders[0].id,
    code: s.orders[0].code,
    total: s.summary.grand_total,
    payment: s.payment,
    key,
    body,
  };
}

const transfer = (content, amount, type = 'in') =>
  must('POST', '/dev/payments/sepay/transfers', {
    body: { content, amount, transfer_type: type },
  }).catch(async () => {
    // Công cụ dev trả thẳng kết quả khớp, không bọc trong vỏ data.
    throw new Error('Không gọi được công cụ giả lập SePay (PAYMENT_MODE phải là stub).');
  });
const payVietqr = (o, amount = o.total) =>
  transfer(`GENIE ${o.payment.vietqr.transfer_content}`, amount);
const payVnpay = async (o) => {
  const ref = new URL(o.payment.payment_url).searchParams;
  const form = new URLSearchParams({
    txn_ref: ref.get('vnp_TxnRef') ?? '',
    amount: String(o.total),
    result: 'success',
  });
  const r = await call('POST', '/dev/payments/vnpay/complete', { raw: form });
  if (r.status >= 400) throw new Error(`Giả lập VNPay → ${r.status} ${r.text.slice(0, 200)}`);
};

/** Shop nhận đơn, chuẩn bị, bàn giao; trả mã vận đơn. */
async function ship(o) {
  const token = await login(SHOP.email);
  await must('POST', `/seller/orders/${o.id}/confirm`, { token });
  await must('POST', `/seller/orders/${o.id}/prepare`, { token });
  const s = await must('POST', `/seller/orders/${o.id}/shipments`, {
    token,
    key: randomUUID(),
    body: { carrier: 'GHN' },
  });
  o.tracking = s.tracking_code;
  o.carrierFee = s.fee;
  return o;
}
async function carrier(o, ...statuses) {
  for (const Status of statuses) {
    const r = await call('POST', `/shipping/ghn/webhook/${GHN_SECRET}`, {
      body: { OrderCode: o.tracking, Status, Time: new Date().toISOString() },
    });
    if (r.status >= 300) throw new Error(`Webhook ${Status} → ${r.status} ${r.text.slice(0, 200)}`);
    await sleep(60);
  }
  return o;
}
const deliver = (o) => carrier(o, 'picked', 'transporting', 'delivering', 'delivered');

const statusOf = (o) => sql(`SELECT status FROM orders WHERE id = ${o.id}`);
const escrow = (o) => {
  const [id, status, net, commission] = sql(
    `SELECT id, status, net_amount, commission_fee FROM escrow_ledgers WHERE order_id = ${o.id}`,
  ).split('|');
  return { id: Number(id), status, net: Number(net), commission: Number(commission) };
};
const wallet = () =>
  num(
    `SELECT balance FROM vendor_wallets WHERE vendor_id = (SELECT user_id FROM vendor_profiles WHERE id = ${SHOP.id})`,
  );
const until = async (f, ms = 8000) => {
  for (const end = Date.now() + ms; Date.now() < end; await sleep(200)) if (await f()) return true;
  return false;
};

async function evidence(token, purpose, type, bytes) {
  const up = await must('POST', '/uploads/presigned-urls', {
    token,
    body: {
      purpose,
      file_name: type.startsWith('video') ? 'a.mp4' : 'a.jpg',
      content_type: type,
      content_length: bytes.length,
    },
  });
  const r = await fetch(up.upload_url, {
    method: up.method ?? 'PUT',
    headers: up.headers ?? { 'Content-Type': type },
    body: bytes,
  });
  if (!r.ok) throw new Error(`Tải tệp lên kho → ${r.status} ${await r.text()}`);
  return up.object_key;
}
const JPG = () =>
  readFileSync(fileURLToPath(new URL('../seed/excel/assets/8153c26f.jpg', import.meta.url)));
/** Khung MP4 tối thiểu (hộp ftyp): đủ để kho tệp và phép kiểm chữ ký tệp nhận là video. */
const MP4 = () =>
  Buffer.concat([
    Buffer.from([0, 0, 0, 24]),
    Buffer.from('ftypisom'),
    Buffer.from([0, 0, 2, 0]),
    Buffer.from('isomiso2'),
    Buffer.alloc(2048),
  ]);

async function openReturn(o, { type = 'REFUND_ONLY', reason = 'DEFECTIVE', quantity = 1 } = {}) {
  const token = buyer.token;
  const items = (await must('GET', `/me/orders/${o.id}`, { token })).items;
  const [img, vid] = [
    await evidence(token, 'REFUND_EVIDENCE', 'image/jpeg', JPG()),
    await evidence(token, 'REFUND_EVIDENCE', 'video/mp4', MP4()),
  ];
  return must('POST', '/me/refund-requests', {
    token,
    key: randomUUID(),
    body: {
      order_id: o.id,
      request_type: type,
      reason_code: reason,
      note: 'Chạy thử',
      items: [{ order_item_id: items[0].id, quantity }],
      evidence: [
        { object_key: img, media_type: 'IMAGE' },
        { object_key: vid, media_type: 'VIDEO' },
      ],
      refund_bank: {
        bank_code: 'VCB',
        account_number: '0071000006712',
        account_holder: 'KHACH CHAY THU',
      },
    },
  });
}

// ===== Các luồng =====
const flows = {
  /** Đơn COD: giao, khách nhận, đánh giá ngay, hãng nộp tiền, giải ngân. */
  async COD() {
    const before = wallet();
    const o = await deliver(await ship(await order('COD')));
    check(
      'COD-1',
      'Hãng báo giao xong, đơn chuyển sang đã giao',
      statusOf(o) === 'DELIVERED',
      statusOf(o),
    );
    const got = await call('POST', `/me/orders/${o.id}/confirm-receipt`, { token: buyer.token });
    check(
      'COD-2',
      'Khách bấm Đã nhận hàng khi hãng chưa nộp tiền',
      got.status === 200 && got.data.escrow_released === false,
      got.text,
    );
    const item = (await must('GET', `/me/orders/${o.id}`, { token: buyer.token })).items[0];
    const review = await call('POST', '/me/reviews', {
      token: buyer.token,
      body: {
        order_item_id: item.id,
        rating: 5,
        content: 'Hàng đẹp, đúng mô tả',
        image_object_keys: [],
        is_anonymous: false,
      },
    });
    check(
      'COD-3',
      'Đánh giá được ngay, không phải chờ đối soát',
      review.status === 201,
      review.text,
    );
    check(
      'COD-4',
      'Tiền chưa vào ví shop trước khi hãng nộp',
      wallet() === before,
      `${before} → ${wallet()}`,
    );

    const fee = 1000;
    await transfer(`GHN COD ${o.code}`, o.total - fee);
    const finance = await login(FINANCE);
    const list = await call('GET', '/admin/cod-remittances', { token: finance });
    const remittance = sql(
      `SELECT matched_id FROM bank_transactions WHERE matched_type = 'COD_REMITTANCE' AND amount = ${o.total - fee} ORDER BY id DESC LIMIT 1`,
    );
    check(
      'COD-9',
      'Tiền hãng nộp có ghi mã đơn vẫn mở được phiên đối soát',
      remittance !== '',
      sql('SELECT content, status, note FROM bank_transactions ORDER BY id DESC LIMIT 1'),
    );
    const lines = [{ tracking_code: o.tracking, amount: o.total, fee }];
    const wrong = await call('POST', `/admin/cod-remittances/${remittance}/confirm`, {
      token: finance,
      key: randomUUID(),
      body: { statement_file_name: 'cod.csv', lines: [{ ...lines[0], amount: o.total - 5000 }] },
    });
    check(
      'COD-5',
      'Bảng kê lệch số tiền thì không cho xác nhận',
      list.status === 200 && wrong.status >= 400,
      wrong.text,
    );
    const ok = await call('POST', `/admin/cod-remittances/${remittance}/confirm`, {
      token: finance,
      key: randomUUID(),
      body: { statement_file_name: 'cod.csv', lines },
    });
    check('COD-6', 'Bảng kê khớp thì xác nhận được', ok.status === 200, ok.text);
    await until(() => escrow(o).status === 'RELEASED');
    const e = escrow(o);
    check(
      'COD-7',
      'Khách đã nhận hàng nên ký quỹ giải ngân ngay',
      e.status === 'RELEASED' && statusOf(o) === 'COMPLETED',
      { e, order: statusOf(o) },
    );
    check(
      'COD-8',
      'Ví shop tăng đúng số ròng của đơn',
      wallet() - before === e.net,
      `${before} + ${e.net} ≠ ${wallet()}`,
    );
  },

  /** VietQR: thiếu tiền, đủ tiền, trả trùng, hoàn khoản trùng. */
  async VIETQR() {
    const o = await order('VIETQR');
    const again = await call('POST', '/me/checkout-sessions', {
      token: buyer.token,
      key: o.key,
      body: o.body,
    });
    check(
      'QR-1',
      'Bấm Đặt hàng hai lần chỉ ra một phiên',
      again.data?.id === o.session,
      again.text,
    );
    await payVietqr(o, o.total - 1000);
    check(
      'QR-2',
      'Chuyển thiếu 1.000đ: đơn vẫn chờ thanh toán',
      statusOf(o) === 'PENDING_PAYMENT',
      statusOf(o),
    );
    check(
      'QR-3',
      'Khoản chuyển thiếu nằm ở danh sách chưa khớp',
      num(
        `SELECT count(*) FROM bank_transactions WHERE status = 'UNMATCHED' AND amount = ${o.total - 1000}`,
      ) >= 1,
    );
    await payVietqr(o);
    check(
      'QR-4',
      'Chuyển đúng số tiền: đơn đã trả, tiền vào ký quỹ',
      statusOf(o) === 'PAID' && escrow(o).status === 'HELD',
      statusOf(o),
    );
    await payVietqr(o);
    const dup = (await must('GET', '/me/payment-refunds', { token: buyer.token }))[0];
    check(
      'QR-5',
      'Chuyển lần hai: có lệnh hoàn khoản trả trùng',
      dup?.purpose === 'DUPLICATE_PAYMENT' && dup.amount === o.total,
      dup,
    );
    await must('PUT', `/me/payment-refunds/${dup.id}/payout-account`, {
      token: buyer.token,
      body: { bank_code: 'VCB', account_number: '0071000006712', account_holder: 'KHACH CHAY THU' },
    });
    await transfer(`CK ${dup.code}`, dup.amount - 1, 'out');
    const still = (await must('GET', '/me/payment-refunds', { token: buyer.token }))[0].status;
    await transfer(`CK ${dup.code}`, dup.amount, 'out');
    const done = (await must('GET', '/me/payment-refunds', { token: buyer.token }))[0].status;
    check(
      'QR-6',
      'Tiền ra sai số thì chưa xong, đúng số thì hoàn tất',
      still !== done && done === 'SUCCESS',
      `${still} → ${done}`,
    );
    const before = wallet();
    await deliver(await ship(o));
    const got = await must('POST', `/me/orders/${o.id}/confirm-receipt`, { token: buyer.token });
    check(
      'QR-7',
      'Khách nhận hàng: giải ngân ngay, ví tăng đúng số ròng',
      got.escrow_released && wallet() - before === escrow(o).net,
      {
        got,
        wallet: wallet() - before,
        net: escrow(o).net,
      },
    );
    const late = await call('POST', `/me/orders/${o.id}/cancel`, {
      token: buyer.token,
      body: { reason_code: 'CHANGE_OF_MIND', note: null },
    });
    check('QR-8', 'Đơn đã xong thì không hủy được', late.status === 409, late.text);
  },

  /** VNPay: mức tối thiểu, trả tiền, hủy khi chưa giao thì hoàn đủ. */
  async VNPAY() {
    const cheap =
      sql(`SELECT v.id FROM product_variants v JOIN products p ON p.id = v.product_id WHERE p.status = 'PUBLISHED'
                       AND v.deleted_at IS NULL AND v.price < 5000 AND v.stock_count - v.reserved_count > 0 ORDER BY v.price LIMIT 1`);
    const line = await must('POST', '/me/cart/items', {
      token: buyer.token,
      body: { variant_id: Number(cheap), quantity: 1 },
    });
    const preview = await must('POST', '/me/checkout/preview', {
      token: buyer.token,
      body: { cart_item_ids: [line.item.id], address_id: buyer.address },
    });
    const vnpay = (preview.payment_methods ?? []).find((m) => m.method === 'VNPAY');
    const total = preview.summary?.grand_total ?? 0;
    check(
      'VNP-1',
      'VNPay khóa đúng khi tổng dưới 5.000đ',
      vnpay && vnpay.is_available === total >= vnpay.min_amount,
      { total, vnpay },
    );
    const o = await order('VNPAY');
    await payVnpay(o);
    check(
      'VNP-2',
      'IPN báo thành công: đơn đã trả dù khách đóng trình duyệt',
      statusOf(o) === 'PAID',
      statusOf(o),
    );
    await payVnpay(o);
    check(
      'VNP-3',
      'IPN gửi lần hai không ghi sổ thêm',
      num(
        `SELECT count(*) FROM financial_ledger WHERE order_id = ${o.id} AND account = 'ESCROW_LIABILITY' AND credit > 0`,
      ) === 1,
      sql(
        `SELECT account, debit, credit, reference_id FROM financial_ledger WHERE order_id = ${o.id}`,
      ),
    );
    const c = await call('POST', `/me/orders/${o.id}/cancel`, {
      token: buyer.token,
      body: { reason_code: 'CHANGE_OF_MIND', note: null },
    });
    check(
      'VNP-4',
      'Hủy khi chưa giao: bắt đầu hoàn tiền',
      c.status === 200 && c.data.refund_initiated === true,
      c.text,
    );
    const ok = await until(
      () =>
        sql(
          `SELECT status FROM payment_refunds WHERE amount = ${o.total} ORDER BY id DESC LIMIT 1`,
        ) === 'SUCCESS',
    );
    check(
      'VNP-5',
      'Hoàn đủ tổng khách đã trả, gồm phí ship',
      ok,
      sql('SELECT id, amount, status FROM payment_refunds ORDER BY id DESC LIMIT 3'),
    );
    const stock = sql(
      `SELECT count(*) FROM product_variants WHERE reserved_count < 0 OR stock_count < reserved_count`,
    );
    check('VNP-6', 'Hủy đơn trả lại đúng tồn kho, không âm', stock === '0', stock);
  },

  /** Trả hàng: xin thêm bằng chứng, từ chối, khiếu nại, phong tỏa, phân xử. */
  async RETURN() {
    const seller = await login(SHOP.email);
    const admin = await login(ADMIN);
    const o = await order('VNPAY', { quantity: 2 });
    await payVnpay(o);
    await deliver(await ship(o));
    const bad = await call('POST', '/uploads/presigned-urls', {
      token: buyer.token,
      body: {
        purpose: 'REFUND_EVIDENCE',
        file_name: 'a.exe',
        content_type: 'application/x-msdownload',
        content_length: 1000,
      },
    });
    check('RET-1', 'Tệp sai loại bị từ chối', bad.status >= 400 && bad.status < 500, bad.text);
    const rr = await openReturn(o, { quantity: 1 });
    check(
      'RET-2',
      'Gửi yêu cầu trả 1 trong 2 món, ký quỹ chuyển tranh chấp',
      escrow(o).status === 'DISPUTED',
      escrow(o),
    );
    const receipt = await call('POST', `/me/orders/${o.id}/confirm-receipt`, {
      token: buyer.token,
    });
    check(
      'RET-3',
      'Đang trả hàng thì không bấm Đã nhận hàng được',
      receipt.status === 409,
      receipt.text,
    );
    await must('POST', `/seller/refund-requests/${rr.id}/request-evidence`, {
      token: seller,
      body: { message: 'Quay rõ phần lỗi' },
    });
    const twice = await call('POST', `/seller/refund-requests/${rr.id}/request-evidence`, {
      token: seller,
      body: { message: 'Lần hai' },
    });
    check('RET-4', 'Shop chỉ được xin thêm bằng chứng một lần', twice.status === 409, twice.text);
    const more = await evidence(buyer.token, 'REFUND_EVIDENCE', 'image/jpeg', JPG());
    await must('POST', `/me/refund-requests/${rr.id}/evidence`, {
      token: buyer.token,
      body: { evidence: [{ object_key: more, media_type: 'IMAGE' }] },
    });
    await must('POST', `/seller/refund-requests/${rr.id}/reject`, {
      token: seller,
      body: { reason: 'Hàng nguyên vẹn khi giao' },
    });
    await must('POST', `/me/refund-requests/${rr.id}/escalate`, { token: buyer.token });
    const empty = await call('POST', `/admin/disputes/${rr.id}/resolve`, {
      token: admin,
      body: { outcome: 'REFUND_NOW' },
    });
    check('RET-5', 'Phân xử phải có biên bản', empty.status === 422, empty.text);
    const before = wallet();
    const e = escrow(o);
    const refunds = () =>
      sql(`SELECT id, amount, status FROM payment_refunds WHERE refund_request_id = ${rr.id}`);
    await must('POST', `/admin/escrows/${e.id}/freeze`, {
      token: admin,
      body: { reason: 'Nghi gian lận' },
    });
    const v = await must('POST', `/admin/disputes/${rr.id}/resolve`, {
      token: admin,
      body: { outcome: 'REFUND_NOW', verdict: 'Ảnh cho thấy lỗi thật' },
    });
    check(
      'RET-6',
      'Đang phong tỏa: ghi kết quả phân xử nhưng chưa mở lệnh hoàn (policy 9.3)',
      v.refund === null && refunds() === '',
      refunds(),
    );
    await must('POST', `/admin/escrows/${e.id}/unfreeze`, { token: admin });
    await until(() => sql(`SELECT status FROM refund_requests WHERE id = ${rr.id}`) === 'REFUNDED');
    const [, paid, state] = refunds().split('|');
    check(
      'RET-7',
      'Gỡ phong tỏa thì hoàn đúng số đã báo khi gửi yêu cầu',
      state === 'SUCCESS' && Number(paid) === v.amount,
      { paid, state, v: v.amount },
    );
    check(
      'RET-8',
      'Đơn trả một phần, phần còn lại vẫn giữ cho shop',
      statusOf(o) === 'PARTIALLY_REFUNDED',
      statusOf(o),
    );
    const rest = await call('POST', `/admin/disputes/${rr.id}/reopen`, { token: admin });
    check('RET-9', 'Đã hoàn thì không mở lại được', rest.status === 409, rest.text);
    check(
      'RET-10',
      'Chưa hết hạn khiếu nại thì ví shop chưa đổi',
      wallet() === before,
      `${before} → ${wallet()}`,
    );
  },

  /** Hãng làm mất kiện: khoản đòi, báo shop, khách được hoàn, shop vẫn nhận tiền. */
  async LOST() {
    const admin = await login(ADMIN);
    const o = await order('VNPAY');
    await payVnpay(o);
    await ship(o);
    await carrier(o, 'picked', 'transporting', 'lost');
    const row = (await call('GET', '/admin/carrier-claims?size=50', { token: admin })).data?.find(
      (r) => r.order.id === o.id,
    );
    check('LOST-1', 'Hãng báo mất: có khoản đòi chờ xác nhận', row?.claim.status, row);
    if (!row) return;
    const before = wallet();
    const key = randomUUID();
    const first = await call('POST', `/admin/carrier-claims/${row.claim.id}/confirm`, {
      token: admin,
      key,
    });
    await call('POST', `/admin/carrier-claims/${row.claim.id}/confirm`, { token: admin, key });
    check('LOST-2', 'Xác nhận thất lạc', first.status === 200, first.text);
    const refunded = await until(
      () =>
        num(`SELECT count(*) FROM payment_refunds WHERE amount = ${o.total} AND status = 'SUCCESS'
      AND id > (SELECT coalesce(max(id), 0) - 3 FROM payment_refunds)`) >= 1,
    );
    check(
      'LOST-3',
      'Khách được hoàn đủ tổng đã trả',
      refunded,
      sql('SELECT id, amount, status FROM payment_refunds ORDER BY id DESC LIMIT 3'),
    );
    await until(() => wallet() > before);
    const e = escrow(o);
    check(
      'LOST-4',
      'Shop vẫn nhận đủ số ròng, bấm hai lần chỉ trả một lần',
      wallet() - before === e.net,
      { delta: wallet() - before, e },
    );
    const m = await mail(SHOP.email, (x) => x.Text.includes(o.code) || x.Subject.includes(o.code));
    check('LOST-5', 'Shop nhận email nói rõ kiện của đơn nào bị mất', m, 'Không thấy thư');
  },

  /** Rút tiền: mã xác minh, giới hạn, bấm hai lần, duyệt, tiền ra khớp lệnh. */
  async WITHDRAW() {
    const seller = await login(SHOP.email);
    const finance = await login(FINANCE);
    if (wallet() < 150000) {
      const o = await order('VIETQR', { quantity: 1, price: 600000 });
      await payVietqr(o);
      await deliver(await ship(o));
      await must('POST', `/me/orders/${o.id}/confirm-receipt`, { token: buyer.token });
    }
    const open = sql(
      `SELECT id FROM withdrawal_requests WHERE status IN ('PENDING', 'APPROVED') LIMIT 1`,
    );
    if (open)
      await call('POST', `/admin/withdrawals/${open}/reject`, {
        token: finance,
        body: { reason: 'Dọn lần chạy trước' },
      });
    const balance = wallet();
    const noOtp = await call('POST', '/seller/withdrawals', {
      token: seller,
      key: randomUUID(),
      body: { amount: 100000 },
    });
    check(
      'WD-1',
      'Không có mã xác minh thì không tạo được lệnh',
      noOtp.status === 422 || noOtp.status === 403,
      noOtp.text,
    );
    const headers = await stepUp(seller, SHOP.email, 'WITHDRAWAL');
    const wrong = await call('POST', '/seller/withdrawals', {
      token: seller,
      key: randomUUID(),
      headers: { ...headers, 'X-OTP-Code': '000000' },
      body: { amount: 100000 },
    });
    check('WD-2', 'Mã sai bị từ chối', wrong.status === 422, wrong.text);
    const key = randomUUID();
    const [a, b] = await Promise.all(
      [1, 2].map(() =>
        call('POST', '/seller/withdrawals', {
          token: seller,
          key,
          headers,
          body: { amount: 100000 },
        }),
      ),
    );
    const made = [a, b].filter((r) => r.status === 201);
    const opened = num(`SELECT count(*) FROM withdrawal_requests WHERE status = 'PENDING'`);
    check('WD-3', 'Bấm gửi hai lần cùng lúc chỉ tạo một lệnh', made.length >= 1 && opened === 1, {
      a: a.text,
      b: b.text,
      opened,
    });
    check(
      'WD-4',
      'Lệnh chờ chỉ giữ tiền, số dư chưa trừ',
      wallet() === balance,
      `${balance} → ${wallet()}`,
    );
    const id = made[0].data.id;
    const denied = await call('POST', `/admin/withdrawals/${id}/approve`, {
      token: await login('phat.nt@genie.example'),
    });
    check('WD-5', 'Nhân viên không có quyền chi thì bị chặn', denied.status === 403, denied.text);
    const ap = await must('POST', `/admin/withdrawals/${id}/approve`, { token: finance });
    const content = ap.transfer.transfer_content;
    await transfer(content, 99000, 'out');
    check(
      'WD-6',
      'Tiền ra sai số: lệnh chưa hoàn tất',
      sql(`SELECT status FROM withdrawal_requests WHERE id = ${id}`) === 'APPROVED',
    );
    await transfer(`GENIE CHI ${content}`, 100000, 'out');
    check(
      'WD-7',
      'Tiền ra đúng số: hoàn tất, lúc này mới trừ số dư',
      wallet() === balance - 100000,
      `${balance} → ${wallet()}`,
    );
  },

  /** Sổ cái sau tất cả các luồng: mọi khối của ledger-reconciliation.sql phải rỗng. */
  async LEDGER() {
    const file = readFileSync(
      fileURLToPath(new URL('../sql/ledger-reconciliation.sql', import.meta.url)),
      'utf8',
    );
    const blocks = file
      .split(/;[ \t]*(?:--.*)?\r?\n/)
      .map((b) => b.trim())
      .filter((b) => /select/i.test(b));
    blocks.forEach((b, i) => {
      const title = b.match(/^--\s*(\d+\..*)$/m)?.[1] ?? `Khối ${i + 1}`;
      const rows = sql(`${b};`);
      check(`SO-${i + 1}`, title, rows === '', rows);
    });
    check(
      'SO-N',
      'Tổng Nợ bằng tổng Có',
      num('SELECT sum(debit) - sum(credit) FROM financial_ledger') === 0,
    );
    const r = await must('POST', '/admin/ledger-reconciliation', { token: await login(FINANCE) });
    const clean =
      !r.hash_mismatch_vendors.length &&
      !r.sum_mismatch_vendors.length &&
      !r.unbalanced_references.length;
    check(
      'SO-J',
      'Phép đối soát hằng đêm của hệ thống cũng không thấy ví hay bút toán lệch',
      clean,
      r,
    );
    if (Object.keys(r.findings ?? {}).length)
      console.log(`     Ghi chú, việc chờ người xử lý: ${JSON.stringify(r.findings)}`);
  },
};

buyer = await newBuyer();
for (const [name, run] of Object.entries(flows)) {
  if (only.length && !only.includes(name)) continue;
  console.log(`\n== ${name}`);
  try {
    await run();
  } catch (e) {
    check(`${name}-DỪNG`, 'Luồng dừng giữa chừng', false, String(e.message));
  }
}
const failed = results.filter((r) => !r.ok);
console.log(
  `\n${results.length - failed.length}/${results.length} phép kiểm đạt${failed.length ? `; sai: ${failed.map((r) => r.id).join(', ')}` : ''}`,
);
process.exit(failed.length ? 1 : 0);
