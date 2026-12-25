// Trang Thanh toán gộp nhiều shop (prototype Checkout.jsx) — plan G10.18–G10.21, island client:load.
// Dòng được chọn ở giỏ đọc từ nháp `genie.checkout.draft`; mỗi shop thành một đơn con; voucher shop /
// sàn / freeship + Điểm dùng chung bộ tính giá với giỏ; giữ tồn kho 15 phút; lỗi hết hàng
// GNE-INV-4090 → đánh dấu dòng, cho bỏ món / về giỏ sửa số lượng rồi đặt lại.
import { useEffect, useMemo, useState } from 'react';
import {
  AddressModal,
  defaultAddress,
  fullAddress,
  useAddresses,
  type Address,
} from '@/features/account';
import { groupByShop, useCart, useCartPricing, type CartLine } from '@/features/cart';
import { extraSaving, VoucherPicker, bestVouchers } from '@/features/promotions';
import { errorMessage, isApiError } from '@/shared/api/errors';
import { useT } from '@/shared/hooks/useT';
import { formatVND } from '@/shared/lib/format';
import { Providers } from '@/shared/providers/Providers';
import { Button, Icon, Skeleton, toast } from '@/shared/ui';
import { loadCheckoutDraft, saveCheckoutDraft } from '../application/draft';
import { HOLD_TIMER_BEFORE_ORDER, usePlaceOrder } from '../application/useCheckout';
import {
  droppedVoucherId,
  hasStaleCartItems,
  holdDeadline,
  keepMethod,
  rejectedIds,
  withoutVoucher,
} from '../domain/checkout.rules';
import type {
  CheckoutQuote,
  CheckoutSession,
  PaymentMethod,
  PlaceOrderInput,
} from '../domain/checkout.types';
import type { CheckoutDraft } from '../domain/draft.types';
import {
  AddressCard,
  CheckoutSummary,
  PaymentMethodList,
  PlatformVoucherCard,
  PointsCard,
} from './CheckoutSections';
import { PaymentFlow } from './PaymentFlow';
import { orderTotal, ShopOrderCard } from './ShopOrderCard';

