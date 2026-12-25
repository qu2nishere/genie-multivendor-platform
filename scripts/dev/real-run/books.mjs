// Trả nhầm cách, kiện tìm lại được và tất toán với bên ngoài (plan 2026-12-23 quét toàn diện K08.05; kich-ban-so-cai.md).
import { randomUUID } from 'node:crypto';
import {
  ADMIN,
  call,
  carrier,
  check,
  ctx,
  deliver,
  escrow,
  FINANCE,
  login,
  must,
  num,
  openReturn,
  order,
  payVietqr,
  payVnpay,
  ship,
  sql,
  statusOf,
  transfer,
  until,
  variantNear,
  wallet,
} from './lib.mjs';

const balance = (account) =>
  num(`SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE account = '${account}'`);
const posted = (code, account) =>
  num(
    `SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE reference_id = '${code}' AND account = '${account}'`,
  );
/** Tiền vào không khớp đơn nào; trả id giao dịch ngân hàng. */
const moneyIn = async (amount, label) => {
  const content = `${label} ${randomUUID().slice(0, 8)}`;
  await transfer(content, amount);
  return num(`SELECT id FROM bank_transactions WHERE content = '${content}'`);
};
const switchTo = (o, method) =>
  must('POST', `/me/checkout-sessions/${o.session}/payments`, {
    token: ctx.buyer.token,
    key: randomUUID(),
    body: { payment_method: method, return_url: o.body.return_url },
  });
const lastRefund = async () =>
  (await must('GET', '/me/payment-refunds', { token: ctx.buyer.token }))[0];
const claimOf = async (token, o) =>
  (await call('GET', '/admin/carrier-claims?size=50', { token })).data?.find(
    (r) => r.order.id === o.id,
  )?.claim;
const lostOrder = async (admin, price) => {
  const o = await order('VNPAY', { price });
  await payVnpay(o);
  await ship(o);
  await carrier(o, 'picked', 'transporting', 'lost');
  return { o, claim: await claimOf(admin, o) };
};

