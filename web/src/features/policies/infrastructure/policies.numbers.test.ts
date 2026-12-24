// Con số trên trang chính sách phải đúng với code đang chạy (plan 2026-12-24 đồng bộ, CS04). Giá trị đọc thẳng từ backend:
// đổi luật tiền hoặc thời hạn mà quên sửa trang thì test đỏ và nêu tên trang. Từ kỹ thuật do scripts/check-wording.mjs lo.
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { allPolicySlugs, getPolicy } from './policies.api';

const backend = (path: string) =>
  readFileSync(resolve(process.cwd(), '../server-spring/src/main', path), 'utf8');
const yml = 'resources/application.yml';
const java = (path: string) => `java/com/genie/${path}`;

/** Số đầu tiên bắt được bằng `find` trong tệp backend. */
function source(file: string, find: RegExp): number {
  const m = find.exec(backend(file));
  if (!m) throw new Error(`không tìm thấy ${find} trong ${file}`);
  return Number(m[1]!.replaceAll('_', ''));
}

const vnd = (n: number) => `${n.toLocaleString('de-DE')}₫`;
/** Làm tròn hai chữ số: 0.035 × 100 ra 3.5000000000000004. */
const percent = (n: number) => `${String(Math.round(n * 100) / 100).replace('.', ',')}%`;
/** Chữ của trang, bỏ thẻ và gộp khoảng trắng. */
const text = (slug: string) =>
  (getPolicy(slug)?.html ?? '')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/\s+/g, ' ');

