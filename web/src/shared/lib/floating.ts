// Tính vị trí lớp nổi (danh sách, bảng nhỏ) theo nút bấm — ADR 0012, plan 2026-12-23 U01.01. Hàm thuần, không đụng DOM.

export interface Box {
  top: number;
  left: number;
  width: number;
  height: number;
}

export interface FloatingOptions {
  /** Khoảng cách tới nút bấm (px). */
  gap?: number;
  /** Khoảng cách tối thiểu tới mép màn hình (px). */
  margin?: number;
  /** Mép nào thẳng hàng với nút. */
  align?: 'start' | 'end';
  /** Rộng bằng nút bấm (danh sách chọn). */
  matchWidth?: boolean;
  /** Chiều cao mong muốn tối đa (px). */
  maxHeight?: number;
}

export interface Placement {
  top: number;
  left: number;
  width: number | null;
  maxHeight: number;
  side: 'below' | 'above';
}

const clamp = (v: number, min: number, max: number) => Math.max(min, Math.min(v, max));

/**
 * Mặc định mở xuống dưới. Dưới không đủ chỗ mà trên rộng hơn thì mở lên trên; cả hai phía đều chật thì chiều cao bị
 * giới hạn theo phía rộng hơn (bên trong tự cuộn). Không bao giờ tràn khỏi hai mép trái phải.
 */
export function placeFloating(
  anchor: Box,
  panel: { width: number; height: number },
  viewport: { width: number; height: number },
  {
    gap = 4,
    margin = 8,
    align = 'start',
    matchWidth = false,
    maxHeight = Infinity,
  }: FloatingOptions = {},
): Placement {
  const wanted = Math.min(panel.height, maxHeight);
  const below = viewport.height - margin - (anchor.top + anchor.height + gap);
  const above = anchor.top - gap - margin;
  const side = wanted > below && above > below ? 'above' : 'below';
  // Nút đã cuộn khỏi màn hình thì phần trống tính ra có thể lớn hơn cả màn hình
  const room = clamp(
    side === 'below' ? below : above,
    0,
    Math.max(0, viewport.height - margin * 2),
  );
  const height = Math.min(wanted, room);

  const maxWidth = viewport.width - margin * 2;
  const width = Math.min(matchWidth ? anchor.width : panel.width, maxWidth);
  const wantedLeft = align === 'end' ? anchor.left + anchor.width - width : anchor.left;
  return {
    side,
    top: side === 'below' ? anchor.top + anchor.height + gap : anchor.top - gap - height,
    left: clamp(wantedLeft, margin, Math.max(margin, viewport.width - margin - width)),
    width: matchWidth || panel.width > maxWidth ? width : null,
    maxHeight: Math.min(maxHeight, room),
  };
}