export const booksFlows = {
  /** Khách im lặng quá 7 ngày. Cần GENIE_ORDER_AUTO_COMPLETE_CRON chạy dày (e2e.env.example); bản thật chạy mỗi giờ. */
  async AUTO_COMPLETE() {
    const due = await order('VNPAY');
    await payVnpay(due);
    await deliver(await ship(due));
    const early = await order('VNPAY');
    await payVnpay(early);
    await deliver(await ship(early));
    const unpaid = await deliver(await ship(await order('COD')));
    const returning = await order('VNPAY');
    await payVnpay(returning);
    await deliver(await ship(returning));
    await openReturn(returning);
    const back = (o, days) => {
      sql(
        `UPDATE orders SET delivered_at = delivered_at - interval '${days}' WHERE id = ${o.id}; UPDATE escrow_ledgers SET release_eligible_at = release_eligible_at - interval '${days}' WHERE order_id = ${o.id}`,
      );
    };
    back(early, '6 days 23 hours');
    back(unpaid, '8 days');
    back(returning, '8 days');
    const before = wallet();
    back(due, '7 days 1 minute');
    const done = await until(() => statusOf(due) === 'COMPLETED', 20000);
    await until(() => wallet() > before);
    const e = escrow(due);
    check(
      'TD7-1',
      'Quá 7 ngày khách không bấm gì: đơn tự hoàn tất, ví shop tăng đúng số ròng',
      done && e.status === 'RELEASED' && wallet() - before === e.net,
      { done, e, delta: wallet() - before },
    );
    check('TD7-2', 'Còn thiếu một giờ thì chưa', statusOf(early) === 'DELIVERED', statusOf(early));
    check(
      'TD7-3',
      'Đơn COD hãng chưa nộp tiền thì chưa hoàn tất, chưa trả shop',
      statusOf(unpaid) === 'DELIVERED' && escrow(unpaid).status === 'PENDING_FUNDING',
      [statusOf(unpaid), escrow(unpaid)],
    );
    check(
      'TD7-4',
      'Đơn đang trả hàng thì không tự hoàn tất',
      statusOf(returning) !== 'COMPLETED' && escrow(returning).status !== 'RELEASED',
      [statusOf(returning), escrow(returning)],
    );
  },

  /** Khách đổi cách trả rồi vẫn trả vào lần trước: tiền không mất, đơn không bị tính hai lần. */
  async SWITCH() {
    const a = await order('VIETQR');
    await switchTo(a, 'VNPAY');
    await payVietqr(a);
    const back = await lastRefund();
    check(
      'SW-1',
      'Đổi VietQR sang VNPay rồi chuyển vào mã cũ: đơn vẫn chờ VNPay, có lệnh hoàn',
      statusOf(a) === 'PENDING_PAYMENT' && back?.amount === a.total,
      { status: statusOf(a), back },
    );

    const b = await order('VNPAY');
    await switchTo(b, 'COD');
    const cod = statusOf(b);
    await payVnpay(b);
    const vnp = await lastRefund();
    check(
      'SW-2',
      'Đổi VNPay sang COD rồi vẫn trả ở trang cũ: đơn COD giữ nguyên, VNPay được hoàn',
      statusOf(b) === cod &&
        sql(`SELECT payment_method FROM orders WHERE id = ${b.id}`) === 'COD' &&
        vnp?.amount === b.total &&
        vnp.id !== back?.id,
      { cod, now: statusOf(b), vnp },
    );

    const c = await order('VIETQR');
    await payVietqr(c);
    await payVietqr(c, 77000);
    const odd = await lastRefund();
    check(
      'SW-3',
      'Đã trả xong, chuyển thêm số tiền khác vào mã cũ: hoàn đúng số vừa chuyển',
      statusOf(c) === 'PAID' && odd?.amount === 77000,
      { status: statusOf(c), odd },
    );
  },

  async SETTLE() {
    const [admin, finance] = [await login(ADMIN), await login(FINANCE)];
    const settle = (body, token = finance) =>
      call('POST', '/admin/settlements', { token, key: randomUUID(), body });

    // Hãng báo mất rồi tìm lại được
    const found = await lostOrder(admin, 200000);
    const noNote = await call('POST', `/admin/carrier-claims/${found.claim.id}/dismiss`, {
      token: admin,
      key: randomUUID(),
      body: {},
    });
    await must('POST', `/admin/carrier-claims/${found.claim.id}/dismiss`, {
      token: admin,
      key: randomUUID(),
      body: { note: 'Hãng tìm thấy ở kho trung chuyển' },
    });
    await carrier(found.o, 'delivering', 'delivered');
    check(
      'TT-1',
      'Hãng tìm lại được kiện: bỏ qua khoản đòi phải có lý do, đơn đi tiếp tới đã giao',
      noNote.status === 422 && statusOf(found.o) === 'DELIVERED',
      { noNote: noNote.text, status: statusOf(found.o) },
    );

    // VNPay chuyển tiền về
    const gross = found.o.total;
    const tx = await moneyIn(gross - 3000, 'VNPAY CHUYEN TIEN');
    const clearing = balance('GATEWAY_CLEARING');
    const over = await settle({
      kind: 'GATEWAY_PAYOUT',
      bank_transaction_id: tx,
      gross_amount: clearing + 1,
    });
    const pay = await settle({
      kind: 'GATEWAY_PAYOUT',
      bank_transaction_id: tx,
      gross_amount: gross,
    });
    const twice = await settle({
      kind: 'GATEWAY_PAYOUT',
      bank_transaction_id: tx,
      gross_amount: gross,
    });
    check(
      'TT-2',
      'VNPay chuyển tiền về: quá số đang chờ thì từ chối, phần chênh vào phí cổng, không dùng lại giao dịch',
      over.code === 'GNE-PAY-4222' &&
        pay.data?.status === 'POSTED' &&
        posted(pay.data.code, 'GATEWAY_FEE_EXPENSE') === 3000 &&
        balance('GATEWAY_CLEARING') === clearing - gross &&
        twice.code === 'GNE-PAY-4096',
      [over.text, pay.text, twice.text],
    );

    // Trả phí ship cho hãng
    const shipped = await order('VNPAY');
    await payVnpay(shipped);
    await deliver(await ship(shipped));
    await must('POST', `/me/orders/${shipped.id}/confirm-receipt`, { token: ctx.buyer.token });
    const payables = () =>
      must('GET', '/admin/settlements/carrier-payables?carrier=GHN', { token: finance });
    const owed = (await payables()).find((p) => p.order_id === shipped.id)?.owed;
    const slip = await settle({
      kind: 'CARRIER_PAYMENT',
      carrier: 'GHN',
      order_ids: [shipped.id],
      invoice_amount: owed + 2000,
    });
    const state = () =>
      sql(`SELECT status FROM ledger_settlements WHERE id = ${slip.data?.id ?? 0}`);
    await transfer(`CK TRST${slip.data?.id}`, owed, 'out');
    const wrong = state();
    await transfer(`CK TRST${slip.data?.id}`, owed + 2000, 'out');
    check(
      'TT-3',
      'Trả phí ship cho hãng: tiền ra sai số thì phiếu còn chờ, đúng số thì ghi sổ, hết nợ đơn đó',
      wrong === 'PENDING' &&
        state() === 'POSTED' &&
        posted(slip.data.code, 'SHIPPING_PAYABLE') === owed &&
        !(await payables()).some((p) => p.order_id === shipped.id),
      { owed, wrong, now: state(), slip: slip.text },
    );

    // Hãng đền
    const lost = [];
    for (const price of [150000, 250000, 350000]) {
      const l = await lostOrder(admin, price);
      await must('POST', `/admin/carrier-claims/${l.claim.id}/confirm`, {
        token: admin,
        key: randomUUID(),
      });
      await until(
        () => sql(`SELECT status FROM carrier_claims WHERE id = ${l.claim.id}`) === 'OPEN',
      );
      l.advanced = num(`SELECT advanced_amount FROM carrier_claims WHERE id = ${l.claim.id}`);
      lost.push(l);
    }
    const [x, y, z] = lost;
    const short = x.advanced + y.advanced - 30000;
    const bank = await moneyIn(short, 'HANG DEN BU');
    const allocations = [
      { claim_id: x.claim.id, amount: x.advanced },
      { claim_id: y.claim.id, amount: y.advanced - 30000 },
    ];
    const off = await settle({
      kind: 'CARRIER_COMPENSATION',
      bank_transaction_id: bank,
      allocations: [allocations[0]],
    });
    const comp = await settle({
      kind: 'CARRIER_COMPENSATION',
      bank_transaction_id: bank,
      allocations,
      accept_shortfall: true,
      reason: 'Hãng chỉ đền theo mức trần',
    });
    const claim = (l) => sql(`SELECT status FROM carrier_claims WHERE id = ${l.claim.id}`);
    check(
      'TT-4',
      'Hãng đền một lần cho hai kiện, thiếu 30.000đ: hai khoản xong, phần thiếu vào chi phí mất hàng',
      off.status === 422 &&
        claim(x) === 'SETTLED' &&
        claim(y) === 'SETTLED' &&
        posted(comp.data?.code, 'CARRIER_LOSS_EXPENSE') === 30000,
      [off.text, comp.text, claim(x), claim(y)],
    );
    const writeOff = (reason) =>
      call('POST', `/admin/carrier-claims/${z.claim.id}/write-off`, {
        token: finance,
        key: randomUUID(),
        body: { reason },
      });
    const blank = await writeOff('');
    const done = await writeOff('Hãng từ chối bồi thường');
    check(
      'TT-5',
      'Hãng không đền: xóa khoản đòi phải có lý do',
      blank.status === 422 && done.status === 204 && claim(z) === 'WRITTEN_OFF',
      [blank.text, done.text, claim(z)],
    );
    const lines = await must('GET', '/admin/ledger-entries?account=CARRIER_LOSS_EXPENSE&size=50', {
      token: finance,
    });
    check(
      'TT-6',
      'Sổ cái lọc theo tài khoản chỉ ra dòng của tài khoản đó',
      lines.length >= 2 &&
        JSON.stringify(lines).split('CARRIER_LOSS_EXPENSE').length > lines.length,
      lines[0],
    );

    // Đang hoàn tiền thì không phong tỏa được
    const paid = await order('VIETQR');
    await payVietqr(paid);
    await must('POST', `/me/orders/${paid.id}/cancel`, {
      token: ctx.buyer.token,
      body: { reason_code: 'CHANGE_OF_MIND', note: null },
    });
    const freeze = await call('POST', `/admin/escrows/${escrow(paid).id}/freeze`, {
      token: admin,
      body: { reason: 'Nghi gian lận' },
    });
    check(
      'TT-7',
      'Đơn đang hoàn tiền thì không phong tỏa được',
      freeze.status === 409,
      freeze.text,
    );

    // Chuyển nhầm lần nữa khi ký quỹ đang phong tỏa
    const held = await order('VIETQR', { variant: Number(variantNear(150000)) });
    await payVietqr(held);
    await must('POST', `/admin/escrows/${escrow(held).id}/freeze`, {
      token: admin,
      body: { reason: 'Nghi gian lận' },
    });
    await payVietqr(held);
    const again = await lastRefund();
    await must('POST', `/admin/escrows/${escrow(held).id}/unfreeze`, { token: admin });
    check(
      'TT-8',
      'Chuyển trùng khi ký quỹ đang phong tỏa: vẫn có lệnh hoàn khoản trùng, ký quỹ không đổi',
      again?.amount === held.total &&
        again.purpose === 'DUPLICATE_PAYMENT' &&
        escrow(held).status === 'HELD',
      { again, e: escrow(held) },
    );
  },
};
