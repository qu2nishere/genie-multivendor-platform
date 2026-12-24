// Cổng thanh toán thật: trả tiền trên trang VNPay sandbox bằng trình duyệt, gọi webhook SePay đúng dạng
// (plan 2026-12-23 quét toàn diện K01, K02). Cần PAYMENT_MODE=http; máy không có địa chỉ công khai nên script chuyển
// nguyên tham số VNPay đã ký ở Return URL sang đường IPN, đúng như máy chủ VNPay sẽ gọi.
import { randomUUID } from 'node:crypto';
import { createRequire } from 'node:module';
import {
  FINANCE,
  call,
  check,
  ctx,
  deliver,
  escrow,
  login,
  must,
  num,
  order,
  ship,
  sleep,
  sql,
  statusOf,
  until,
} from './lib.mjs';

const { BASE, SEPAY_KEY } = process.env;
// Thẻ thử VNPay công bố cho mọi website sandbox, không phải thẻ thật.
const CARDS = {
  ok: ['9704198526191432198', 'NGUYEN VAN A', '07/15'],
  poor: ['9704195798459170488', 'NGUYEN VAN A', '07/15'],
};
const OTP = '123456';

let browser;
async function chromium() {
  if (!browser) {
    const web = createRequire(new URL('../../../web/package.json', import.meta.url));
    browser = await web('@playwright/test').chromium.launch();
  }
  return browser;
}

/** Trả tiền trên trang VNPay; trả về địa chỉ quay lại đã ký, hoặc {@code null} kèm chữ trên trang khi cổng không cho đi tiếp. */
async function atGateway(url, action) {
  const page = await (await chromium()).newPage();
  page.setDefaultTimeout(20000);
  let back = null;
  // Chặn lượt quay về: giống khách đóng trình duyệt ngay sau khi trả tiền.
  await page.route('**/api/v1/payments/vnpay/return**', (r) => {
    back = r.request().url();
    return r.abort();
  });
  try {
    await page.goto(url, { waitUntil: 'networkidle' });
    await page.getByText('Thẻ nội địa và tài khoản ngân hàng').first().click();
    await page.locator('[id*="NCB"]').first().click();
    await page.locator('#card_number_mask').waitFor();
    if (action === 'cancel') {
      await page.getByText('Hủy thanh toán').first().click();
      await page.getByText('Xác nhận hủy').click();
    } else {
      const [number, holder, issued] = CARDS[action];
      await page.locator('#card_number_mask').pressSequentially(number);
      await page.locator('#cardHolder').fill(holder);
      await page.locator('#cardDate').pressSequentially(issued.replace('/', ''));
      await page.getByText('Tiếp tục', { exact: true }).first().click();
      const agree = page.getByText(/Đồng ý & Tiếp tục/).first();
      await agree.waitFor({ timeout: 8000 }).catch(() => {});
      if (await agree.isVisible().catch(() => false)) await agree.click();
      const otp = page.locator('#otpvalue, input[name="otpvalue"]').first();
      await otp.waitFor({ timeout: 12000 }).catch(() => {});
      if (await otp.isVisible().catch(() => false)) {
        await otp.fill(OTP);
        await page.getByText('Thanh toán', { exact: true }).last().click();
      }
    }
    for (let i = 0; i < 60 && !back; i++) await sleep(250);
    const text = (await page.innerText('body').catch(() => '')).replace(/\s+/g, ' ').slice(0, 300);
    return { back, text };
  } finally {
    if (process.env.SHOTS)
      await page.screenshot({ path: `${process.env.SHOTS}/vnpay-${action}-${Date.now()}.png` });
    await page.close();
  }
}

const params = (back) => new URL(back).searchParams;
/** Gửi tham số VNPay đã ký tới đường IPN; {@code change} sửa vài trường để thử giả mạo. */
async function ipn(back, change = {}) {
  const p = new URLSearchParams(params(back));
  for (const [k, v] of Object.entries(change)) p.set(k, v);
  return (await fetch(`${BASE}/api/v1/payments/vnpay/ipn?${p}`)).json();
}
const retry = (o, method) =>
  must('POST', `/me/checkout-sessions/${o.session}/payments`, {
    token: ctx.buyer.token,
    key: randomUUID(),
    body: { payment_method: method, return_url: 'http://localhost:4321/checkout/result' },
  });
const lastTx = (o) =>
  sql(
    `SELECT status, webhook_payload FROM payment_transactions WHERE checkout_session_id = ${o.session} ORDER BY id DESC LIMIT 1`,
  );

