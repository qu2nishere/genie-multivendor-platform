// Ghép bộ tính giá cho Giỏ hàng và Thanh toán (plan G10.14–G10.15): kho voucher (promotions), phí ship
// (checkout), số dư Điểm (coins) + lựa chọn lưu trong nháp checkout. Ghép ở tầng ui vì luật phụ thuộc
// chỉ cho ui gọi API công khai của feature khác (TS 5.2).
import { useStore } from '@nanostores/react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  DISCOUNTS_ENABLED,
  loadCheckoutDraft,
  makeShipFn,
  paymentOptions,
  saveCheckoutDraft,
  SERVER_DISCOUNTS,
  useServerPricing,
  useShipPolicies,
  type AppliedVoucherRef,
  type CarrierOption,
  type DiscountWarning,
  type PaymentOption,
  type ServerPricing,
  type ShipQuoteScope,
  shopSubtotal,
} from '@/features/checkout';
import { useCoins } from '@/features/coins';
import {
  bestVouchers,
  priceCart,
  selectionFromCodes,
  selectionToCodes,
  useMyVouchers,
  type PriceBreakdown,
  type PricingContext,
  type PricingLine,
  type Voucher,
  type VoucherSelection,
} from '@/features/promotions';
import { $session } from '@/shared/auth/session';
import type { CartLine } from '../domain/cart.types';

export const toPricingLine = (l: CartLine): PricingLine => ({
  key: l.key,
  shopId: l.shop.id,
  category: l.category,
  price: l.price,
  qty: l.qty,
});

export interface CartPricing {
  ready: boolean;
  ctx: PricingContext;
  lines: PricingLine[];
  selection: VoucherSelection;
  setSelection: (s: VoucherSelection) => void;
  usePoints: boolean;
  setUsePoints: (on: boolean) => void;
  /** Giới hạn số Điểm muốn dùng (nút "Dùng bớt Điểm"); `null` = dùng hết mức cho phép. */
  pointsLimit: number | null;
  limitPoints: (max: number) => void;
  /** Phương thức thanh toán dùng được với tổng tiền hiện tại. */
  paymentMethods: PaymentOption[];
  pointsBalance: number;
  /** Số Điểm dùng được với các dòng hiện tại. */
  pointsUsable: number;
  price: PriceBreakdown;
  /** Phí ship của shop với các dòng đang chọn; policy để biết shop tự miễn phí. */
  shipOfShop: (shopId: number) => number;
  freeByShop: (shopId: number) => boolean;
  /** Tiền hàng còn thiếu để shop miễn ship; 0 = không có ngưỡng hoặc đã đạt. */
  freeShipGap: (shopId: number) => number;
  /** Phí ship của shop là phí tạm tính (bảng dự phòng — API 6.8 `is_estimated_fee`). */
  estimatedShip: (shopId: number) => boolean;
  /** Danh sách đơn vị vận chuyển khả dụng của shop kèm phí & ETA (API 6.8 `carriers`). */
  carriersOfShop: (shopId: number) => CarrierOption[];
  /** Mã đơn vị vận chuyển đang chọn của shop (API 6.8 `selected_carrier`). */
  selectedCarrierOfShop: (shopId: number) => string | null;
  /** Có hiện ô Voucher / Điểm (false khi nối checkout thật mà chưa có voucher — plan C2 D2). */
  discountsOn: boolean;
  addVoucher: (v: Voucher) => void;
  /** Server tính giảm giá (API 6.8 — plan C6): Voucher Picker gọi 6.9 với phạm vi này. */
  server: boolean;
  pickerScope: ShipQuoteScope | null;
  /** Bộ mã tốt nhất (server) — `null` khi bộ tính chạy ở client. */
  best: { saving: number; selection: VoucherSelection } | null;
  /** Mã khách chọn mà server không áp được. */
  warnings: DiscountWarning[];
  /** Thành tiền dòng theo `line.key` (đã tính giá Flash Sale) — chỉ khi server tính. */
  lineTotals: Record<string, number> | null;
  /** Giá Flash Sale của 1 đơn vị theo `line.key`. */
  flashPrices: Record<string, number>;
}