const refund = java('support/refund/domain/RefundRequest.java');
const values = {
  vnpayMin: source(yml, /VNPAY_MIN_AMOUNT:(\d+)/),
  vietqrMin: source(yml, /VIETQR_MIN_AMOUNT:(\d+)/),
  payMinutes: source(
    java('order/checkout/application/CheckoutService.java'),
    /reservation-ttl:PT(\d+)M/,
  ),
  withdrawMin: source(
    java('payment/wallet/application/WithdrawalService.java'),
    /min-withdrawal:(\d+)/,
  ),
  escrowDays: source(
    java('payment/escrow/domain/EscrowLedger.java'),
    /releaseEligibleAt = deliveredAt\.plusDays\((\d+)\)/,
  ),
  returnDays: source(
    java('order/order/application/OrderActions.java'),
    /RETURN_WINDOW = Duration\.ofDays\((\d+)\)/,
  ),
  shopReplyHours: source(
    java('support/refund/application/RefundRequestService.java'),
    /shopResponseDueAt\(now\.plusHours\((\d+)\)/,
  ),
  evidenceHours: source(refund, /evidenceRequestedAt\.plusHours\((\d+)\)/),
  complainHours: source(refund, /shopRejectedAt\.plusHours\((\d+)\)/),
  sendBackDays: source(refund, /returnDueAt = now\.plusDays\((\d+)\)/),
  confirmHours: source(
    java('order/order/application/OrderMailListener.java'),
    /CONFIRM_WITHIN = Duration\.ofHours\((\d+)\)/,
  ),
  handoverHours: source(yml, /handover-window: PT(\d+)H/),
  cancelDays: source(yml, /handover-cancel-after: P(\d+)D/),
  noticeHours: source(yml, /handover-final-notice: PT(\d+)H/),
  voucherCap: source(
    java('promotion/stacking/application/StackingEngine.java'),
    /CAP_PERCENT = (\d+)/,
  ),
  coinCap: source(
    java('promotion/stacking/application/StackingEngine.java'),
    /COIN_PERCENT = (\d+)/,
  ),
  flashOff:
    100 -
    source(
      java('promotion/flashsale/domain/FlashSaleItem.java'),
      /multiply\(BigDecimal\.valueOf\((\d+)\)\)/,
    ),
  rateMin:
    source(
      java('catalog/category/application/CommissionRates.java'),
      /MIN = new BigDecimal\("([\d.]+)"/,
    ) * 100,
  rateMax:
    source(
      java('catalog/category/application/CommissionRates.java'),
      /MAX = new BigDecimal\("([\d.]+)"/,
    ) * 100,
  deletionDays: source(
    java('auth/deletion/application/AccountDeletionService.java'),
    /GRACE_PERIOD = Duration\.ofDays\((\d+)\)/,
  ),
};
const v = values;

/** Trang → các câu phải có. */
const EXPECTED: Record<string, string[]> = {
  'vnpay-vietqr': [
    `VNPay ${vnd(v.vnpayMin)}`,
    `VietQR ${vnd(v.vietqrMin)}`,
    `dưới ${vnd(v.vnpayMin)} thì không dùng được VNPay`,
    `hiệu lực ${v.payMinutes} phút`,
  ],
  cod: [`dưới ${vnd(v.vnpayMin)}`, `hết ${v.escrowDays} ngày`],
  'buying-guide': [
    `VNPay (từ ${vnd(v.vnpayMin)})`,
    `tối đa ${v.voucherCap}%`,
    `tối đa ${v.coinCap}%`,
    `trong ${v.payMinutes} phút`,
    `hết ${v.returnDays} ngày`,
  ],
  'help-center': [
    `${v.confirmHours} giờ để xác nhận`,
    `trong ${v.payMinutes} phút`,
    `trễ đủ ${v.cancelDays} ngày`,
    `trong ${v.complainHours} giờ`,
  ],
  shipping: [
    `Xác nhận đơn ${v.confirmHours} giờ`,
    `vận chuyển ${v.handoverHours} giờ sau khi xác nhận`,
    `trễ đủ ${v.cancelDays} ngày`,
    `báo trước ${v.noticeHours} giờ`,
  ],
  returns: [
    `có ${v.returnDays} ngày từ lúc nhận hàng`,
    `(tối đa 1 lần) ${v.shopReplyHours} giờ`,
    `khi shop yêu cầu ${v.evidenceHours} giờ`,
    `khi shop từ chối ${v.complainHours} giờ`,
    `khi được đồng ý ${v.sendBackDays} ngày`,
  ],
  'dispute-resolution': [`trong ${v.shopReplyHours} giờ`, `trong ${v.complainHours} giờ kể từ`],
  terms: [`sau ${v.escrowDays} ngày từ lúc giao`, `trả hàng trong ${v.returnDays} ngày`],
  'seller-terms': [
    `Xác nhận đơn ${v.confirmHours} giờ`,
    `vận chuyển ${v.handoverHours} giờ sau khi xác nhận`,
    `Trễ đủ ${v.cancelDays} ngày`,
    `yêu cầu trả hàng ${v.shopReplyHours} giờ`,
    `trước ${v.noticeHours} giờ`,
    `${percent(v.rateMin)} đến ${percent(v.rateMax)}`,
    `giữ tiền của đơn ${v.escrowDays} ngày`,
    `từ ${vnd(v.withdrawMin)}`,
  ],
  'commission-rates': [`${percent(v.rateMin)} – ${percent(v.rateMax)}`],
  'thanh-toan-dam-bao-vendor-policy': [`sau ${v.escrowDays} ngày`, `từ ${vnd(v.withdrawMin)}`],
  'advertising-policy': [`tối đa ${v.voucherCap}%`, `ít nhất ${v.flashOff}%`],
  privacy: [`${v.deletionDays} ngày để hủy`],
};

describe('con số trên trang chính sách', () => {
  it.each(Object.entries(EXPECTED))('%s khớp với code', (slug, phrases) => {
    const page = text(slug).toLowerCase();
    expect(phrases.filter((p) => !page.includes(p.toLowerCase()))).toEqual([]);
  });
});

describe('mọi trang chính sách', () => {
  const pages = resolve(process.cwd(), 'src/pages');

  it.each(allPolicySlugs())('%s: không có chữ bịa, một tiêu đề, liên kết mở được', (slug) => {
    const html = getPolicy(slug)!.html;
    expect(html).not.toMatch(/xxxx|href="#"|24\/7|200%|LazAds|SePay|3PL|\bPush\b|\bSMS\b/);
    // Tiêu đề chính do PolicyPage.astro in; nội dung bắt đầu từ h3
    expect(html).not.toMatch(/<h[12]\b/);
    const links = [...html.matchAll(/href="([^"]+)"/g)].map((m) => m[1]!);
    const broken = links.filter((href) => {
      if (/^(mailto:|https:\/\/)/.test(href)) return false;
      const policy = /^\/policies\/([\w-]+)$/.exec(href);
      // Trỏ thẳng trang đang có, không đi qua chuyển hướng
      if (policy) return !allPolicySlugs().includes(policy[1]!);
      return !['.astro', '/index.astro'].some((x) => existsSync(`${pages}${href}${x}`));
    });
    expect(broken).toEqual([]);
  });
});
