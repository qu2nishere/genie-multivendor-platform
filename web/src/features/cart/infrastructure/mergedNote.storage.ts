// localStorage genie.cart.merged_note: SKU được chuyển từ giỏ khách sang giỏ tài khoản, để trang giỏ nói rõ món đó từ đâu ra.
// Dùng localStorage vì khách có thể mở giỏ ở tab khác hoặc hôm sau; gắn id người dùng để không hiện nhầm cho tài khoản khác.
import { readJson, store, writeJson, type Versioned } from '@/shared/lib/storage';

const KEY = 'cart.merged_note';
const TTL_DAYS = 7;

interface MergedNote extends Versioned {
  user_id: number;
  variant_ids: number[];
}

export function readMergedNote(userId: number): number[] {
  const n = readJson<MergedNote>('local', KEY, 1);
  return n && n.user_id === userId && Array.isArray(n.variant_ids) ? n.variant_ids : [];
}

export function writeMergedNote(userId: number, variantIds: number[], now = new Date()): void {
  const expires_at = new Date(now.getTime() + TTL_DAYS * 86_400_000).toISOString();
  writeJson('local', KEY, {
    version: 1,
    expires_at,
    user_id: userId,
    variant_ids: variantIds,
  } as MergedNote);
}

export function clearMergedNote(): void {
  store.remove('cartMergedNote');
}