/** Voucher tối thiểu dựng từ mã server báo đã áp (khi chưa có trong Kho / danh sách đã tải). */
function stubVoucher(
  ref: AppliedVoucherRef,
  kind: Voucher['kind'],
  shopId: number | null,
): Voucher {
  return {
    id: ref.id,
    code: ref.code,
    kind,
    shopId,
    amountLabel: '',
    label: ref.code,
    conditionLabel: '',
    type: kind === 'freeship' ? 'FREESHIP' : 'FIXED',
    value: ref.discount,
    cap: null,
    minOrder: 0,
    categories: null,
    excluded: null,
    validFrom: '',
    expiresAt: '',
    scopeLabel: '',
    sponsorLabel: '',
    content: '',
    saved: false,
    status: 'active',
    usedCount: 0,
    usageLimit: 0,
  };
}

/** 6.8 (server) → bảng giá cùng hình dạng với bộ tính phía client. */
function fromServer(s: ServerPricing, picked: CartLine[], vouchers: Voucher[]): PriceBreakdown {
  const find = (ref: AppliedVoucherRef | null, kind: Voucher['kind']) =>
    ref ? (vouchers.find((v) => v.id === ref.id) ?? stubVoucher(ref, kind, null)) : null;
  return {
    subtotal: s.subtotal,
    shipping: s.shipping,
    platformDiscount: s.platformDiscount,
    freeshipDiscount: s.freeshipDiscount,
    shopDiscount: s.shopDiscount,
    shopByShop: s.shopByShop,
    shipCutByShop: s.shipCutByShop,
    perLine: Object.fromEntries(picked.map((l) => [l.key, s.platformByItem[l.id] ?? 0])),
    pointsCap: s.coins.maxUsable,
    pointsDiscount: s.coinDiscount,
    discountTotal: s.shopDiscount + s.platformDiscount + s.freeshipDiscount + s.coinDiscount,
    capped: s.capped,
    total: s.total,
    platformVoucher: find(s.platformVoucher, 'platform'),
    freeshipVoucher: find(s.freeshipVoucher, 'freeship'),
  };
}

/**
 * @param picked dòng đang chọn để tính giá.
 * @param allShopIds shop của mọi dòng trong giỏ (nạp phí ship một lần).
 * @param scope dòng giỏ + địa chỉ để server báo phí ship (API thật 6.8); bỏ trống khi chạy mock / khách vãng lai.
 */
