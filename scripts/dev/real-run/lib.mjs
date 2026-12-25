// Hàm dùng chung của scripts/dev/real-run.mjs: gọi API, đọc thư, truy vấn CSDL thử, nhân vật và các bước mua bán.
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
export const PASSWORD = 'Genie@123';
// Mỗi lần chạy là một khách khác nhau, để không chạm giới hạn đăng nhập của lần chạy trước.
export const VISITOR = `203.0.113.${1 + Math.floor(Math.random() * 250)}`;
export const results = [];

export const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
export const sql = (q) =>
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
export const num = (q) => Number(sql(q) || 0);

export function check(id, name, ok, detail = '') {
  results.push({ id, ok: Boolean(ok) });
  console.log(
    `${ok ? '☑' : '☒'} ${id}  ${name}${ok ? '' : `\n     ${typeof detail === 'string' ? detail : JSON.stringify(detail)}`}`,
  );
}

export async function call(method, path, { token, body, key, headers = {}, raw } = {}) {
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
export async function must(method, path, opts) {
  const r = await call(method, path, opts);
  if (r.status >= 300)
    throw new Error(`${method} ${path} → ${r.status} ${r.code}: ${r.text.slice(0, 400)}`);
  return r.data;
}

export const tokens = new Map();
export async function login(email) {
  if (!tokens.has(email)) {
    tokens.set(
      email,
      (await must('POST', '/auth/sessions', { body: { email, password: PASSWORD } })).access_token,
    );
  }
  return tokens.get(email);
}

/** Thư mới nhất gửi tới một địa chỉ (chờ tối đa 15 giây vì thư gửi trên luồng khác). */
export async function mail(to, test = () => true) {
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
export const otpIn = (m) => m?.Text.match(/\b\d{6}\b/)?.[0];

export async function stepUp(token, email, purpose) {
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
export const SHOP = { email: 'mai.tran@gmail.com', id: 1 }; // TechZone: đã có tài khoản nhận tiền được xác nhận
export const ADMIN = 'yen.dh@genie.example';
export const FINANCE = 'linh.tm@genie.example';
/** Khách của lần chạy này, tạo mới ở đầu script. */
export const ctx = { buyer: null };

/** Mã tỉnh, phường tra theo tên: danh mục mẫu và danh mục GHN thật dùng mã khác nhau. Không thấy phường thì lấy phường đầu tiên. */
export async function place(province = 'Hồ Chí Minh', ward = 'Bến Thành') {
  const p = (await must('GET', '/public/regions/provinces')).find((x) => x.name.includes(province));
  const wards = await must('GET', `/public/regions/provinces/${p.id}/wards`);
  return {
    province_id: p.id,
    ward_code: String((wards.find((w) => w.name.includes(ward)) ?? wards[0]).code),
  };
}

export async function newBuyer() {
  const email = `khach.${randomUUID().slice(0, 12)}@example.com`;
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
      ...(await place()),
      address_line: '1 Lê Lợi',
      label: 'HOME',
      is_default: true,
    },
  });
  tokens.set(email, s.access_token);
  return { email, token: s.access_token, address: address.id };
}

/** Biến thể đang bán, còn hàng, giá gần {@code price} nhất của shop thử. */
export const variantNear = (price, minStock = 5) =>
  sql(`SELECT v.id FROM product_variants v JOIN products p ON p.id = v.product_id JOIN vendor_profiles s ON s.user_id = p.vendor_id
       WHERE s.id = ${SHOP.id} AND p.status = 'PUBLISHED' AND v.deleted_at IS NULL AND v.stock_count - v.reserved_count >= ${minStock}
       ORDER BY abs(v.price - ${price}) LIMIT 1`);

export async function order(
  method,
  {
    quantity = 1,
    price = 300000,
    key = randomUUID(),
    variant,
    buyer = ctx.buyer,
    vouchers,
    use_coins,
  } = {},
) {
  const { token } = buyer;
  const added = await must('POST', '/me/cart/items', {
    token,
    body: { variant_id: variant ?? Number(variantNear(price)), quantity },
  });
  const body = {
    cart_item_ids: [added.item.id],
    address_id: buyer.address,
    payment_method: method,
    return_url: 'http://localhost:4321/checkout/result',
    vouchers: vouchers ?? {
      platform_voucher_id: null,
      freeship_voucher_id: null,
      shop_vouchers: [],
    },
    ...(use_coins ? { use_coins } : {}),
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

export const transfer = (content, amount, type = 'in') =>
  must('POST', '/dev/payments/sepay/transfers', {
    body: { content, amount, transfer_type: type },
  }).catch(async () => {
    // Công cụ dev trả thẳng kết quả khớp, không bọc trong vỏ data.
    throw new Error('Không gọi được công cụ giả lập SePay (PAYMENT_MODE phải là stub).');
  });
export const payVietqr = (o, amount = o.total) =>
  transfer(`GENIE ${o.payment.vietqr.transfer_content}`, amount);
export const payVnpay = async (o) => {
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
export async function ship(o) {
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
export async function carrier(o, ...statuses) {
  for (const Status of statuses) {
    const r = await call('POST', `/shipping/ghn/webhook/${GHN_SECRET}`, {
      body: { OrderCode: o.tracking, Status, Time: new Date().toISOString() },
    });
    if (r.status >= 300) throw new Error(`Webhook ${Status} → ${r.status} ${r.text.slice(0, 200)}`);
    await sleep(60);
  }
  return o;
}
export const deliver = (o) => carrier(o, 'picked', 'transporting', 'delivering', 'delivered');

export const statusOf = (o) => sql(`SELECT status FROM orders WHERE id = ${o.id}`);
export const escrow = (o) => {
  const [id, status, net, commission] = sql(
    `SELECT id, status, net_amount, commission_fee FROM escrow_ledgers WHERE order_id = ${o.id}`,
  ).split('|');
  return { id: Number(id), status, net: Number(net), commission: Number(commission) };
};
export const wallet = () =>
  num(
    `SELECT balance FROM vendor_wallets WHERE vendor_id = (SELECT user_id FROM vendor_profiles WHERE id = ${SHOP.id})`,
  );
export const until = async (f, ms = 8000) => {
  for (const end = Date.now() + ms; Date.now() < end; await sleep(200)) if (await f()) return true;
  return false;
};

export async function evidence(token, purpose, type, bytes) {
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
export const JPG = () =>
  readFileSync(fileURLToPath(new URL('../../seed/excel/assets/8153c26f.jpg', import.meta.url)));
/** Khung MP4 tối thiểu (hộp ftyp): đủ để kho tệp và phép kiểm chữ ký tệp nhận là video. */
export const MP4 = () =>
  Buffer.concat([
    Buffer.from([0, 0, 0, 24]),
    Buffer.from('ftypisom'),
    Buffer.from([0, 0, 2, 0]),
    Buffer.from('isomiso2'),
    Buffer.alloc(2048),
  ]);

export async function openReturn(
  o,
  { type = 'REFUND_ONLY', reason = 'DEFECTIVE', quantity = 1 } = {},
) {
  const token = ctx.buyer.token;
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
