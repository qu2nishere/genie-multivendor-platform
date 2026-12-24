// Các luồng tiền trọn vòng và phép đối soát sổ cái (plan 2026-12-23 quét toàn diện N10.03, K01, K02, K05, K06).
import { randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import {
  sql,
  num,
  check,
  call,
  must,
  login,
  mail,
  stepUp,
  SHOP,
  ADMIN,
  FINANCE,
  ctx,
  order,
  transfer,
  payVietqr,
  payVnpay,
  ship,
  carrier,
  deliver,
  statusOf,
  escrow,
  wallet,
  until,
  evidence,
  JPG,
  openReturn,
} from './lib.mjs';

export const moneyFlows = {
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
    const got = await call('POST', `/me/orders/${o.id}/confirm-receipt`, {
      token: ctx.buyer.token,
    });
    check(
      'COD-2',
      'Khách bấm Đã nhận hàng khi hãng chưa nộp tiền',
      got.status === 200 && got.data.escrow_released === false,
      got.text,
    );
    const item = (await must('GET', `/me/orders/${o.id}`, { token: ctx.buyer.token })).items[0];
    const review = await call('POST', '/me/reviews', {
      token: ctx.buyer.token,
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
      token: ctx.buyer.token,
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
    const dup = (await must('GET', '/me/payment-refunds', { token: ctx.buyer.token }))[0];
    check(
      'QR-5',
      'Chuyển lần hai: có lệnh hoàn khoản trả trùng',
      dup?.purpose === 'DUPLICATE_PAYMENT' && dup.amount === o.total,
      dup,
    );
    await must('PUT', `/me/payment-refunds/${dup.id}/payout-account`, {
      token: ctx.buyer.token,
      body: { bank_code: 'VCB', account_number: '0071000006712', account_holder: 'KHACH CHAY THU' },
    });
    await transfer(`CK ${dup.code}`, dup.amount - 1, 'out');
    const still = (await must('GET', '/me/payment-refunds', { token: ctx.buyer.token }))[0].status;
    await transfer(`CK ${dup.code}`, dup.amount, 'out');
    const done = (await must('GET', '/me/payment-refunds', { token: ctx.buyer.token }))[0].status;
    check(
      'QR-6',
      'Tiền ra sai số thì chưa xong, đúng số thì hoàn tất',
      still !== done && done === 'SUCCESS',
      `${still} → ${done}`,
    );
    const before = wallet();
    await deliver(await ship(o));
    const got = await must('POST', `/me/orders/${o.id}/confirm-receipt`, {
      token: ctx.buyer.token,
    });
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
      token: ctx.buyer.token,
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
      token: ctx.buyer.token,
      body: { variant_id: Number(cheap), quantity: 1 },
    });
    const preview = await must('POST', '/me/checkout/preview', {
      token: ctx.buyer.token,
      body: { cart_item_ids: [line.item.id], address_id: ctx.buyer.address },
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
      token: ctx.buyer.token,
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
      token: ctx.buyer.token,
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
      token: ctx.buyer.token,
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
    const more = await evidence(ctx.buyer.token, 'REFUND_EVIDENCE', 'image/jpeg', JPG());
    await must('POST', `/me/refund-requests/${rr.id}/evidence`, {
      token: ctx.buyer.token,
      body: { evidence: [{ object_key: more, media_type: 'IMAGE' }] },
    });
    await must('POST', `/seller/refund-requests/${rr.id}/reject`, {
      token: seller,
      body: { reason: 'Hàng nguyên vẹn khi giao' },
    });
    await must('POST', `/me/refund-requests/${rr.id}/escalate`, { token: ctx.buyer.token });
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
      await must('POST', `/me/orders/${o.id}/confirm-receipt`, { token: ctx.buyer.token });
    }
    const open = sql(
      `SELECT id FROM withdrawal_requests WHERE status IN ('PENDING', 'APPROVED') LIMIT 1`,
    );
    if (open)
      await call('POST', `/admin/withdrawals/${open}/reject`, {
        token: finance,
        body: { reason_code: 'OTHER', note: 'Dọn lần chạy trước' },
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

  /** Giới hạn khi rút và từ chối lệnh. Mỗi ca cần một mã xác minh, mỗi phút chỉ xin được một: chạy khoảng ba phút. */
  async WITHDRAW_LIMITS() {
    const seller = await login(SHOP.email);
    const finance = await login(FINANCE);
    const balance = wallet();
    const ask = async (amount) =>
      call('POST', '/seller/withdrawals', {
        token: seller,
        key: randomUUID(),
        headers: await stepUp(seller, SHOP.email, 'WITHDRAWAL'),
        body: { amount },
      });
    const small = await ask(99999);
    check('WL-1', 'Rút 99.999đ: dưới mức tối thiểu', small.code === 'GNE-WAL-4221', small.text);
    const big = await ask(balance + 1);
    check('WL-2', 'Rút quá số dư một đồng: từ chối', big.code === 'GNE-WAL-4001', big.text);
    const made = await ask(100000);
    const second = await call('POST', '/seller/withdrawals', {
      token: seller,
      key: randomUUID(),
      body: { amount: 100000 },
    });
    const held = num(
      `SELECT pending_withdrawal FROM vendor_wallets w JOIN vendor_profiles v ON v.user_id = w.vendor_id WHERE v.id = ${SHOP.id}`,
    );
    check(
      'WL-3',
      'Lệnh hợp lệ giữ tiền trong ví, lệnh thứ hai không có mã thì không tạo được',
      made.status === 201 && held === 100000 && second.status >= 400,
      made.text,
    );
    await must('POST', `/admin/withdrawals/${made.data.id}/reject`, {
      token: finance,
      body: { reason_code: 'ACCOUNT_MISMATCH', note: 'Sai tên chủ tài khoản' },
    });
    const letter = await mail(SHOP.email, (m) => m.Text.includes('Sai tên chủ tài khoản'));
    const freed = num(
      `SELECT pending_withdrawal FROM vendor_wallets w JOIN vendor_profiles v ON v.user_id = w.vendor_id WHERE v.id = ${SHOP.id}`,
    );
    check(
      'WL-4',
      'Từ chối: nhả tiền đang giữ, số dư nguyên, shop nhận lý do qua thư',
      freed === 0 && wallet() === balance && letter,
      { freed, now: wallet(), balance, letter: Boolean(letter) },
    );
    const late = await call('POST', `/admin/withdrawals/${made.data.id}/approve`, {
      token: finance,
    });
    check('WL-5', 'Đã từ chối thì không duyệt lại được', late.status === 409, late.text);
  },

  /** Sổ cái sau tất cả các luồng: mọi khối của ledger-reconciliation.sql phải rỗng. */
  async LEDGER() {
    const file = readFileSync(
      fileURLToPath(new URL('../../sql/ledger-reconciliation.sql', import.meta.url)),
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
