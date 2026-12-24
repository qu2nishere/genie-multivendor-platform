import { useEffect, useRef, type RefObject } from 'react';
import { pushLayer } from '@/shared/lib/layers';

/** Lớp phủ tự vẽ (xem ảnh, ngăn lọc, banner…): Esc chỉ tới nó khi nó đang ở trên cùng (ADR 0012). */
export function useEscapeLayer(
  open: boolean,
  root: RefObject<HTMLElement | null>,
  onEscape: () => void,
): void {
  const fn = useRef(onEscape);
  fn.current = onEscape;
  useEffect(() => {
    if (!open) return undefined;
    return pushLayer({
      contains: (n) => !!root.current?.contains(n),
      onEscape: () => fn.current(),
    });
  }, [open, root]);
}
