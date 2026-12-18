// Lựa chọn phân loại đang chọn trên trang sản phẩm — khối mua ghi, nút "Chia sẻ" & thư viện ảnh đọc (nhiều island).
import { atom } from 'nanostores';
import type { Selection } from '../domain/product.rules';

export const $selection = atom<Selection>({});
/** Ảnh xem trước khi người mua rê chuột vào một lựa chọn phân loại có ảnh (null = không hover). */
export const $hoveredImage = atom<string | null>(null);
