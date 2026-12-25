// Biết người dùng đã sửa gì trong hộp thoại chưa mà không cần từng màn tự khai (plan 2026-12-23 U02.03).
// So giá trị lúc bắt đầu sửa với giá trị hiện tại: gõ rồi xóa về như cũ thì coi như chưa sửa.

type FieldEl = HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement;

/** Phần của ô nhập mà phép so cần tới (tách ra để test không cần trình duyệt). */
export interface FieldState {
  type: string;
  value: string;
  checked?: boolean;
  readOnly?: boolean;
  isConnected: boolean;
}

/** Ô không chứa dữ liệu đang nhập. Ô chọn tệp bị xóa trắng sau khi tải lên nên `MediaPicker` tự báo. */
const IGNORED = ['search', 'hidden', 'button', 'submit', 'file'];

const isDataField = (f: FieldState) => !f.readOnly && !IGNORED.includes(f.type);

const fieldValue = (f: FieldState): string =>
  f.type === 'checkbox' || f.type === 'radio' ? String(!!f.checked) : f.value;

export class Draft {
  private readonly fields = new Map<FieldState, string>();
  private readonly custom = new Map<string, boolean>();

  /** Người dùng sắp đụng tới ô này: nhớ giá trị gốc (chỉ lần đầu). */
  remember(f: FieldState): void {
    if (isDataField(f) && !this.fields.has(f)) this.fields.set(f, fieldValue(f));
  }

  /** Ô tự vẽ (Select, chọn địa giới, sao…) báo mình đã khác lúc đầu hay chưa. */
  setCustom(id: string, changed: boolean): void {
    this.custom.set(id, changed);
  }

  /** Ô không còn trên màn (đã sang màn kết quả) thì không tính. */
  removeCustom(id: string): void {
    this.custom.delete(id);
  }

  get dirty(): boolean {
    for (const changed of this.custom.values()) if (changed) return true;
    for (const [f, first] of this.fields) if (f.isConnected && fieldValue(f) !== first) return true;
    return false;
  }
}

export const isFieldElement = (n: EventTarget | null): n is FieldEl =>
  n instanceof HTMLInputElement ||
  n instanceof HTMLTextAreaElement ||
  n instanceof HTMLSelectElement;

/**
 * Theo dõi các ô nhập trong `root`. Nghe thẳng trên DOM chứ không qua React: sự kiện React của danh sách vẽ ở <body>
 * cũng nổi lên tới hộp thoại. Ô đánh dấu nhớ ngay lúc bấm chuột hay gõ phím, vì bấm vào nhãn thì ô đổi trước khi nhận
 * con trỏ.
 */
export function watchFields(root: HTMLElement, draft: Draft): () => void {
  const onFocus = (e: Event) => {
    if (isFieldElement(e.target)) draft.remember(e.target);
  };
  const onPress = () =>
    root
      .querySelectorAll<HTMLInputElement>('input[type=checkbox], input[type=radio]')
      .forEach((f) => draft.remember(f));
  const active = document.activeElement;
  if (isFieldElement(active) && root.contains(active)) draft.remember(active);
  root.addEventListener('focusin', onFocus);
  root.addEventListener('pointerdown', onPress, true);
  root.addEventListener('keydown', onPress, true);
  return () => {
    root.removeEventListener('focusin', onFocus);
    root.removeEventListener('pointerdown', onPress, true);
    root.removeEventListener('keydown', onPress, true);
  };
}
