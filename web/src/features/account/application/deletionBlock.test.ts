import { describe, expect, it } from 'vitest';
import { ApiError } from '@/shared/api/errors';
import { deletionBlock } from './deletionBlock';

const err = (code: string, details?: Record<string, unknown>) =>
  new ApiError({ code, status: 409, message: 'x', details } as ConstructorParameters<
    typeof ApiError
  >[0]);

describe('deletionBlock', () => {
  it('đọc cả đơn mở lẫn tiền còn lại của shop', () => {
    expect(
      deletionBlock(
        err('GNE-USR-4091', {
          active_order_codes: ['TR-20260608-000044'],
          wallet_balance: 250000,
          escrow_held: 190000,
        }),
      ),
    ).toEqual({ orderCodes: ['TR-20260608-000044'], walletBalance: 250000, escrowHeld: 190000 });
  });

  it('chỉ còn tiền trong ví vẫn là bị chặn', () => {
    expect(deletionBlock(err('GNE-USR-4091', { wallet_balance: 1000 }))).toEqual({
      orderCodes: [],
      walletBalance: 1000,
      escrowHeld: 0,
    });
  });

  it('lỗi khác hoặc không có chi tiết thì trả null', () => {
    expect(deletionBlock(err('GNE-AUTH-4221'))).toBeNull();
    expect(deletionBlock(err('GNE-USR-4091'))).toBeNull();
    expect(deletionBlock(new Error('mạng'))).toBeNull();
  });
});
