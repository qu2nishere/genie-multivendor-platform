import { useT } from '@/shared/hooks/useT';
import { LOCALE_LABELS, LOCALES, switchLocale, toLocale } from '@/shared/lib/locale';

/**
 * Chọn ngôn ngữ ở đầu trang Seller, Admin và trang đăng nhập. Giữ ô `<select>` của trình duyệt vì trên điện thoại nó mở
 * bộ chọn của máy, dễ bấm hơn (plan 2026-12-23 QU3).
 */
export function LangSwitch() {
  const { t, locale } = useT();
  return (
    <select
      aria-label={t('layout.header.language')}
      value={locale}
      onChange={(e) => switchLocale(toLocale(e.target.value))}
      className="h-8 border border-solid border-line rounded-sm bg-surface-card text-xs text-body px-1.5 cursor-pointer focus-visible:outline-none focus-visible:shadow-focus"
    >
      {LOCALES.map((l) => (
        <option key={l} value={l} lang={l}>
          {LOCALE_LABELS[l]}
        </option>
      ))}
    </select>
  );
}
