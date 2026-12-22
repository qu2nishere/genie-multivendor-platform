// Luật voucher & tính giá xếp chồng — TS thuần, dùng chung Giỏ hàng và Thanh toán (plan G10.09,
// G10.10; prototype data.jsx voucherLines / eligibleBase / voucherCheck / voucherDiscount / priceCart /
// bestVouchers; API_SPEC 6.8). Cùng luật với StackingEngine của server (policy tiền 4.5, 4.6, 5.3, 6): Voucher Shop →
// Voucher Sàn → Freeship (bỏ qua shop đã tự miễn ship) → Điểm (≤ 50% tiền hàng còn lại, 1 Điểm = 1₫). Shop + Sàn ≤ 85%
// mỗi dòng; tiền hàng cả đơn còn ít nhất 1.000₫. Đây là bản tính phía client cho mock; khi có backend, server tính lại
// qua POST /me/checkout/preview.
import type {
  PriceBreakdown,
  PricingContext,
  PricingLine,
  VoucherCheck,
  VoucherSelection,
} from './pricing.types';
import type { Voucher } from './voucher.types';

export const POINTS_RATIO = 0.5;
export const MAX_VOUCHER_SHARE = 0.85;
/** Tiền hàng tối thiểu còn lại của cả đơn sau voucher và Điểm (Price Floor — policy 4.5). */
export const MIN_NET_GOODS = 1000;

export const emptySelection = (): VoucherSelection => ({
  platform: null,
  freeship: null,
  shop: {},
});

const sum = (lines: PricingLine[]) => lines.reduce((n, l) => n + l.price * l.qty, 0);
const shopsOf = (lines: PricingLine[]) => [...new Set(lines.map((l) => l.shopId))];
const byId = (ctx: PricingContext, id: string | null | undefined) =>
  id ? (ctx.vouchers.find((v) => v.id === id) ?? null) : null;

/** Dòng mà voucher áp được: đúng shop, đúng ngành, không thuộc ngành bị loại trừ. */
export function voucherLines(v: Voucher, lines: PricingLine[]): PricingLine[] {
  return lines.filter((l) => {
    if (v.shopId != null && l.shopId !== v.shopId) return false;
    if (v.excluded && l.category && v.excluded.includes(l.category)) return false;
    if (v.categories && (!l.category || !v.categories.includes(l.category))) return false;
    return true;
  });
}

const amountOf = (l: PricingLine) => l.price * l.qty;
const total = (cuts: Record<string, number>) => Object.values(cuts).reduce((n, x) => n + x, 0);

/**
 * Chia `amount` theo trọng số: làm tròn xuống, phần dư cộng vào phần có trọng số lớn nhất còn chỗ (policy 8.2 —
 * giống DiscountAllocator của server). Không phần nào vượt trọng số của nó.
 */
export function allocate(amount: number, weights: number[]): number[] {
  const all = weights.reduce((n, w) => n + Math.max(0, w), 0);
  const want = Math.min(Math.max(0, amount), all);
  const out = weights.map((w) => (all ? Math.floor((want * Math.max(0, w)) / all) : 0));
  let rest = want - out.reduce((n, x) => n + x, 0);
  while (rest > 0) {
    let best = -1;
    weights.forEach((w, i) => {
      if (out[i] < w && (best < 0 || w > weights[best])) best = i;
    });
    if (best < 0) break;
    const add = Math.min(weights[best] - out[best], rest);
    out[best] += add;
    rest -= add;
  }
  return out;
}

/** Số giảm trên tiền hàng `base` trước khi xét các trần. */
function goodsDiscount(v: Voucher, base: number): number {
  if (v.type === 'FREESHIP') return 0;
  const d = v.type === 'PERCENT' ? Math.floor((base * v.value) / 100) : v.value;
  return Math.min(d, v.type === 'PERCENT' ? (v.cap ?? Infinity) : Infinity, base);
}

interface Layers {
  /** Giảm voucher shop / voucher sàn theo dòng. */
  shop: Record<string, number>;
  platform: Record<string, number>;
  capped: boolean;
}

