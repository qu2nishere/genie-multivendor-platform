import { useEffect, type RefObject } from 'react';
import { isInLayerAbove } from '@/shared/lib/layers';

const FOCUSABLE =
  'a[href], area[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), iframe, [tabindex]:not([tabindex="-1"]), [contenteditable="true"]';

export const focusableIn = (root: HTMLElement): HTMLElement[] =>
  Array.from(root.querySelectorAll<HTMLElement>(FOCUSABLE)).filter(
    (el) => !el.hasAttribute('inert') && el.getClientRects().length > 0,
  );

/**
 * Giữ focus trong `ref` khi `active` (từ Modal của prototype): Tab / Shift+Tab vòng trong hộp,
 * focus phần tử đầu (hoặc `initialFocus`) khi mở, trả focus về chỗ cũ khi đóng.
 */
export function useFocusTrap(
  ref: RefObject<HTMLElement | null>,
  active: boolean,
  initialFocus?: RefObject<HTMLElement | null>,
): void {
  useEffect(() => {
    if (!active) return undefined;
    const root = ref.current;
    if (!root) return undefined;
    const previous = document.activeElement as HTMLElement | null;
    // Bỏ qua nút có data-skip-autofocus (nút Đóng ở đầu hộp) khi chọn chỗ focus đầu tiên
    const items = focusableIn(root);
    const first =
      initialFocus?.current ??
      items.find((el) => !el.hasAttribute('data-skip-autofocus')) ??
      items[0] ??
      root;
    first.focus({ preventScroll: true });

    const onKey = (e: KeyboardEvent) => {
      // Con trỏ đang ở hộp thoại hay danh sách mở sau hộp này: lớp đó tự lo
      if (e.key !== 'Tab' || isInLayerAbove(root, document.activeElement)) return;
      const items = focusableIn(root);
      if (items.length === 0) {
        e.preventDefault();
        root.focus();
        return;
      }
      const head = items[0];
      const tail = items[items.length - 1];
      const cur = document.activeElement;
      if (e.shiftKey && (cur === head || !root.contains(cur))) {
        e.preventDefault();
        tail.focus();
      } else if (!e.shiftKey && (cur === tail || !root.contains(cur))) {
        e.preventDefault();
        head.focus();
      }
    };
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('keydown', onKey);
      if (previous && document.contains(previous)) previous.focus({ preventScroll: true });
    };
  }, [ref, active, initialFocus]);
}
