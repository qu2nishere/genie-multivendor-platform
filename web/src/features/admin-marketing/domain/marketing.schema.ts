// Form Flash Sale, banner, thông báo sàn (zod; API 11.15–11.17). Form voucher sàn dùng lược đồ chung
// của seller-promotions (`voucherSchemaFor('platform')`).
import { z } from 'zod';
import { DAY_MS, earliestLocalVN, localToIso, todayVN } from '@/shared/lib/vnDate';
import { BANNER_POSITIONS, plainText, TITLE_MAX } from './marketing.rules';

/** Một khung giờ Flash Sale dài tối đa 24 giờ (API 11.15). */
export const FLASH_MAX_MS = DAY_MS;
/** Hẹn giờ gửi: sau hiện tại ít nhất 1 phút, trong vòng 90 ngày (API 11.17). */
export const SEND_MIN_LEAD_MS = 60_000;
export const SEND_MAX_LEAD_DAYS = 90;
const msOf = (local: string) => new Date(localToIso(local)).getTime();

export const flashSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(1, 'admin-marketing.flash.err.name')
      .max(100, 'admin-marketing.flash.err.name_long'),
    startsAt: z.string().min(1, 'admin-marketing.flash.err.time'),
    endsAt: z.string().min(1, 'admin-marketing.flash.err.time'),
    maxItemsPerShop: z
      .number({ invalid_type_error: 'admin-marketing.flash.err.max' })
      .int()
      .min(1, 'admin-marketing.flash.err.max')
      .max(100, 'admin-marketing.flash.err.max'),
    registrationDeadline: z.string().min(1, 'admin-marketing.flash.err.deadline'),
  })
  .refine((v) => !v.startsAt || msOf(v.startsAt) > Date.now(), {
    path: ['startsAt'],
    message: 'ui.date.past',
  })
  .refine((v) => !v.startsAt || !v.endsAt || v.endsAt > v.startsAt, {
    path: ['endsAt'],
    message: 'admin-marketing.flash.err.order',
  })
  .refine((v) => !v.startsAt || !v.endsAt || msOf(v.endsAt) - msOf(v.startsAt) <= FLASH_MAX_MS, {
    path: ['endsAt'],
    message: 'admin-marketing.flash.err.too_long',
  })
  .refine((v) => !v.registrationDeadline || v.registrationDeadline >= todayVN(), {
    path: ['registrationDeadline'],
    message: 'ui.date.past',
  })
  .refine(
    (v) =>
      !v.startsAt || !v.registrationDeadline || v.registrationDeadline <= v.startsAt.slice(0, 10),
    {
      path: ['registrationDeadline'],
      message: 'admin-marketing.flash.err.deadline_after',
    },
  );
export type FlashValues = z.infer<typeof flashSchema>;

const bannerBase = z
  .object({
    title: z
      .string()
      .trim()
      .min(1, 'admin-marketing.banner.err.title')
      .max(120, 'admin-marketing.banner.err.title'),
    hasImage: z.boolean().refine((x) => x, 'admin-marketing.banner.err.image'),
    targetUrl: z.string().trim().min(1, 'admin-marketing.banner.err.link'),
    position: z.enum(BANNER_POSITIONS as [string, ...string[]]),
    categoryId: z.number().nullable(),
    sortOrder: z.number().int().min(1).max(999),
    startsAt: z.string().min(1, 'admin-marketing.banner.err.date'),
    endsAt: z.string().min(1, 'admin-marketing.banner.err.date'),
    active: z.boolean(),
  })
  .refine((v) => !v.startsAt || !v.endsAt || v.endsAt > v.startsAt, {
    path: ['endsAt'],
    message: 'admin-marketing.banner.err.date_order',
  })
  .refine((v) => v.position !== 'CATEGORY_TOP' || v.categoryId !== null, {
    path: ['categoryId'],
    message: 'admin-marketing.banner.err.category',
  });
export type BannerValues = z.infer<typeof bannerBase>;

/**
 * Không nhận ngày đã qua. Khi sửa chỉ kiểm ngày vừa đổi (`current` = ngày đang lưu), để banner đang chạy hoặc đã hết hạn
 * vẫn sửa được nội dung — cùng quy tắc với API 11.16.
 */
export const bannerSchemaFor = (current: Pick<BannerValues, 'startsAt' | 'endsAt'> | null) =>
  bannerBase.superRefine((v, ctx) => {
    const today = todayVN();
    for (const key of ['startsAt', 'endsAt'] as const)
      if (v[key] && v[key] !== current?.[key] && v[key] < today)
        ctx.addIssue({ code: z.ZodIssueCode.custom, path: [key], message: 'ui.date.past' });
  });

export const notificationSchema = z
  .object({
    target: z.enum(['ALL', 'CUSTOMER', 'VENDOR', 'SPECIFIC_USERS']),
    emailsText: z.string(),
    title: z
      .string()
      .trim()
      .min(1, 'admin-marketing.notif.err.title')
      .max(TITLE_MAX, 'admin-marketing.notif.err.title_long'),
    contentHtml: z
      .string()
      .refine((h) => plainText(h).length > 0, 'admin-marketing.notif.err.content'),
    sendAt: z.string(),
  })
  .refine((v) => v.target !== 'SPECIFIC_USERS' || v.emailsText.trim().length > 0, {
    path: ['emailsText'],
    message: 'admin-marketing.notif.err.emails',
  })
  .refine((v) => !v.sendAt || msOf(v.sendAt) >= Date.now() + SEND_MIN_LEAD_MS, {
    path: ['sendAt'],
    message: 'ui.date.too_soon',
  })
  .refine((v) => !v.sendAt || msOf(v.sendAt) <= Date.now() + SEND_MAX_LEAD_DAYS * DAY_MS, {
    path: ['sendAt'],
    message: 'admin-marketing.notif.err.send_too_late',
  });

/** Giới hạn của ô hẹn giờ gửi, tính lúc vẽ ô. */
export const sendAtLimits = (now: Date = new Date()) => ({
  min: earliestLocalVN(now, SEND_MIN_LEAD_MS),
  max: earliestLocalVN(now, SEND_MAX_LEAD_DAYS * DAY_MS - 60_000),
});
export type NotificationValues = z.infer<typeof notificationSchema>;
