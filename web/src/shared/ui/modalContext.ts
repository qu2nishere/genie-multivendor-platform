import { createContext, useContext, useEffect, useId, useRef } from 'react';

export interface ModalContextValue {
  /** Xin rời đi (mặc định: đóng hộp): hỏi lại khi còn dữ liệu chưa lưu, bỏ qua khi đang gửi. */
  leave: (action?: () => void) => void;
  setField: (id: string, changed: boolean) => void;
  removeField: (id: string) => void;
}

export const ModalContext = createContext<ModalContextValue | null>(null);

/**
 * Ô chọn tự vẽ (không có `<input>` để hộp thoại tự theo dõi) gọi hàm trả về mỗi khi người dùng đổi giá trị; ngoài hộp
 * thoại thì không làm gì (plan 2026-12-23 U02.03).
 */
export function useModalField(): (before: unknown, after: unknown) => void {
  const modal = useContext(ModalContext);
  const id = useId();
  const first = useRef<{ value: unknown } | null>(null);
  useEffect(() => () => modal?.removeField(id), [modal, id]);
  return (before, after) => {
    if (!modal) return;
    first.current ??= { value: before };
    modal.setField(id, first.current.value !== after);
  };
}

/** Form nằm trong component con báo cho hộp thoại chứa nó biết còn dữ liệu chưa lưu. */
export function useModalDirty(dirty: boolean): void {
  const modal = useContext(ModalContext);
  const id = useId();
  useEffect(() => {
    modal?.setField(id, dirty);
    return () => modal?.removeField(id);
  }, [modal, id, dirty]);
}
