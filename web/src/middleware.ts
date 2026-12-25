import { AsyncLocalStorage } from 'node:async_hooks';
import type { APIContext } from 'astro';
import { defineMiddleware } from 'astro:middleware';
import { isUnavailableError } from '@/shared/api/page-error';
import { registerServerContext, type ServerContext } from '@/shared/api/server-context';
import { isProtectedPath, LOGGED_IN_COOKIE } from '@/shared/auth/session';
import { LANG_COOKIE, registerServerLocale, toLocale, type Locale } from '@/shared/lib/locale';

// Middleware (plan G07.10; TS 2.4, 5.4; plan 2026-12-23 N01):
// 1. Đọc cookie `lang` → locals.lang; mọi t() / format khi SSR lấy đúng ngôn ngữ của request này
//    qua AsyncLocalStorage (không dùng biến toàn cục — tránh lẫn giữa các request song song).
// 2. Giữ địa chỉ của khách để gửi kèm khi web gọi backend thay khách — không có thì mọi khách chung một hạn mức.
// 3. Chuyển hướng tới /auth/login?next= khi chưa có cờ đăng nhập — CHỈ để tiện cho người dùng (UX);
//    server luôn kiểm @PreAuthorize (NFR-13).
// 4. Backend bận hoặc tắt trong lúc dựng trang → trang 503, không phải 404 hay trang trắng.

const requestScope = new AsyncLocalStorage<ServerContext & { locale: Locale }>();
registerServerLocale(() => requestScope.getStore()?.locale);
registerServerContext(() => requestScope.getStore());

/** Trang cần đăng nhập. Giỏ hàng cho phép khách vãng lai (giỏ khách, LUU_TRU_DU_LIEU 6.3). */
export const needsLogin = isProtectedPath;

const BUSY_PAGE = '/503';

/** Có proxy thì gửi tiếp nguyên chuỗi; không có (máy dev) thì lấy địa chỉ kết nối. */
function forwardedFor(context: APIContext): string | null {
  const chain = context.request.headers.get('x-forwarded-for');
  if (chain?.trim()) return chain.trim();
  try {
    return context.clientAddress;
  } catch {
    return null; // adapter không biết địa chỉ (dựng tĩnh)
  }
}

export const onRequest = defineMiddleware((context, next) => {
  const lang = toLocale(context.cookies.get(LANG_COOKIE)?.value);
  context.locals.lang = lang;

  const { pathname, search } = context.url;
  if (needsLogin(pathname) && !context.cookies.has(LOGGED_IN_COOKIE)) {
    return context.redirect(`/auth/login?next=${encodeURIComponent(pathname + search)}`, 302);
  }
  const scope = { locale: lang, forwardedFor: forwardedFor(context), memo: new Map() };
  return requestScope.run(scope, async () => {
    try {
      return await next();
    } catch (e) {
      if (!isUnavailableError(e) || pathname === BUSY_PAGE) throw e;
      console.error(`[ssr] ${pathname}: backend không phục vụ được`, e);
      context.locals.requested = pathname + search;
      return context.rewrite(BUSY_PAGE);
    }
  });
});
