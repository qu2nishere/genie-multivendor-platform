// Đổ lỗi 422 theo trường của API về đúng ô của form (react-hook-form). Lỗi ngày có câu dịch riêng theo mã; mã khác dùng
// câu của server hoặc câu chung của màn hình (plan 2026-12-23 U03.05).
import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';
import type { ApiError } from './errors';

const DATE_CODE: Record<string, string> = {
  IN_PAST: 'ui.date.past',
  TOO_SOON: 'ui.date.too_soon',
  BEFORE_START: 'ui.date.order',
  INVALID_RANGE: 'ui.date.order',
};

/** @returns true khi có ít nhất một lỗi đã hiện dưới ô — nơi gọi không cần báo thêm. */
export function showFieldErrors<T extends FieldValues>(
  err: ApiError,
  setError: UseFormSetError<T>,
  fieldOf: (apiField: string) => Path<T> | null | undefined,
  fallback?: string,
): boolean {
  let shown = false;
  for (const fe of err.fieldErrors) {
    const field = fieldOf(fe.field ?? '');
    if (!field) continue;
    setError(field, { message: DATE_CODE[fe.code ?? ''] ?? fallback ?? fe.message });
    shown = true;
  }
  return shown;
}