/** Tầng 1 + 2 đã áp trần 85% mỗi dòng và Price Floor (cắt Sàn trước, Shop sau). */
function layersOf(lines: PricingLine[], sel: VoucherSelection, ctx: PricingContext): Layers {
  const shop: Record<string, number> = {};
  const platform: Record<string, number> = {};
  const subtotal = sum(lines);
  const floor = Math.min(MIN_NET_GOODS, subtotal);
  let wanted = 0;
  const room = (l: PricingLine) =>
    Math.floor((amountOf(l) * 85) / 100) - (shop[l.key] ?? 0) - (platform[l.key] ?? 0);

  for (const id of shopsOf(lines)) {
    const v = byId(ctx, sel.shop[id]);
    if (!v || v.status !== 'active') continue;
    const hit = voucherLines(
      v,
      lines.filter((l) => l.shopId === id),
    );
    const base = sum(hit);
    if (!hit.length || base < v.minOrder) continue;
    wanted += goodsDiscount(v, base);
    allocate(goodsDiscount(v, base), hit.map(amountOf)).forEach((x, i) => {
      shop[hit[i].key] = Math.min(x, room(hit[i]));
    });
  }
  // Vượt Price Floor → bớt từ shop đang giảm nhiều nhất
  let shopOver = floor - (subtotal - total(shop));
  while (shopOver > 0) {
    const cutOf = (id: number) =>
      lines.filter((l) => l.shopId === id).reduce((n, l) => n + (shop[l.key] ?? 0), 0);
    const top = shopsOf(lines).sort((a, b) => cutOf(b) - cutOf(a))[0];
    const now = cutOf(top);
    if (now <= 0) break;
    const own = lines.filter((l) => l.shopId === top);
    allocate(
      Math.max(0, now - shopOver),
      own.map((l) => shop[l.key] ?? 0),
    ).forEach((x, i) => {
      shop[own[i].key] = x;
    });
    shopOver -= now;
  }

  const pv = byId(ctx, sel.platform);
  if (pv && pv.status === 'active') {
    const hit = voucherLines(pv, lines);
    const left = hit.map((l) => amountOf(l) - (shop[l.key] ?? 0));
    const base = left.reduce((n, x) => n + x, 0);
    if (hit.length && base >= pv.minOrder) {
      wanted += goodsDiscount(pv, base);
      let cuts = allocate(goodsDiscount(pv, base), left).map((x, i) => Math.min(x, room(hit[i])));
      const max = Math.max(0, subtotal - total(shop) - floor);
      if (cuts.reduce((n, x) => n + x, 0) > max) cuts = allocate(max, cuts);
      cuts.forEach((x, i) => {
        platform[hit[i].key] = x;
      });
    }
  }
  return { shop, platform, capped: total(shop) + total(platform) < wanted };
}

/** Dòng voucher tính tới: freeship bỏ qua cả shop đã tự miễn ship (policy 5.3 bước 3). */
const countedLines = (v: Voucher, lines: PricingLine[], ctx: PricingContext) =>
  voucherLines(v, lines).filter((l) => v.kind !== 'freeship' || ctx.ship(l.shopId, lines) > 0);

/**
 * Giá trị làm căn cứ: tiền các dòng áp được; voucher sàn trừ trước phần voucher shop đã giảm trên các dòng đó, freeship
 * trừ cả phần voucher sàn.
 */
export function eligibleBase(
  v: Voucher,
  lines: PricingLine[],
  ctx: PricingContext,
  sel?: VoucherSelection,
): number {
  const hit = countedLines(v, lines, ctx);
  if (v.kind === 'shop' || !sel) return sum(hit);
  const cut = layersOf(lines, v.kind === 'platform' ? { ...sel, platform: null } : sel, ctx);
  return hit.reduce(
    (n, l) => n + amountOf(l) - (cut.shop[l.key] ?? 0) - (cut.platform[l.key] ?? 0),
    0,
  );
}

export function voucherCheck(
  v: Voucher,
  lines: PricingLine[],
  ctx: PricingContext,
  sel?: VoucherSelection,
): VoucherCheck {
  const base = eligibleBase(v, lines, ctx, sel);
  if (v.status !== 'active') return { ok: false, base, reason: 'not_active', minOrder: v.minOrder };
  if (sum(voucherLines(v, lines)) === 0)
    return { ok: false, base, reason: 'no_items', minOrder: v.minOrder };
  if (countedLines(v, lines, ctx).length === 0)
    return { ok: false, base, reason: 'shop_free_ship', minOrder: v.minOrder };
  if (base < v.minOrder) return { ok: false, base, reason: 'min_order', minOrder: v.minOrder };
  return { ok: true, base };
}