export function useCartPricing(
  picked: CartLine[],
  allShopIds: number[],
  scope?: ShipQuoteScope,
): CartPricing {
  const session = useStore($session);
  const authed = session.status === 'authenticated';
  const discountsOn = DISCOUNTS_ENABLED;
  /** Server tính giảm giá: cần đăng nhập + phạm vi dòng giỏ (plan C6 X08). */
  const server = SERVER_DISCOUNTS && authed && !!scope;
  const vouchersQ = useMyVouchers(authed && discountsOn);
  const coinsQ = useCoins(authed && discountsOn);
  const policiesQ = useShipPolicies(allShopIds, authed ? scope : undefined);
  const [extra, setExtra] = useState<Voucher[]>([]);
  const [selection, setSel] = useState<VoucherSelection | null>(null);
  const [usePoints, setUse] = useState(() => loadCheckoutDraft().usePoints);
  const [pointsLimit, setPointsLimit] = useState<number | null>(null);

  const policies = useMemo(() => policiesQ.data ?? {}, [policiesQ.data]);
  const ctx = useMemo<PricingContext>(
    () => ({
      vouchers: discountsOn
        ? [
            ...(vouchersQ.data ?? []),
            ...extra.filter((e) => !vouchersQ.data?.some((v) => v.id === e.id)),
          ]
        : [],
      ship: makeShipFn(policies),
    }),
    [vouchersQ.data, extra, policies, discountsOn],
  );
  const lines = useMemo(() => picked.map(toPricingLine), [picked]);

  // Server tính trên đúng các dòng đang chọn (scope của phí ship có thể gồm dòng shop khác ở trang Giỏ).
  // Lựa chọn `null` = để server tự chọn bộ tốt nhất (6.8 không gửi `vouchers`).
  // Gắn `revision` theo id/variant/qty/price để đổi số lượng hay phân loại luôn gọi lại 6.8 thay vì lấy cache cũ.
  const pickedScope = useMemo<ShipQuoteScope | null>(
    () =>
      server && picked.length
        ? {
            cartItemIds: picked.map((l) => l.id).sort((a, b) => a - b),
            addressId: scope?.addressId ?? null,
            ...(scope?.carriers && Object.keys(scope.carriers).length > 0
              ? { carriers: scope.carriers }
              : {}),
            revision: [...picked]
              .sort((a, b) => a.id - b.id)
              .map((l) => `${l.id}:${l.variantId}:${l.qty}:${l.price}`)
              .join(','),
          }
        : null,
    [server, picked, scope?.addressId, scope?.carriers],
  );
  const serverReq = useMemo(
    () =>
      pickedScope
        ? { ...pickedScope, selection, useCoins: usePoints, coinLimit: pointsLimit }
        : null,
    [pickedScope, selection, usePoints, pointsLimit],
  );
  const serverQ = useServerPricing(serverReq);
  const serverData = server && pickedScope ? serverQ.data : undefined;

  const ready = !authed
    ? true
    : server
      ? !pickedScope || (!!serverData && !serverQ.isPlaceholderData)
      : (!discountsOn || vouchersQ.isSuccess) && policiesQ.isSuccess;

  // Lựa chọn ban đầu: mã trong nháp (người dùng đã chọn) hoặc bộ mã giảm nhiều nhất (bộ tính phía client)
  useEffect(() => {
    if (server || selection || !ready || lines.length === 0) return;
    const codes = loadCheckoutDraft().voucherCodes;
    setSel(codes ? selectionFromCodes(codes, ctx.vouchers) : bestVouchers(lines, ctx));
  }, [server, ready, lines, ctx, selection]);

  const sel = useMemo<VoucherSelection>(
    () => selection ?? serverData?.applied ?? { platform: null, freeship: null, shop: {} },
    [selection, serverData],
  );
  const balance = discountsOn
    ? serverData
      ? serverData.coins.balance
      : (coinsQ.data?.balance ?? 0)
    : 0;
  const price = useMemo(
    () =>
      serverData
        ? fromServer(serverData, picked, ctx.vouchers)
        : priceCart(lines, sel, ctx, {
            use: usePoints && discountsOn,
            balance: Math.min(balance, pointsLimit ?? balance),
          }),
    [serverData, picked, lines, sel, ctx, usePoints, balance, discountsOn, pointsLimit],
  );

  const setSelection = useCallback(
    (s: VoucherSelection) => {
      setSel(s);
      setPointsLimit(null);
      saveCheckoutDraft({ voucherCodes: selectionToCodes(s, ctx.vouchers) });
    },
    [ctx.vouchers],
  );
  const setUsePoints = useCallback((on: boolean) => {
    setUse(on);
    setPointsLimit(null);
    saveCheckoutDraft({ usePoints: on });
  }, []);

  return {
    ready,
    ctx,
    lines,
    selection: sel,
    setSelection,
    usePoints,
    setUsePoints,
    pointsLimit,
    limitPoints: setPointsLimit,
    paymentMethods: serverData?.paymentMethods ?? paymentOptions(price.total, price.pointsDiscount),
    pointsBalance: balance,
    pointsUsable: Math.min(balance, price.pointsCap),
    price,
    shipOfShop: (shopId) =>
      serverData && shopId in serverData.shipByShop
        ? serverData.shipByShop[shopId]
        : ctx.ship(shopId, lines),
    freeByShop: (shopId) => {
      if (serverData && shopId in serverData.freeByShop) return serverData.freeByShop[shopId];
      const p = policies[shopId];
      return !!p && p.fee > 0 && ctx.ship(shopId, lines) === 0;
    },
    freeShipGap: (shopId) => {
      if (serverData) return serverData.freeShipGapByShop[shopId] ?? 0;
      const from = policies[shopId]?.freeFrom;
      return from == null ? 0 : Math.max(0, from - shopSubtotal(shopId, lines));
    },
    estimatedShip: (shopId) =>
      serverData && shopId in serverData.estimatedShipByShop
        ? serverData.estimatedShipByShop[shopId]
        : !!policies[shopId]?.estimated,
    carriersOfShop: (shopId) => serverData?.carriersByShop[shopId] ?? [],
    selectedCarrierOfShop: (shopId) => serverData?.selectedCarrierByShop[shopId] ?? null,
    discountsOn,
    addVoucher: (v) => setExtra((x) => [...x.filter((y) => y.id !== v.id), v]),
    server,
    pickerScope: pickedScope,
    best: serverData?.best
      ? { saving: serverData.best.extraSaving, selection: serverData.best.selection }
      : null,
    warnings: serverData?.warnings ?? [],
    lineTotals: serverData
      ? Object.fromEntries(
          picked.map((l) => [l.key, serverData.lineTotalByItem[l.id] ?? l.price * l.qty]),
        )
      : null,
    flashPrices: serverData
      ? Object.fromEntries(
          picked
            .filter((l) => serverData.flashByItem[l.id])
            .map((l) => [l.key, serverData.flashByItem[l.id].price]),
        )
      : {},
  };
}