let bankId = Date.now() % 1e9;
/** Biến động số dư đúng dạng SePay gửi. */
const webhook = (content, amount, { type = 'in', key = SEPAY_KEY, id = ++bankId } = {}) =>
  call('POST', '/payments/sepay/webhook', {
    headers: { Authorization: `Apikey ${key}` },
    body: {
      id,
      gateway: 'MBBank',
      transactionDate: '2026-12-24 10:00:00',
      accountNumber: '0001234567890',
      content,
      transferType: type,
      transferAmount: amount,
      referenceCode: `FT${id}`,
    },
  });
const bank = (amount) =>
  sql(
    `SELECT status, coalesce(note, '') FROM bank_transactions WHERE amount = ${amount} ORDER BY id DESC LIMIT 1`,
  );

export const gatewayFlows = {
  /** Trang VNPay sandbox thật: trả tiền, IPN, thẻ không đủ tiền, hủy, trả lại lần nữa, hoàn tiền. */
  async VNPAY_SANDBOX() {
    try {
      const o = await order('VNPAY');
      const paid = await atGateway(o.payment.payment_url, 'ok');
      check(
        'VS-1',
        'Trả bằng thẻ thử trên trang VNPay',
        paid.back && params(paid.back).get('vnp_ResponseCode') === '00',
        paid,
      );
      check(
        'VS-2',
        'Khách đóng trình duyệt trước khi quay về: đơn còn chờ',
        statusOf(o) === 'PENDING_PAYMENT',
        statusOf(o),
      );
      const forged = await ipn(paid.back, { vnp_Amount: '100' });
      check(
        'VS-3',
        'Tin báo bị sửa số tiền: từ chối vì sai chữ ký',
        forged.RspCode === '97' && statusOf(o) === 'PENDING_PAYMENT',
        forged,
      );
      const first = await ipn(paid.back);
      check(
        'VS-4',
        'Tin báo của VNPay tới: đơn đã trả, tiền vào ký quỹ',
        first.RspCode === '00' && statusOf(o) === 'PAID' && escrow(o).status === 'HELD',
        first,
      );
      const again = await ipn(paid.back);
      check(
        'VS-5',
        'Tin báo gửi lại: chỉ ghi sổ một lần',
        again.RspCode === '02' &&
          num(
            `SELECT count(*) FROM financial_ledger WHERE order_id = ${o.id} AND account = 'ESCROW_LIABILITY' AND credit > 0`,
          ) === 1,
        again,
      );

      const p = await order('VNPAY');
      const poor = await atGateway(p.payment.payment_url, 'poor');
      if (poor.back) await ipn(poor.back);
      console.log(
        `     thẻ không đủ tiền → ${poor.back ? params(poor.back).get('vnp_ResponseCode') : poor.text}`,
      );
      check(
        'VS-6',
        'Thẻ không đủ tiền: đơn không bị tính là đã trả',
        statusOf(p) === 'PENDING_PAYMENT',
        lastTx(p),
      );
      const second = await retry(p, 'VNPAY');
      const cancelled = await atGateway(second.payment.payment_url, 'cancel');
      const code = cancelled.back && params(cancelled.back).get('vnp_ResponseCode');
      if (cancelled.back) await ipn(cancelled.back);
      check(
        'VS-7',
        'Trả lại lần hai rồi bấm Hủy trên trang VNPay: vẫn chờ',
        code === '24' && statusOf(p) === 'PENDING_PAYMENT',
        cancelled,
      );
      const third = await retry(p, 'VNPAY');
      const done = await atGateway(third.payment.payment_url, 'ok');
      await ipn(done.back);
      check(
        'VS-8',
        'Lần ba trả được: đơn đã trả đúng một lần',
        statusOf(p) === 'PAID' && escrow(p).status === 'HELD',
        statusOf(p),
      );

      await must('POST', `/me/orders/${p.id}/cancel`, {
        token: ctx.buyer.token,
        body: { reason_code: 'CHANGE_OF_MIND', note: null },
      });
      const refund = () =>
        sql(`SELECT r.status, r.method, r.attempts, coalesce(r.failure_reason, ''), coalesce(r.gateway_refund_id, '')
          FROM payment_refunds r JOIN payment_transactions t ON t.id IN (r.payment_transaction_id, r.source_payment_transaction_id)
          WHERE t.checkout_session_id = ${p.session} ORDER BY r.id DESC LIMIT 1`);
      await until(() => /^(SUCCESS|FAILED|MANUAL)/.test(refund()), 20000);
      console.log(`     hoàn tiền qua API VNPay → ${refund()}`);
      // Sandbox có thể từ chối hoàn (chốt QK5): khi đó lệnh phải còn mở để nhân viên hoàn tay, không được báo đã hoàn.
      check(
        'VS-9',
        'Hủy đơn đã trả: có lệnh hoàn, kết quả đúng với phản hồi của VNPay',
        refund() !== '',
        refund(),
      );
    } finally {
      await browser?.close();
      browser = undefined;
    }
  },

  /** Webhook SePay đúng dạng thật. Cần PAYMENT_MODE=http và SEPAY_KEY trùng SEPAY_API_KEY của backend. */
  async SEPAY_WEBHOOK() {
    if (!SEPAY_KEY) throw new Error('Thiếu SEPAY_KEY (trùng SEPAY_API_KEY của backend)');
    const o = await order('VIETQR');
    const content = o.payment.vietqr.transfer_content;
    const stranger = await webhook(content, o.total, { key: 'sai-khoa' });
    check(
      'SE-1',
      'Sai khóa webhook: 401, không ghi gì',
      stranger.status === 401 && statusOf(o) === 'PENDING_PAYMENT',
      stranger.text,
    );
    await webhook(content, o.total - 1111);
    check(
      'SE-2',
      'Chuyển thiếu: đơn vẫn chờ, khoản nằm ở danh sách chưa khớp',
      statusOf(o) === 'PENDING_PAYMENT' && bank(o.total - 1111).startsWith('UNMATCHED'),
      bank(o.total - 1111),
    );
    await webhook('CHUYEN KHOAN KHONG GHI MA', 123457);
    check(
      'SE-3',
      'Sai nội dung: chưa khớp, không gán bừa cho đơn nào',
      bank(123457).startsWith('UNMATCHED'),
      bank(123457),
    );
    const id = ++bankId;
    await webhook(`MBVCB.123456.${content}.CT tu 0071000 toi 000123`, o.total, { id });
    check(
      'SE-4',
      'Đúng số tiền, nội dung kẹp giữa chữ của ngân hàng: đơn đã trả',
      statusOf(o) === 'PAID',
      bank(o.total),
    );
    const twice = await webhook(content, o.total, { id });
    check(
      'SE-5',
      'SePay gửi lại cùng mã biến động: không ghi thêm',
      twice.status === 200 &&
        num(`SELECT count(*) FROM bank_transactions WHERE sepay_id = '${id}'`) === 1,
      twice.text,
    );
    const late = await order('VIETQR');
    await must('POST', `/me/orders/${late.id}/cancel`, {
      token: ctx.buyer.token,
      body: { reason_code: 'CHANGE_OF_MIND', note: null },
    });
    await webhook(late.payment.vietqr.transfer_content, late.total);
    const owed = (await must('GET', '/me/payment-refunds', { token: ctx.buyer.token }))[0];
    check(
      'SE-6',
      'Chuyển sau khi đơn đã hủy: đơn không sống lại, khách có lệnh hoàn',
      /CANCEL/.test(statusOf(late)) && owed?.amount === late.total,
      { s: statusOf(late), owed },
    );

    const wrong = await order('VIETQR');
    await webhook('KHACH QUEN GHI NOI DUNG', wrong.total);
    const row = Number(
      sql(
        `SELECT id FROM bank_transactions WHERE amount = ${wrong.total} AND status = 'UNMATCHED' ORDER BY id DESC LIMIT 1`,
      ),
    );
    const denied = await call('POST', `/admin/bank-transactions/${row}/rematch`, {
      token: await login('phat.nt@genie.example'),
      key: randomUUID(),
      body: {},
    });
    const again = await call('POST', `/admin/bank-transactions/${row}/rematch`, {
      token: await login(FINANCE),
      key: randomUUID(),
      body: {},
    });
    check(
      'SE-7',
      'Khớp lại ở màn Giao dịch ngân hàng: thiếu quyền bị chặn, không có mã thì vẫn chưa khớp',
      denied.status === 403 && again.status < 500 && statusOf(wrong) === 'PENDING_PAYMENT',
      again.text,
    );
    await deliver(await ship(o));
    check(
      'SE-8',
      'Đơn trả bằng chuyển khoản đi tiếp tới giao xong',
      statusOf(o) === 'DELIVERED',
      statusOf(o),
    );
  },
};
