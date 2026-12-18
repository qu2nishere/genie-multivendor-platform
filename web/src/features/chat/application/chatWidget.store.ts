// Trạng thái mở khung chat nổi góc phải dùng chung giữa các island (TS 5.3):
// bấm "Chat" ở Giỏ hàng / trang sản phẩm / trang shop → mở đúng shop + đính kèm sản phẩm ngay trong khung chat.
import { atom } from 'nanostores';

export interface ChatProductAttachment {
  id: number;
  slug: string;
  name: string;
  image: string | null;
  price: number;
  variantId?: number | null;
  variantLabel?: string | null;
}

export interface ChatOpenRequest {
  /** Mã tăng dần để bấm lại cùng một shop vẫn kích hoạt mở khung chat nếu vừa đóng. */
  seq: number;
  shopId: number;
  /** Danh sách sản phẩm đính kèm sẵn dữ liệu (từ Giỏ hàng). */
  products?: ChatProductAttachment[];
  /** Hoặc chỉ truyền mã sản phẩm (từ trang chi tiết sản phẩm) — ChatWidget tự nạp chi tiết. */
  productId?: number;
}

export const CHAT_OPEN_EVENT = 'genie:open-chat';

export const $chatOpenRequest = atom<ChatOpenRequest | null>(null);

let nextSeq = 0;

export function openChatWidget(req: Omit<ChatOpenRequest, 'seq'>): void {
  nextSeq += 1;
  const payload: ChatOpenRequest = { ...req, seq: nextSeq };
  $chatOpenRequest.set(payload);
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent<ChatOpenRequest>(CHAT_OPEN_EVENT, { detail: payload }));
  }
}

export function clearChatOpenRequest(): void {
  $chatOpenRequest.set(null);
}
