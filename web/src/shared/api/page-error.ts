// Lỗi API khi dựng trang SSR → trang nào, mã HTTP nào (plan 2026-12-23 N01.06).
// Chỉ "không có dữ liệu" mới là 404; backend bận / tắt là 503 để khách và máy tìm kiếm biết mà quay lại.
import { CLIENT_ERROR, isApiError } from './errors';

/** Backend trả lời là không có thứ đang tìm. Trang gọi hàm này trong catch; lỗi khác phải ném tiếp. */
export function isNotFoundError(e: unknown): boolean {
  return isApiError(e) && (e.status === 404 || e.status === 410);
}

/** Lỗi tạm thời từ backend: quá hạn mức, 5xx, hết giờ, không kết nối được. */
export function isUnavailableError(e: unknown): boolean {
  if (!isApiError(e)) return false;
  return (
    e.status === 429 ||
    e.status >= 500 ||
    e.code === CLIENT_ERROR.network ||
    e.code === CLIENT_ERROR.timeout
  );
}

/** Chờ kết quả; 404 → null, lỗi khác ném tiếp cho middleware. */
export async function orNull<T>(p: Promise<T>): Promise<T | null> {
  try {
    return await p;
  } catch (e) {
    if (isNotFoundError(e)) return null;
    throw e;
  }
}
