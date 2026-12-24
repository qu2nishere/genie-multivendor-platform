// Voucher của người dùng: kho voucher, lưu voucher, vé "Lưu" ở trang chủ / shop / chiến dịch. Nối thật theo cờ `vouchers`
// (plan 2026-11-26 voucher V08, D21 — API_SPEC 3.14, 5.13). Voucher Picker (6.9) nối thật theo cờ `checkout-vouchers`
// (plan C6 D7, X08.01).
import { api, getAllPages, getPage, request } from '@/shared/api/http';
import { env, isMocked } from '@/shared/config/env';
import { mockDelay, mockFail, mockState, paginatePage } from '@/shared/api/mock';
import type { Page } from '@/shared/api/types';
import { activityStore } from '@/shared/api/mock/activity';
import { formatNumber, formatVND } from '@/shared/lib/format';
import type { ApplicableVoucher, PickerScope, Voucher } from '../domain/voucher.types';
import type {
  ApiVoucherDto,
  ApplicableVoucherDto,
  ApplicableVouchersRequestDto,
} from './voucher.api-dto';
import { fromApiVoucher, toApplicable } from './voucher.api-mapper';
import type { VoucherDto } from './voucher.dto';
import { toVoucher } from './voucher.mapper';

/** Voucher phía khách còn mock không (cờ `PUBLIC_REAL_API=…,vouchers`). */
export const VOUCHERS_MOCKED = isMocked('vouchers');
import { VOUCHER_DTOS } from './voucher.mock';

// Mã đã lưu trong phiên mock (giữ qua các trang trong tab)
const savedDb = mockState<string[]>('vouchers.saved', () =>
  VOUCHER_DTOS.filter((v) => v.saved).map((v) => v.code),
);
const savedCodes = {
  has: (c: string) => savedDb.get().includes(c),
  add: (c: string) => void savedDb.set([...savedDb.get().filter((x) => x !== c), c]),
  delete: (c: string) => void savedDb.set(savedDb.get().filter((x) => x !== c)),
};
const withSaved = (d: VoucherDto): VoucherDto => ({ ...d, saved: savedCodes.has(d.code) });

/** Voucher đổi từ Điểm trong phiên mock (coins ghi vào kho "hoạt động"). */
function redeemedDtos(): VoucherDto[] {
  return (activityStore.get().redeemed ?? []).map((r) => ({
    id: r.id,
    code: r.code,
    kind: 'platform',
    shop_id: null,
    amount_label: `-${r.value / 1000}k`,
    label: `Giảm ${formatVND(r.value, { locale: 'vi' })}`,
    condition_label: 'Đơn từ 50.000₫',
    type: 'FIXED',
    value: r.value,
    cap: null,
    min_order: 50000,
    categories: null,
    excluded: null,
    valid_from: r.created_at.slice(0, 10),
    expires_at: '2026-12-31',
    scope_label: 'Toàn sàn',
    sponsor_label: 'Đổi từ Điểm Genie',
    content: `Đổi từ ${formatNumber(r.cost, { locale: 'vi' })} Điểm, dùng 1 lần.`,
    saved: true,
    status: 'active',
    used_count: 0,
    usage_limit: 1,
  }));
}

const mockWallet = () =>
  [...redeemedDtos(), ...VOUCHER_DTOS.map(withSaved).filter((v) => v.saved)].map(toVoucher);

/** Kho Voucher: MỌI voucher còn dùng được — Giỏ và Thanh toán cần đủ để chọn mã tốt nhất. */
export async function listMyVouchers(): Promise<Voucher[]> {
  if (VOUCHERS_MOCKED) {
    await mockDelay();
    return mockWallet().filter((v) => v.status === 'active' || v.status === 'upcoming');
  }
  return getAllPages<ApiVoucherDto, Voucher>('/me/vouchers', fromApiVoucher, {
    query: { state: 'AVAILABLE' },
    size: 50,
  });
}

export type VoucherHistoryState = 'expired' | 'used';

/** Lịch sử voucher (Hết hiệu lực / Đã dùng) — mỗi lần 20 mã, nút "Xem thêm". */
export async function listVoucherHistory(
  state: VoucherHistoryState,
  page: number,
): Promise<Page<Voucher>> {
  if (VOUCHERS_MOCKED) {
    await mockDelay();
    return paginatePage(
      mockWallet().filter((v) => v.status === state),
      { page },
    );
  }
  return getPage<ApiVoucherDto, Voucher>('/me/vouchers', fromApiVoucher, {
    query: { state: state.toUpperCase(), page, size: 20 },
  });
}

/** Voucher theo mã (để hiện trạng thái đã lưu của ticket trên trang chủ / shop / chiến dịch). */
export async function getVouchersByCodes(codes: string[]): Promise<Voucher[]> {
  if (VOUCHERS_MOCKED) {
    await mockDelay(80);
    return VOUCHER_DTOS.filter((v) => codes.includes(v.code))
      .map(withSaved)
      .map(toVoucher);
  }
  if (!codes.length) return [];
  return (
    await api.get<ApiVoucherDto[]>('/public/vouchers', { query: { codes: codes.join(',') } })
  ).map(fromApiVoucher);
}

