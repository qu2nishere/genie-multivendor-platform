// Hoa hồng riêng của shop (API_SPEC 11.8) — cùng nhóm cờ `commission` với cấu hình hoa hồng.
import { api, getPage } from '@/shared/api/http';
import { mockDelay, mockFail, mockState } from '@/shared/api/mock';
import { isMocked } from '@/shared/config/env';
import { slugify } from '@/shared/lib/slug';
import type { ShopCommission } from '../domain/shop-commission.rules';

const MOCK = isMocked('commission');

interface ShopCommissionDto {
  shop_id: number;
  shop_name: string;
  rate: number | null;
}

const toDomain = (d: ShopCommissionDto): ShopCommission => ({
  shopId: d.shop_id,
  shopName: d.shop_name,
  rate: d.rate,
});

const store = mockState<ShopCommissionDto[]>('admin.shop_commission', () => [
  { shop_id: 1, shop_name: 'TechZone Official', rate: 3 },
  { shop_id: 2, shop_name: 'Bếp Nhà Mộc', rate: null },
  { shop_id: 3, shop_name: 'Gốm Bát Tràng Xưa', rate: 0 },
  { shop_id: 4, shop_name: 'Shop Mai Trần', rate: null },
]);

export interface ShopCommissionPage {
  items: ShopCommission[];
  page: number;
  totalPages: number;
}

/** `q` rỗng → shop đang có mức riêng; có `q` → mọi shop đã duyệt khớp tên. */
export async function listShopCommissions(q: string, page: number): Promise<ShopCommissionPage> {
  if (MOCK) {
    await mockDelay(120);
    const s = slugify(q);
    const items = store
      .get()
      .filter((x) => (s ? slugify(x.shop_name).includes(s) : x.rate !== null))
      .map(toDomain);
    return { items, page: 1, totalPages: 1 };
  }
  const r = await getPage<ShopCommissionDto, ShopCommission>('/admin/shop-commissions', toDomain, {
    query: { q: q || undefined, page, size: 20 },
  });
  return { items: r.items, page: r.page, totalPages: r.total_pages };
}

/** `rate = null` → bỏ mức riêng, quay về tỷ lệ ngành. */
export async function changeShopCommission(
  shopId: number,
  rate: number | null,
  reason: string,
): Promise<ShopCommission> {
  if (MOCK) {
    await mockDelay(200);
    const cur = store.get();
    const hit = cur.find((x) => x.shop_id === shopId);
    if (!hit) return mockFail('GNE-SYS-4040');
    const next = { ...hit, rate };
    store.set(cur.map((x) => (x.shop_id === shopId ? next : x)));
    return toDomain(next);
  }
  return toDomain(
    await api.patch<ShopCommissionDto>(`/admin/shops/${shopId}/commission`, { rate, reason }),
  );
}
