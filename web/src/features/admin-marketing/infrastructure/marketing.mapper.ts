import { isoDateVN } from '@/shared/lib/format';
import type {
  AdminBanner,
  FlashCampaign,
  FlashCampaignDetail,
  PlatformNotification,
  PlatformNotificationDetail,
  PlatformVoucher,
  PlatformVoucherInput,
} from '../domain/marketing.types';
import type {
  AdminBannerDto,
  FlashCampaignDetailDto,
  FlashCampaignDto,
  PlatformNotificationDetailDto,
  PlatformNotificationDto,
  PlatformVoucherDto,
  PlatformVoucherInputDto,
} from './marketing.dto';

export const toVoucher = (d: PlatformVoucherDto): PlatformVoucher => ({
  id: d.id,
  title: d.title,
  code: d.code,
  discountType: d.discount_type,
  discountValue: d.discount_value,
  minOrderValue: d.min_order_value,
  maxDiscount: d.max_discount,
  usage: d.usage,
  usagePerUser: d.usage_per_user,
  validFrom: d.valid_from,
  validTo: d.valid_to,
  status: d.status,
  isCoinReward: d.is_coin_reward ?? false,
});

/** "YYYY-MM-DD" (giờ VN) ⇄ ISO đầu / cuối ngày. */
const dayStart = (d: string) => `${d}T00:00:00+07:00`;
const dayEnd = (d: string) => `${d}T23:59:59+07:00`;
const dayOf = (iso: string) => isoDateVN(new Date(iso));
/** Bắt đầu hôm nay → thời điểm hiện tại (API không nhận quá khứ khi tạo — 11.14). */
/** Ngày không đổi khi sửa → gửi lại mốc ISO gốc (server khóa đổi giờ của voucher đang chạy — 11.14). */
const keep = (day: string, iso: string | undefined, fallback: string) =>
  iso && day && dayOf(iso) === day ? iso : fallback;
const startOf = (d: string) => (d && d === isoDateVN() ? new Date().toISOString() : dayStart(d));

export const toVoucherInputDto = (v: PlatformVoucherInput): PlatformVoucherInputDto => ({
  title: v.title.trim(),
  code: v.code,
  discount_type: v.discountType,
  discount_value: v.discountType === 'FREESHIP' ? 0 : (v.discountValue ?? 0),
  max_discount: v.maxDiscount,
  min_order_value: v.minOrderValue ?? 0,
  usage_limit: v.usageLimit ?? 0,
  usage_per_user: v.usagePerUser ?? 1,
  budget: v.budget,
  valid_from: keep(v.validFrom, v.validFromIso, startOf(v.validFrom)),
  valid_to: keep(v.validTo, v.validToIso, dayEnd(v.validTo)),
  scope: v.scope,
  category_ids: v.scope === 'CATEGORY' ? v.categoryIds : [],
  excluded_category_ids: v.excludedCategoryIds,
  // Chỉ voucher freeship chọn được phạm vi shop (policy 5.3)
  ...(v.discountType === 'FREESHIP'
    ? {
        vendor_scope: v.vendorScope,
        vendor_ids: v.vendorScope === 'SELECTED' ? v.vendors.map((s) => s.id) : [],
        excluded_vendor_ids: v.vendorScope === 'EXCLUDED' ? v.excludedVendors.map((s) => s.id) : [],
      }
    : {}),
  // Voucher sàn luôn do Genie chịu 100% (policy mục 3)
  funded_by: 'PLATFORM',
});

const shopsOf = (ids: number[] | undefined, refs: { id: number; name: string }[] | undefined) =>
  (ids ?? []).map((id) => refs?.find((r) => r.id === id) ?? { id, name: `#${id}` });

export const toVoucherInput = (d: PlatformVoucherInputDto): PlatformVoucherInput => ({
  title: d.title,
  code: d.code,
  discountType: d.discount_type,
  discountValue: d.discount_type === 'FREESHIP' ? null : d.discount_value,
  maxDiscount: d.max_discount,
  minOrderValue: d.min_order_value,
  usageLimit: d.usage_limit,
  usagePerUser: d.usage_per_user,
  budget: d.budget,
  validFrom: dayOf(d.valid_from),
  validTo: dayOf(d.valid_to),
  scope: d.scope,
  categoryIds: d.category_ids,
  excludedCategoryIds: d.excluded_category_ids,
  vendorScope: d.vendor_scope ?? 'ALL',
  vendors: shopsOf(d.vendor_ids, d.vendor_refs),
  excludedVendors: shopsOf(d.excluded_vendor_ids, d.vendor_refs),
  lockedFields: d.locked_fields ?? [],
  validFromIso: d.valid_from,
  validToIso: d.valid_to,
});

export const toCampaign = (d: FlashCampaignDto): FlashCampaign => ({
  id: d.id,
  name: d.name,
  startsAt: d.starts_at,
  endsAt: d.ends_at,
  status: d.status,
  itemCount: d.item_count ?? 0,
});

export const toCampaignDetail = (d: FlashCampaignDetailDto): FlashCampaignDetail => ({
  ...toCampaign(d),
  itemCount: d.item_count ?? d.items.length,
  maxItemsPerShop: d.max_items_per_shop,
  registrationDeadline: d.registration_deadline,
  items: d.items.map((i) => ({
    id: i.id,
    productId: i.product_id,
    productName: i.variant_name ? `${i.product_name} — ${i.variant_name}` : i.product_name,
    shopName: i.shop_name,
    referencePrice: i.reference_price,
    flashPrice: i.flash_price,
    flashStock: i.flash_stock,
    status: i.status,
    meetsDiscountRule: i.meets_discount_rule,
  })),
});

export const toBanner = (d: AdminBannerDto): AdminBanner => ({
  id: String(d.id),
  title: d.title,
  imageUrl: d.image_url,
  mobileImageUrl: d.mobile_image_url,
  targetUrl: d.target_url,
  position: d.position,
  category: d.category
    ? { id: d.category.id, name: d.category.name ?? '', slug: d.category.slug ?? '' }
    : null,
  sortOrder: d.sort_order,
  // màn quản lý làm việc theo ngày; API trả giờ +07:00 nên 10 ký tự đầu là ngày Việt Nam
  startsAt: d.starts_at.slice(0, 10),
  endsAt: d.ends_at.slice(0, 10),
  active: d.is_active,
  state: d.state,
  impressions: d.impressions,
  clicks: d.clicks,
});

export const toNotification = (d: PlatformNotificationDto): PlatformNotification => ({
  id: d.id,
  code: d.code,
  title: d.title,
  contentPreview: d.content_preview,
  imageUrl: d.image_url,
  target: d.target,
  createdBy: d.created_by,
  sendAt: d.send_at,
  scheduled: d.is_scheduled,
  readCount: d.read_count,
  reachCount: d.reach_count,
});

export const toNotificationDetail = (
  d: PlatformNotificationDetailDto,
): PlatformNotificationDetail => ({
  ...toNotification(d),
  contentHtml: d.content_html,
  recipientEmails: d.recipient_emails,
});
