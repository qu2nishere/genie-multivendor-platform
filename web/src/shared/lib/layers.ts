// Ngăn xếp các lớp đang mở (danh sách, bảng nhỏ, hộp thoại) — ADR 0012, plan 2026-12-23 U01, U02.
// Esc chỉ tới lớp trên cùng; bấm ra ngoài đóng các lớp nổi nằm trên chỗ vừa bấm, dừng ở hộp thoại.

export interface Layer {
  /** Phần tử có thuộc lớp này không (kể cả nút đã mở ra nó). */
  contains: (node: Node) => boolean;
  onEscape: () => void;
  /** Bấm ra ngoài. Hộp thoại không khai: nó tự xử lý khi bấm vào nền. */
  onOutside?: () => void;
}

const stack: Layer[] = [];

/** Lớp nhận phím Esc. Component đã tự xử lý phím (preventDefault) thì bỏ qua. */
export function escapeTarget(layers: readonly Layer[], prevented: boolean): Layer | null {
  return prevented ? null : (layers[layers.length - 1] ?? null);
}

/** Các lớp phải đóng khi bấm vào `node`, từ trên xuống. */
export function outsideTargets(layers: readonly Layer[], node: Node): Layer[] {
  const out: Layer[] = [];
  for (let i = layers.length - 1; i >= 0; i--) {
    if (!layers[i].onOutside || layers[i].contains(node)) break;
    out.push(layers[i]);
  }
  return out;
}

function onKeyDown(e: KeyboardEvent) {
  // isComposing: Esc khi đang gõ dấu bằng bộ gõ là hủy chữ, không phải đóng
  if (e.key !== 'Escape' || e.isComposing) return;
  const top = escapeTarget(stack, e.defaultPrevented);
  if (!top) return;
  e.preventDefault();
  top.onEscape();
}

function onPointerDown(e: PointerEvent) {
  const node = e.target;
  if (node instanceof Node) outsideTargets(stack, node).forEach((l) => l.onOutside?.());
}

/** Thêm một lớp vừa mở; hàm trả về dùng khi đóng. */
export function pushLayer(layer: Layer): () => void {
  if (stack.length === 0) {
    document.addEventListener('keydown', onKeyDown);
    document.addEventListener('pointerdown', onPointerDown);
  }
  stack.push(layer);
  return () => {
    const i = stack.indexOf(layer);
    if (i >= 0) stack.splice(i, 1);
    if (stack.length === 0) {
      document.removeEventListener('keydown', onKeyDown);
      document.removeEventListener('pointerdown', onPointerDown);
    }
  };
}

/** Phần tử thuộc một lớp mở sau lớp chứa `root` — hộp thoại dùng để không kéo con trỏ khỏi danh sách vừa mở. */
export function isInLayerAbove(root: Node, node: Node | null, layers: readonly Layer[] = stack) {
  if (!node) return false;
  const own = layers.findIndex((l) => l.contains(root));
  return layers.slice(own + 1).some((l) => l.contains(node));
}
