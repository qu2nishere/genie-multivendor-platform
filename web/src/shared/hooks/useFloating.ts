import {
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
  type CSSProperties,
  type RefObject,
} from 'react';
import { placeFloating, type FloatingOptions } from '@/shared/lib/floating';
import { pushLayer } from '@/shared/lib/layers';
import { focusableIn } from './useFocusTrap';

export interface UseFloatingOptions extends FloatingOptions {
  open: boolean;
  onClose: () => void;
  /** Nút hoặc ô nhập mà lớp nổi bám theo. */
  anchor: RefObject<HTMLElement | null>;
}

/** Trước khi đo xong: vẽ trong suốt (không dùng visibility vì phần tử ẩn không nhận được focus). */
const HIDDEN: CSSProperties = { position: 'fixed', top: 0, left: 0, opacity: 0 };

/**
 * Định vị một lớp nổi vẽ bằng `createPortal(…, document.body)` theo nút bấm (ADR 0012): lật lên khi sát đáy, không tràn
 * màn hình, đi theo nút khi cuộn hoặc đổi cỡ, tự đóng khi nút bị cuộn khuất. Esc và bấm ra ngoài cũng đóng.
 */
export function useFloating<T extends HTMLElement>({
  open,
  onClose,
  anchor,
  gap,
  margin,
  align,
  matchWidth,
  maxHeight,
}: UseFloatingOptions): { panel: RefObject<T | null>; style: CSSProperties } {
  const panel = useRef<T>(null);
  const [style, setStyle] = useState<CSSProperties>(HIDDEN);
  const close = useRef(onClose);
  close.current = onClose;

  const place = useCallback(() => {
    const a = anchor.current;
    const p = panel.current;
    if (!a || !p) return;
    // Đo cỡ tự nhiên: bỏ giới hạn của lần trước, giữ lại chỗ đang cuộn
    const { maxHeight: oldHeight, width: oldWidth } = p.style;
    const scrolled = p.scrollTop;
    p.style.maxHeight = 'none';
    p.style.width = '';
    const size = { width: p.offsetWidth, height: p.offsetHeight };
    p.style.maxHeight = oldHeight;
    p.style.width = oldWidth;
    p.scrollTop = scrolled;
    const pos = placeFloating(
      a.getBoundingClientRect(),
      size,
      { width: document.documentElement.clientWidth, height: window.innerHeight },
      { gap, margin, align, matchWidth, maxHeight },
    );
    const next: CSSProperties = {
      position: 'fixed',
      top: pos.top,
      left: pos.left,
      ...(pos.width === null ? {} : { width: pos.width }),
      maxHeight: Number.isFinite(pos.maxHeight) ? pos.maxHeight : undefined,
      ...(size.height > pos.maxHeight ? { overflowY: 'auto' } : {}),
    };
    setStyle((old) => (JSON.stringify(old) === JSON.stringify(next) ? old : next));
  }, [anchor, gap, margin, align, matchWidth, maxHeight]);

  useLayoutEffect(() => {
    if (!open) {
      setStyle(HIDDEN);
      return undefined;
    }
    place();
    let frame = 0;
    const later = () => {
      cancelAnimationFrame(frame);
      frame = requestAnimationFrame(place);
    };
    // capture: bắt cả việc cuộn bên trong hộp thoại hay khung bảng
    const onScroll = (e: Event) => {
      if (!(e.target instanceof Node && panel.current?.contains(e.target))) later();
    };
    window.addEventListener('scroll', onScroll, { capture: true, passive: true });
    window.addEventListener('resize', later);
    const resized = new ResizeObserver(later); // nội dung tải xong thì cao lên
    if (panel.current) resized.observe(panel.current);
    if (anchor.current) resized.observe(anchor.current);
    const seen = new IntersectionObserver(([e]) => {
      if (e && !e.isIntersecting) close.current();
    });
    if (anchor.current) seen.observe(anchor.current);
    return () => {
      cancelAnimationFrame(frame);
      window.removeEventListener('scroll', onScroll, { capture: true });
      window.removeEventListener('resize', later);
      resized.disconnect();
      seen.disconnect();
    };
  }, [open, place, anchor]);

  useEffect(() => {
    if (!open) return undefined;
    const contains = (n: Node) => !!anchor.current?.contains(n) || !!panel.current?.contains(n);
    const closeAndReturn = () => {
      close.current();
      // Esc: trả con trỏ về nút nếu nó đang ở trong lớp nổi
      if (panel.current?.contains(document.activeElement))
        anchor.current?.focus({ preventScroll: true });
    };
    const pop = pushLayer({ contains, onEscape: closeAndReturn, onOutside: () => close.current() });
    // Lớp nổi nằm cuối <body>: Tab ở hai đầu phải quay về nút, không chạy ra cuối trang
    const onTab = (e: KeyboardEvent) => {
      const p = panel.current;
      if (e.key !== 'Tab' || !p?.contains(document.activeElement)) return;
      const items = focusableIn(p);
      const edge = e.shiftKey ? items[0] : items[items.length - 1];
      if (items.length === 0 || document.activeElement === edge) {
        e.preventDefault();
        closeAndReturn();
      }
    };
    document.addEventListener('keydown', onTab, true);
    return () => {
      pop();
      document.removeEventListener('keydown', onTab, true);
    };
  }, [open, anchor]);

  return { panel, style };
}