function CheckoutScreen() {
  const { t, locale } = useT();
  const cart = useCart();
  // Nháp chỉ có ở trình duyệt → đọc sau khi mount để HTML SSR và lần hydrate trùng nhau
  const [draft, setDraft] = useState<CheckoutDraft | null>(null);
  useEffect(() => setDraft(loadCheckoutDraft()), []);
  const [dead, setDead] = useState<Set<string>>(new Set());
  const [closed, setClosed] = useState<Set<number>>(new Set());
  const [method, setMethod] = useState<PaymentMethod | null>('VNPAY');
  const [carriers, setCarriers] = useState<Record<number, string>>({});
  // Đồng hồ giữ hàng trước khi đặt chỉ có ở chế độ mock; API thật giữ hàng sau khi đặt (plan O11.03)
  const [deadline, setDeadline] = useState(() => holdDeadline(Date.now()));
  const [picker, setPicker] = useState<
    { mode: 'platform' } | { mode: 'shop'; shopId: number } | null
  >(null);
  const [addrOpen, setAddrOpen] = useState(false);
  const [address, setAddress] = useState<Address | null>(null);
  const addresses = useAddresses(cart.guest === false);
  const place = usePlaceOrder();
  /** Phiên vừa tạo → bước thanh toán (cổng VNPAY / mã VietQR / COD). */
  const [placed, setPlaced] = useState<CheckoutSession | null>(null);

  // Back từ trang kết quả: trình duyệt có thể khôi phục nguyên trang cũ từ bfcache (còn các món vừa đặt) →
  // tải lại để lấy giỏ mới, không cho đặt lại dòng đã thành đơn.
  useEffect(() => {
    const onShow = (e: PageTransitionEvent) => {
      if (e.persisted) window.location.reload();
    };
    window.addEventListener('pageshow', onShow);
    return () => window.removeEventListener('pageshow', onShow);
  }, []);

  useEffect(() => {
    if (!address && addresses.data) setAddress(defaultAddress(addresses.data));
  }, [addresses.data, address]);

  const lines = useMemo(
    () => (draft ? cart.lines.filter((l) => draft.itemIds.includes(l.id) && l.available) : []),
    [cart.lines, draft],
  );
  const live = useMemo(() => lines.filter((l) => !dead.has(l.key)), [lines, dead]);
  const groups = useMemo(() => groupByShop(lines), [lines]);
  const shipScope = useMemo(
    () => ({
      cartItemIds: live.map((l) => l.id),
      addressId: address?.id ?? null,
      ...(Object.keys(carriers).length > 0 ? { carriers } : {}),
      revision: [...live]
        .sort((a, b) => a.id - b.id)
        .map((l) => `${l.id}:${l.variantId}:${l.qty}:${l.price}`)
        .join(','),
    }),
    [live, address?.id, carriers],
  );
  const pricing = useCartPricing(
    live,
    groups.map((g) => g.shop.id),
    shipScope,
  );
  const { price, paymentMethods } = pricing;
  // Tổng tiền tụt dưới mức của phương thức đang chọn → bỏ chọn, không tự chuyển sang COD
  // Chỉ xét khi đã có tiền hàng + phí ship theo địa chỉ; trước đó tổng tạm là 0đ sẽ bỏ chọn nhầm.
  const totalSettled =
    pricing.ready && live.length > 0 && (!!address || addresses.data?.length === 0);
  useEffect(() => {
    if (totalSettled) setMethod((m) => keepMethod(m, paymentMethods));
  }, [totalSettled, paymentMethods]);
  const saving = useMemo(
    () =>
      pricing.best
        ? pricing.best.saving
        : pricing.ready && pricing.lines.length
          ? extraSaving(pricing.lines, pricing.selection, pricing.ctx).saving
          : 0,
    [pricing.best, pricing.ready, pricing.lines, pricing.selection, pricing.ctx],
  );
  const notes = draft?.notes ?? {};
  const setNote = (shopId: number, v: string) => {
    const next = { ...notes, [shopId]: v };
    setDraft((d) => (d ? { ...d, notes: next } : d));
    saveCheckoutDraft({ notes: next });
  };
  const drop = (l: CartLine) => {
    const itemIds = (draft?.itemIds ?? []).filter((id) => id !== l.id);
    setDraft((d) => (d ? { ...d, itemIds } : d));
    saveCheckoutDraft({ itemIds });
    setDead((s) => {
      const n = new Set(s);
      n.delete(l.key);
      return n;
    });
  };

  const submit = () => {
    if (!method) return;
    if (!address) {
      setAddrOpen(true);
      return;
    }
    const liveGroups = groupByShop(live);
    const quote: CheckoutQuote = {
      orders: liveGroups.map((g) => {
        const fee = pricing.shipOfShop(g.shop.id);
        const o = orderTotal(
          g.lines,
          price.perLine,
          fee,
          price.shopByShop[g.shop.id] ?? 0,
          price.shipCutByShop[g.shop.id] ?? 0,
          pricing.lineTotals,
        );
        return {
          shop: { id: g.shop.id, name: g.shop.name },
          items: g.lines.map((l) => ({
            cartItemId: l.id,
            productId: l.productId,
            variantId: l.variantId,
            productSlug: l.productSlug,
            title: l.title,
            image: l.image,
            variantLabel: l.variantLabel,
            price: l.price,
            qty: l.qty,
          })),
          subtotal: o.subtotal,
          shipping: fee,
          discount: o.discount,
          total: o.total,
        };
      }),
      summary: {
        subtotal: price.subtotal,
        shippingTotal: price.shipping,
        discountTotal: price.discountTotal - price.pointsDiscount,
        coinDiscount: price.pointsDiscount,
        grandTotal: price.total,
      },
      address: { recipient: address.recipient, phone: address.phone, full: fullAddress(address) },
    };
    const chosenCarriers = liveGroups
      .map((g) => ({
        shopId: g.shop.id,
        carrier: carriers[g.shop.id] ?? pricing.selectedCarrierOfShop(g.shop.id) ?? '',
      }))
      .filter((c) => !!c.carrier);
    const input: PlaceOrderInput = {
      cartItemIds: live.map((l) => l.id),
      addressId: address.id,
      vouchers: {
        platformId: price.platformVoucher?.id ?? null,
        freeshipId: price.freeshipVoucher?.id ?? null,
        shop: Object.entries(pricing.selection.shop)
          .filter(([sid]) => (price.shopByShop[Number(sid)] ?? 0) > 0)
          .map(([sid, voucherId]) => ({ shopId: Number(sid), voucherId })),
      },
      useCoins: pricing.usePoints && price.pointsDiscount > 0,
      coinLimit: pricing.pointsLimit,
      notes: Object.entries(notes)
        .filter(([, v]) => v.trim())
        .map(([sid, note]) => ({ shopId: Number(sid), note: note.trim() })),
      carriers: chosenCarriers,
      paymentMethod: method,
      returnUrl: `${window.location.origin}/checkout/result`,
    };
    place.mutate(
      { input, quote },
      {
        // Không tải lại giỏ ở đây: giỏ rỗng thì trang đổi sang màn "chưa có sản phẩm" và gỡ PaymentFlow
        onSuccess: (s) => setPlaced(s),
        onError: (e) => {
          if (isApiError(e) && hasStaleCartItems(e.fieldErrors)) {
            cart.reload();
            toast.error(t('checkout.place.stale_items'));
            return;
          }
          if (isApiError(e) && (e.code === 'GNE-INV-4090' || e.code === 'GNE-CAT-4042')) {
            const ids = rejectedIds(e.details);
            if (e.code === 'GNE-CAT-4042') setClosed(new Set(ids));
            setDead(new Set(lines.filter((l) => ids.includes(l.id)).map((l) => l.key)));
          }
          // Mã vừa hết lượt / hết hạn giữa xem trước và đặt → bỏ mã đó, server tính lại (plan C6 D11)
          if (isApiError(e) && e.code === 'GNE-VCH-4221') {
            const vid = droppedVoucherId(e.details);
            if (vid) pricing.setSelection(withoutVoucher(pricing.selection, vid));
          }
          // Điểm đang bị khóa kiểm tra / vừa thiếu → tắt Điểm để khách đặt tiếp
          if (isApiError(e) && (e.code === 'GNE-PRO-4225' || e.code === 'GNE-PRO-4222')) {
            pricing.setUsePoints(false);
          }
          toast.error(errorMessage(e, t));
        },
      },
    );
  };

  if (cart.pending || draft === null || (cart.loading && cart.lines.length === 0)) {
    return <CheckoutSkeleton />;
  }

  if (lines.length === 0) {
    return (
      <div className="max-w-[600px] mx-auto px-6 py-[90px] text-center">
        <Icon name="shopping-cart" size={56} className="text-subtle mx-auto mb-4" />
        <h1 className="m-0 mb-2 text-2xl font-semibold text-strong">{t('checkout.empty.title')}</h1>
        <p className="m-0 mb-[22px] text-muted">{t('checkout.empty.text')}</p>
        <Button href="/cart" iconLeft="shopping-cart">
          {t('checkout.empty.cta')}
        </Button>
      </div>
    );
  }

  const canPlace = live.length > 0 && pricing.ready && !!method && !place.isPending;
  return (
    <div className="mx-auto max-w-[1280px] px-6 pt-[18px] pb-[60px] max-md:px-3">
      <h1 className="m-0 mb-4 text-3xl font-bold text-strong">{t('checkout.title')}</h1>
      <div className="grid grid-cols-[minmax(0,1fr)_380px] gap-5 items-start max-[900px]:grid-cols-1">
        <div>
          <AddressCard
            address={address}
            loading={addresses.isPending}
            onChange={() => setAddrOpen(true)}
          />
          {groups.map((g, i) => (
            <ShopOrderCard
              key={g.shop.id}
              group={g}
              index={i + 1}
              count={groups.length}
              dead={dead}
              closed={closed}
              perLine={price.perLine}
              shopCut={price.shopByShop[g.shop.id] ?? 0}
              shipCut={price.shipCutByShop[g.shop.id] ?? 0}
              shipFee={pricing.shipOfShop(g.shop.id)}
              freeByShop={pricing.freeByShop(g.shop.id)}
              freeShipGap={pricing.freeShipGap(g.shop.id)}
              estimatedShip={pricing.estimatedShip(g.shop.id)}
              carriers={pricing.carriersOfShop(g.shop.id)}
              selectedCarrier={carriers[g.shop.id] ?? pricing.selectedCarrierOfShop(g.shop.id)}
              onSelectCarrier={(carrier) =>
                setCarriers((prev) =>
                  prev[g.shop.id] === carrier ? prev : { ...prev, [g.shop.id]: carrier },
                )
              }
              vouchersOn={pricing.discountsOn}
              lineTotals={pricing.lineTotals}
              flashPrices={pricing.flashPrices}
              note={notes[g.shop.id] ?? ''}
              onNote={(v) => setNote(g.shop.id, v)}
              onShopVoucher={() => setPicker({ mode: 'shop', shopId: g.shop.id })}
              onDrop={drop}
            />
          ))}
          {pricing.discountsOn && (
            <>
              <PlatformVoucherCard
                price={price}
                extraSaving={saving}
                warnings={pricing.warnings}
                onOpen={() => setPicker({ mode: 'platform' })}
                onBest={() =>
                  pricing.setSelection(
                    pricing.best
                      ? pricing.best.selection
                      : bestVouchers(pricing.lines, pricing.ctx),
                  )
                }
              />
              <PointsCard
                balance={pricing.pointsBalance}
                price={price}
                on={pricing.usePoints}
                onToggle={() => pricing.setUsePoints(!pricing.usePoints)}
              />
            </>
          )}
          <PaymentMethodList
            options={paymentMethods}
            value={method}
            onChange={setMethod}
            onReduceCoins={(m, amount) => {
              pricing.limitPoints(price.pointsDiscount - amount);
              setMethod(m);
            }}
          />
        </div>
        <CheckoutSummary
          price={price}
          orderCount={groupByShop(live).length}
          itemCount={live.length}
          method={method}
          canPlace={canPlace}
          placing={place.isPending}
          deadline={HOLD_TIMER_BEFORE_ORDER ? deadline : undefined}
          onRenew={
            HOLD_TIMER_BEFORE_ORDER ? () => setDeadline(holdDeadline(Date.now())) : undefined
          }
          onPlace={submit}
        />
      </div>

      <div className="tr-paybar">
        <div>
          <small>{t('cart.bar.total')}</small>
          <b>{formatVND(price.total, { locale })}</b>
        </div>
        <Button size="lg" disabled={!canPlace} loading={place.isPending} onClick={submit}>
          {t('checkout.place.short')}
        </Button>
      </div>

      {placed && <PaymentFlow session={placed} onClose={() => setPlaced(null)} />}
      <AddressModal
        open={addrOpen}
        onClose={() => setAddrOpen(false)}
        selectedId={address?.id ?? null}
        onSelect={setAddress}
      />
      <VoucherPicker
        open={picker !== null}
        onClose={() => setPicker(null)}
        title={t(picker?.mode === 'shop' ? 'cart.picker.shop_title' : 'cart.picker.platform_title')}
        mode={picker?.mode ?? 'platform'}
        shopId={picker?.mode === 'shop' ? picker.shopId : null}
        lines={
          picker?.mode === 'shop'
            ? pricing.lines.filter((l) => l.shopId === picker.shopId)
            : pricing.lines
        }
        selection={pricing.selection}
        ctx={pricing.ctx}
        onFound={pricing.addVoucher}
        onConfirm={pricing.setSelection}
        serverScope={pricing.pickerScope}
      />
    </div>
  );
}

function CheckoutSkeleton() {
  const { t } = useT();
  return (
    <div className="mx-auto max-w-[1280px] px-6 pt-[18px] max-md:px-3" aria-busy="true">
      <h1 className="m-0 mb-4 text-3xl font-bold text-strong">{t('checkout.title')}</h1>
      <div className="grid grid-cols-[minmax(0,1fr)_380px] gap-5 max-[900px]:grid-cols-1">
        <div className="grid gap-3.5">
          <Skeleton className="h-[76px]" rounded="lg" />
          <Skeleton className="h-[260px]" rounded="lg" />
        </div>
        <Skeleton className="h-[360px]" rounded="lg" />
      </div>
    </div>
  );
}

export default function CheckoutPage() {
  return (
    <Providers>
      <CheckoutScreen />
    </Providers>
  );
}
