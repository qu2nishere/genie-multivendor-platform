// Dòng "sản phẩm bạn thêm trước khi đăng nhập" ở trang giỏ: hiện tới khi khách bấm "Đã hiểu", sang thanh toán,
// hoặc các món đó không còn trong giỏ. Toast lúc gộp chỉ hiện vài giây nên nhiều khách tưởng giỏ có sẵn hàng.
import { useStore } from '@nanostores/react';
import { useCallback, useEffect, useState } from 'react';
import { $session } from '@/shared/auth/session';
import { countMergedLines } from '../domain/cart.rules';
import { clearMergedNote, readMergedNote } from '../infrastructure/mergedNote.storage';
import type { CartView } from './useCart';

export function useMergedNote(cart: CartView): { count: number; dismiss: () => void } {
  const session = useStore($session);
  const userId = session.status === 'authenticated' ? session.user.id : null;
  const [ids, setIds] = useState<number[]>([]);

  useEffect(() => setIds(userId === null ? [] : readMergedNote(userId)), [userId]);

  const dismiss = useCallback(() => {
    clearMergedNote();
    setIds([]);
  }, []);

  const ready = !cart.guest && !cart.pending && !cart.loading && !cart.error;
  const count = ready ? countMergedLines(cart.lines, ids) : 0;
  // Đã bỏ hết các món đó khỏi giỏ: quên luôn, kẻo lần sau tự thêm lại thì dòng này hiện sai
  useEffect(() => {
    if (ready && ids.length > 0 && count === 0) dismiss();
  }, [ready, ids, count, dismiss]);

  return { count, dismiss };
}