/** Phí ship của các shop có dòng trong `hit` (tính trên toàn bộ dòng của shop đó trong `all`). */
const shipOf = (hit: PricingLine[], all: PricingLine[], ctx: PricingContext) =>
  shopsOf(hit).reduce((n, id) => n + ctx.ship(id, all), 0);

/** Số tiền voucher giảm được trước khi xét trần (0 nếu chưa đủ điều kiện). */
export function voucherDiscount(
  v: Voucher,
  lines: PricingLine[],
  ctx: PricingContext,
  sel?: VoucherSelection,
): number {
  const c = voucherCheck(v, lines, ctx, sel);
  if (!c.ok) return 0;
  if (v.type === 'FREESHIP')
    return Math.min(v.cap ?? Infinity, shipOf(countedLines(v, lines, ctx), lines, ctx));
  return goodsDiscount(v, c.base);
}

export function priceCart(
  lines: PricingLine[],
  sel: VoucherSelection,
  ctx: PricingContext,
  points: { use: boolean; balance: number },
): PriceBreakdown {
  const subtotal = sum(lines);
  const shops = shopsOf(lines);
  const shipping = shops.reduce((n, id) => n + ctx.ship(id, lines), 0);

  // Tầng 1 + 2: voucher shop, voucher sàn (đã áp trần)
  const cut = layersOf(lines, sel, ctx);
  const shopByShop: Record<number, number> = {};
  for (const id of shops)
    shopByShop[id] = lines
      .filter((l) => l.shopId === id)
      .reduce((n, l) => n + (cut.shop[l.key] ?? 0), 0);
  const shopDiscount = total(cut.shop);
  const platformDiscount = total(cut.platform);

  // Tầng 3: freeship, phân bổ theo phí ship từng shop
  const fv = byId(ctx, sel.freeship);
  const freeshipDiscount = fv ? voucherDiscount(fv, lines, ctx, sel) : 0;
  const shipCutByShop: Record<number, number> = {};
  if (fv && freeshipDiscount > 0) {
    const ids = shopsOf(countedLines(fv, lines, ctx));
    allocate(
      freeshipDiscount,
      ids.map((id) => ctx.ship(id, lines)),
    ).forEach((x, i) => {
      shipCutByShop[ids[i]] = x;
    });
  }

  // Tầng 4: Điểm — tối đa 50% tiền hàng còn lại và chừa lại Price Floor
  const goodsLeft = subtotal - platformDiscount - shopDiscount;
  const pointsCap = Math.max(
    0,
    Math.min(Math.floor(goodsLeft * POINTS_RATIO), goodsLeft - Math.min(MIN_NET_GOODS, subtotal)),
  );
  const pointsDiscount = points.use ? Math.min(Math.max(0, points.balance), pointsCap) : 0;

  return {
    subtotal,
    shipping,
    platformDiscount,
    freeshipDiscount,
    shopDiscount,
    shopByShop,
    shipCutByShop,
    perLine: cut.platform,
    pointsCap,
    pointsDiscount,
    discountTotal: platformDiscount + freeshipDiscount + shopDiscount + pointsDiscount,
    capped: cut.capped,
    total: goodsLeft + shipping - freeshipDiscount - pointsDiscount,
    platformVoucher: platformDiscount > 0 ? byId(ctx, sel.platform) : null,
    freeshipVoucher: freeshipDiscount > 0 ? fv : null,
  };
}

/** Voucher còn dùng được trong kho (đã lưu, đang hiệu lực). */
export const usableVouchers = (vs: Voucher[]): Voucher[] =>
  vs.filter((v) => v.saved && v.status === 'active');

/**
 * Bộ mã có tổng giảm lớn nhất, tính cả phí ship (policy 4.6). Voucher shop làm giảm tiền hàng nên có thể khiến mã sàn /
 * freeship rớt đơn tối thiểu: với mỗi cặp mã sàn × freeship, đổi lần lượt voucher của từng shop từ hai điểm xuất phát
 * (không dùng / mã tốt nhất của mỗi shop) tới khi không tăng nữa. Hòa → dùng ít mã hơn.
 */
