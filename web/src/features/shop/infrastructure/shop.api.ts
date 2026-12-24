// Shop công khai + theo dõi shop. Trang shop: nối API thật khi PUBLIC_REAL_API có `shop` (/api/v1/public/shops — API_SPEC
// 5.11, 5.12; plan 2026-11-17 C07.06). Theo dõi shop (API_SPEC 3.11 — UC-SOC-06): nối API thật khi có `follow`.
import { api, getCursorPage, request } from '@/shared/api/http';
import { mockDelay, mockFail, paginateCursor } from '@/shared/api/mock';
import type { CursorPage } from '@/shared/api/types';
import { env, isMocked } from '@/shared/config/env';
import type { Shop } from '../domain/shop.types';
import type { FeaturedShopDto, FollowedShopDto, ShopPageDto } from './shop.dto';
import { fromFeaturedShopDto, fromFollowedShop, fromShopPageDto, toShop } from './shop.mapper';
import { setMockFollow, shopDtos } from './shop.mock';

const baseUrl = () =>
  typeof window === 'undefined' ? (env.INTERNAL_API_URL ?? env.PUBLIC_API_URL) : env.PUBLIC_API_URL;

const SHOP_MOCK = isMocked('shop');

export async function getShop(id: number): Promise<Shop> {
  if (SHOP_MOCK) {
    await mockDelay();
    const s = shopDtos().find((x) => x.id === id);
    if (!s) mockFail('GNE-VND-4041', { status: 404, message: 'Shop not found' });
    return toShop(s);
  }
  return fromShopPageDto(
    (await request<ShopPageDto>(`/public/shops/${id}`, { auth: false, baseUrl: baseUrl() })).data,
  );
}

/** Shop đã xác minh nổi bật (trang chủ "Shop đã xác minh"). */
export async function listShops(): Promise<Shop[]> {
  if (SHOP_MOCK) {
    await mockDelay();
    return shopDtos().map(toShop);
  }
  return (
    await request<FeaturedShopDto[]>('/public/shops', {
      auth: false,
      baseUrl: baseUrl(),
      query: { featured: true, limit: 24 },
    })
  ).data.map(fromFeaturedShopDto);
}

const FOLLOW_MOCK = isMocked('follow');

/** "Shop đang theo dõi": mới theo dõi trước, mỗi lần 20 shop + tổng số cho tiêu đề (`summary.total`). */
export interface FollowedShops extends CursorPage<Shop> {
  total: number;
}

export async function listFollowedShops(cursor: string | null): Promise<FollowedShops> {
  if (FOLLOW_MOCK) {
    await mockDelay();
    const items = shopDtos()
      .filter((s) => s.followed)
      .map(toShop);
    return { ...paginateCursor(items, { cursor }), total: items.length };
  }
  const res = await getCursorPage<FollowedShopDto, Shop>('/me/following', fromFollowedShop, {
    query: { limit: 20, cursor },
  });
  return { ...res, total: Number(res.summary.total ?? res.items.length) };
}

/** GET /me/following/shop-ids — tập shop_id đang theo dõi (tô nút Theo dõi). */
export async function fetchFollowedShopIds(): Promise<number[]> {
  if (FOLLOW_MOCK) {
    return shopDtos()
      .filter((s) => s.followed)
      .map((s) => s.id);
  }
  return api.get<number[]>('/me/following/shop-ids');
}

/** PUT / DELETE /me/following/{shop_id} — idempotent; shop của chính mình → 409 GNE-SOC-4095; shop ngừng hoạt động → 404. */
export async function setFollow(id: number, on: boolean): Promise<void> {
  if (FOLLOW_MOCK) {
    await mockDelay(150);
    setMockFollow(id, on);
    return;
  }
  if (on) await api.put(`/me/following/${id}`);
  else await api.delete(`/me/following/${id}`);
}
