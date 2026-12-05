import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { PickerScope } from '../domain/voucher.types';
import {
  findVoucherByCode,
  getVouchersByCodes,
  listApplicableVouchers,
  listMyVouchers,
  removeVoucher,
  saveVoucher,
  type PickerSelection,
} from '../infrastructure/voucher.api';

export const vouchersByCodeKey = (codes: string[]) =>
  ['vouchers', 'by-code', codes.join(',')] as const;
export const MY_VOUCHERS_KEY = ['me', 'vouchers'] as const;

/** Trạng thái voucher theo mã (đã lưu chưa) — ticket trang chủ / shop / chiến dịch. */
export function useVouchersByCodes(codes: string[], enabled = true) {
  return useQuery({
    queryKey: vouchersByCodeKey(codes),
    queryFn: () => getVouchersByCodes(codes),
    enabled,
  });
}

export function useMyVouchers(enabled = true) {
  return useQuery({ queryKey: MY_VOUCHERS_KEY, queryFn: listMyVouchers, enabled });
}

/** Lưu voucher vào Kho Voucher, làm mới các truy vấn voucher. */
export function useSaveVoucher(onSaved?: () => void, onFailed?: (e: unknown) => void) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: saveVoucher,
    onSuccess: () => {
      onSaved?.();
      void qc.invalidateQueries({ queryKey: ['vouchers'] });
      void qc.invalidateQueries({ queryKey: MY_VOUCHERS_KEY });
    },
    onError: (e) => onFailed?.(e),
  });
}

/** Tra voucher theo mã (ô "Nhập mã voucher" của Voucher Picker). */
export function useFindVoucher() {
  return useMutation({ mutationFn: (code: string) => findVoucherByCode(code) });
}

export function useRemoveVoucher() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: removeVoucher,
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: MY_VOUCHERS_KEY });
      void qc.invalidateQueries({ queryKey: ['vouchers'] });
    },
  });
}

/** Voucher Picker phía server (6.9) — tải khi hộp mở (plan C6 D7). */
export function useApplicableVouchers(
  scope: PickerScope | null,
  mode: 'platform' | 'shop',
  shopId: number | null,
  selection: PickerSelection | null,
  enabled: boolean,
) {
  return useQuery({
    queryKey: ['checkout', 'applicable-vouchers', scope, mode, shopId, selection],
    queryFn: () => listApplicableVouchers(scope as PickerScope, mode, shopId, selection),
    enabled: enabled && !!scope && scope.cartItemIds.length > 0,
    staleTime: 10_000,
  });
}

/** Tra một mã ở ô "Nhập mã voucher" bằng 6.9 (kèm dòng giỏ để biết dùng được không). */
export function useLookupVoucherCode() {
  return useMutation({
    mutationFn: (a: {
      scope: PickerScope;
      mode: 'platform' | 'shop';
      shopId: number | null;
      selection: PickerSelection | null;
      code: string;
    }) => listApplicableVouchers(a.scope, a.mode, a.shopId, a.selection, a.code),
  });
}