export function bestVouchers(lines: PricingLine[], ctx: PricingContext): VoucherSelection {
  const pool = usableVouchers(ctx.vouchers);
  const none = { use: false, balance: 0 };
  const score = (s: VoucherSelection): number => {
    const p = priceCart(lines, s, ctx, none);
    const dead =
      (s.platform && !p.platformVoucher) ||
      (s.freeship && !p.freeshipVoucher) ||
      Object.keys(s.shop).some((id) => !p.shopByShop[Number(id)]);
    return dead ? -1 : p.discountTotal;
  };
  const shops = shopsOf(lines);
  const options = Object.fromEntries(
    shops.map((id) => [id, pool.filter((v) => v.kind === 'shop' && v.shopId === id)]),
  );
  const withShop = (s: VoucherSelection, id: number, vid: string | null): VoucherSelection => {
    const shop = { ...s.shop };
    if (vid) shop[id] = vid;
    else delete shop[id];
    return { ...s, shop };
  };
  const improve = (start: VoucherSelection): { sel: VoucherSelection; d: number } => {
    let cur = { sel: start, d: score(start) };
    for (let changed = true; changed;) {
      changed = false;
      for (const id of shops)
        for (const vid of [null, ...options[id].map((v) => v.id)]) {
          const sel = withShop(cur.sel, id, vid);
          const d = score(sel);
          if (d > cur.d) {
            cur = { sel, d };
            changed = true;
          }
        }
    }
    return cur;
  };

  const alone = improve(emptySelection());
  let best = alone.d > 0 ? alone : { sel: emptySelection(), d: 0 };
  const ids = (kind: Voucher['kind']) => [
    null,
    ...pool.filter((v) => v.kind === kind).map((v) => v.id),
  ];
  for (const platform of ids('platform'))
    for (const freeship of ids('freeship')) {
      if (!platform && !freeship) continue;
      for (const shop of [{}, alone.sel.shop]) {
        const r = improve({ platform, freeship, shop });
        if (r.d > best.d) best = r;
      }
    }
  return best.sel;
}

/** Bỏ voucher không còn hợp lệ với các dòng hiện tại (đổi lựa chọn dòng, xóa dòng). */
export function pruneVoucherSelection(
  sel: VoucherSelection,
  lines: PricingLine[],
  ctx: PricingContext,
): VoucherSelection {
  const keep = (id: string | null, ls: PricingLine[], s?: VoucherSelection) => {
    const v = byId(ctx, id);
    return v && voucherCheck(v, ls, ctx, s).ok ? v.id : null;
  };
  const shop: Record<number, string> = {};
  for (const [k, id] of Object.entries(sel.shop)) {
    const sid = Number(k);
    const kept = keep(
      id,
      lines.filter((l) => l.shopId === sid),
    );
    if (kept) shop[sid] = kept;
  }
  const next = { platform: null, freeship: null, shop } as VoucherSelection;
  next.platform = keep(sel.platform, lines, next);
  next.freeship = keep(sel.freeship, lines, next);
  return next;
}

// ---- Lưu lựa chọn dạng mã (genie.checkout.draft.voucher_codes) ----

export function selectionToCodes(sel: VoucherSelection, vouchers: Voucher[]): string[] {
  return [sel.platform, sel.freeship, ...Object.values(sel.shop)]
    .map((id) => vouchers.find((v) => v.id === id)?.code)
    .filter((c): c is string => !!c);
}

export function selectionFromCodes(codes: string[], vouchers: Voucher[]): VoucherSelection {
  const sel = emptySelection();
  for (const code of codes) {
    const v = vouchers.find((x) => x.code === code);
    if (!v) continue;
    if (v.kind === 'platform') sel.platform = v.id;
    else if (v.kind === 'freeship') sel.freeship = v.id;
    else if (v.shopId != null) sel.shop[v.shopId] = v.id;
  }
  return sel;
}

/** Tiết kiệm thêm nếu đổi sang bộ mã tốt nhất (API_SPEC 6.8 best_selection.extra_saving). */
export function extraSaving(
  lines: PricingLine[],
  sel: VoucherSelection,
  ctx: PricingContext,
): { best: VoucherSelection; saving: number } {
  const best = bestVouchers(lines, ctx);
  const none = { use: false, balance: 0 };
  const now = priceCart(lines, sel, ctx, none).total;
  const then = priceCart(lines, best, ctx, none).total;
  return { best, saving: Math.max(0, now - then) };
}