/** Lưu voucher vào Kho Voucher; đã lưu → GNE-VCH-4091, mã không tồn tại → GNE-VCH-4041. */
export async function saveVoucher(code: string): Promise<void> {
  if (VOUCHERS_MOCKED) {
    await mockDelay(150);
    if (!VOUCHER_DTOS.some((v) => v.code === code)) mockFail('GNE-VCH-4041');
    if (savedCodes.has(code)) mockFail('GNE-VCH-4091');
    savedCodes.add(code);
    return;
  }
  await api.post('/me/vouchers', { code: code.trim().toUpperCase() });
}

/** Voucher shop đang chạy (trang shop) — công khai, gọi được từ SSR. */
export async function listShopVouchers(shopId: number): Promise<Voucher[]> {
  if (VOUCHERS_MOCKED) {
    await mockDelay(80);
    return VOUCHER_DTOS.filter((v) => v.shop_id === shopId && v.status === 'active').map(toVoucher);
  }
  const baseUrl =
    typeof window === 'undefined'
      ? (env.INTERNAL_API_URL ?? env.PUBLIC_API_URL)
      : env.PUBLIC_API_URL;
  // API 5.13 (sửa đường dẫn lệch spec — handoff): SSR gọi không token → không có is_saved
  return (
    await request<ApiVoucherDto[]>('/public/vouchers', {
      auth: false,
      baseUrl,
      query: { shop_id: shopId },
    })
  ).data.map(fromApiVoucher);
}

/**
 * "Mã giảm giá hot" trang chủ (API 5.13 `featured=true`) — gọi được từ SSR (không token). Mock: `null` để trang dùng dải
 * vé mẫu của prototype.
 */
export async function listFeaturedVouchers(limit = 4): Promise<Voucher[] | null> {
  if (VOUCHERS_MOCKED) return null;
  const baseUrl =
    typeof window === 'undefined'
      ? (env.INTERNAL_API_URL ?? env.PUBLIC_API_URL)
      : env.PUBLIC_API_URL;
  try {
    return (
      await request<ApiVoucherDto[]>('/public/vouchers', {
        auth: false,
        baseUrl,
        query: { featured: true, limit },
      })
    ).data.map(fromApiVoucher);
  } catch {
    return []; // trang chủ không được hỏng vì dải voucher
  }
}

/**
 * Tra voucher theo mã để "Áp dụng" trong Voucher Picker (POST /me/checkout/applicable-vouchers với
 * `code`, API_SPEC 6.9) — trả cả voucher chưa lưu. Không tồn tại → GNE-VCH-4041.
 */
export async function findVoucherByCode(
  code: string,
  cartItemIds: number[] = [],
): Promise<Voucher> {
  const c = code.trim().toUpperCase();
  if (isMocked('checkout-vouchers')) {
    await mockDelay(150);
    const d = VOUCHER_DTOS.find((v) => v.code === c);
    if (!d || d.status === 'expired' || d.status === 'used') mockFail('GNE-VCH-4041');
    return toVoucher(withSaved(d));
  }
  const list = await api.post<ApplicableVoucherDto[]>('/me/checkout/applicable-vouchers', {
    code: c,
    scope: 'PLATFORM',
    cart_item_ids: cartItemIds,
  });
  if (!list[0]) mockFail('GNE-VCH-4041');
  return fromApiVoucher(list[0].voucher);
}

/** Lựa chọn hiện tại cho 6.9 (id số; mã không phải số bị bỏ). */
export interface PickerSelection {
  platform: string | null;
  freeship: string | null;
  shop: Record<number, string>;
}

const idOf = (v: string | null | undefined): number | null => {
  const n = Number(v);
  return v != null && Number.isFinite(n) && n > 0 ? n : null;
};

/**
 * POST /me/checkout/applicable-vouchers (6.9) — danh sách mã cho Voucher Picker: dùng được không, lý do, số giảm ước
 * tính, có thuộc bộ tốt nhất. `code` → chỉ mã đó (kể cả chưa lưu); không có → 404 GNE-VCH-4041.
 */
export async function listApplicableVouchers(
  scope: PickerScope,
  mode: 'platform' | 'shop',
  shopId: number | null,
  selection: PickerSelection | null,
  code: string | null = null,
): Promise<ApplicableVoucher[]> {
  const body: ApplicableVouchersRequestDto = {
    cart_item_ids: scope.cartItemIds,
    address_id: scope.addressId,
    scope: mode === 'shop' ? 'SHOP' : 'PLATFORM',
    shop_id: mode === 'shop' ? shopId : null,
    current_selection: selection
      ? {
          platform_voucher_id: idOf(selection.platform),
          freeship_voucher_id: idOf(selection.freeship),
          shop_vouchers: Object.entries(selection.shop)
            .map(([sid, v]) => ({ shop_id: Number(sid), voucher_id: idOf(v) }))
            .filter((x): x is { shop_id: number; voucher_id: number } => x.voucher_id != null),
        }
      : null,
    code: code ? code.trim().toUpperCase() : null,
    carriers: Object.entries(scope.carriers ?? {}).map(([sid, carrier]) => ({
      shop_id: Number(sid),
      carrier,
    })),
  };
  return (await api.post<ApplicableVoucherDto[]>('/me/checkout/applicable-vouchers', body)).map(
    toApplicable,
  );
}

/** DELETE /me/vouchers/{id} — xóa khỏi Kho Voucher. */
export async function removeVoucher(v: Pick<Voucher, 'id' | 'code'>): Promise<void> {
  if (VOUCHERS_MOCKED) {
    await mockDelay(150);
    savedCodes.delete(v.code);
    return;
  }
  await api.delete(`/me/vouchers/${v.id}`);
}
