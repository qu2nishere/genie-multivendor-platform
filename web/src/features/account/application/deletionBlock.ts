// Lý do chưa xóa được tài khoản từ lỗi 409 GNE-USR-4091 (UC-AUTH-10; API_SPEC 3.5): còn đơn mở hoặc shop còn tiền.
import { isApiError } from '@/shared/api/errors';

export interface DeletionBlock {
  orderCodes: string[];
  /** Số dư ví shop, gồm cả phần đang chờ rút (VND). */
  walletBalance: number;
  /** Tiền ký quỹ chưa giải ngân (VND). */
  escrowHeld: number;
}

/** `null` = lỗi khác, hiện câu báo lỗi chung. */
export function deletionBlock(e: unknown): DeletionBlock | null {
  if (!isApiError(e) || e.code !== 'GNE-USR-4091') return null;
  const { active_order_codes: codes, wallet_balance: wallet, escrow_held: held } = e.details;
  const block = {
    orderCodes: Array.isArray(codes) ? codes.map(String) : [],
    walletBalance: Number(wallet ?? 0) || 0,
    escrowHeld: Number(held ?? 0) || 0,
  };
  return block.orderCodes.length || block.walletBalance || block.escrowHeld ? block : null;
}
