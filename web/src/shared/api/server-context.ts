// Ngữ cảnh của request đang được SSR (plan 2026-12-23 N01). Middleware đăng ký getter đọc AsyncLocalStorage;
// file này không import node:* vì http.ts cũng nằm trong bundle trình duyệt.
import type { ApiResponse } from './types';

export interface ServerContext {
  /**
   * Chuỗi `X-Forwarded-For` nhận từ nginx (hoặc địa chỉ kết nối khi không có proxy). Gửi tiếp NGUYÊN VĂN cho backend:
   * backend đọc từ phải sang và tự quyết định địa chỉ nào tin được (ClientInfoResolver) — web không tự chọn.
   */
  forwardedFor: string | null;
  /** GET công khai đã gọi trong request này: URL → kết quả, để các khối của một trang không gọi lặp. */
  memo: Map<string, Promise<ApiResponse<unknown>>>;
}

let getter: (() => ServerContext | undefined) | null = null;

export function registerServerContext(g: () => ServerContext | undefined): void {
  getter = g;
}

/** Ngữ cảnh SSR hiện tại; trong trình duyệt luôn là undefined. */
export function serverContext(): ServerContext | undefined {
  return typeof window === 'undefined' ? getter?.() : undefined;
}

/** Header gửi kèm khi web gọi backend thay khách. */
export function forwardedHeaders(): Record<string, string> {
  const ip = serverContext()?.forwardedFor;
  return ip ? { 'X-Forwarded-For': ip } : {};
}
