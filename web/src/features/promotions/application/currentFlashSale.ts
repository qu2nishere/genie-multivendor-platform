// Lấy Flash Sale đang chạy (API 5.16; plan C6 X09.01) — cửa của tầng application cho `ui/currentFlashSale.ts`,
// vì tầng ui (.ts) không được gọi thẳng infrastructure (TS 5.2). Trả DTO thô; ui map thẻ sản phẩm.
export { fetchCurrentFlashSale, type CurrentFlashSaleDto } from '../infrastructure/flash.api';
