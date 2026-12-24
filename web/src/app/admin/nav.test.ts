import { describe, expect, it } from 'vitest';
import en from '@/i18n/en.json';
import vi from '@/i18n/vi.json';
import { PERMISSIONS, TITLE_PRESETS } from '@/shared/auth/permissions';
import { allowed, groupedNav, homeOf, NAV, navOf } from './nav';

describe('admin nav', () => {
  it('Admin thấy đủ 21 mục', () => {
    expect(NAV.filter((n) => allowed(n, PERMISSIONS))).toHaveLength(21);
  });
  // Khóa ghép lúc chạy (`admin.shell.nav.${section}`) nên check-i18n không thấy — thiếu là nav hiện chữ thô
  it('mục nào cũng có tên ở cả hai ngôn ngữ', () => {
    for (const dict of [vi, en]) {
      const names: Record<string, string> = dict.admin.shell.nav;
      expect(NAV.filter((n) => !names[n.section]).map((n) => n.section)).toEqual([]);
    }
  });
  it('CS Specialist chỉ thấy mục đúng quyền + Tài khoản', () => {
    const cs = NAV.filter((n) => allowed(n, TITLE_PRESETS.CS_SPECIALIST)).map((n) => n.section);
    expect(cs).toEqual(['overview', 'refunds', 'carrier_claims', 'reviews', 'account']);
  });
  it('gom nhóm theo quy trình xử lý và ẩn nhóm không có quyền', () => {
    const full = groupedNav(PERMISSIONS);
    expect(full.map((g) => g.id)).toEqual([null, 'moderation', 'finance', 'marketing', 'system']);
    expect(full.reduce((sum, g) => sum + g.items.length, 0)).toBe(21);

    const cs = groupedNav(TITLE_PRESETS.CS_SPECIALIST);
    expect(cs.map((g) => g.id)).toEqual([null, 'moderation', 'system']);
    expect(cs[1].items.map((i) => i.section)).toEqual(['refunds', 'carrier_claims', 'reviews']);
  });
  it('trong một nhóm không có hai mục trùng biểu tượng', () => {
    for (const g of groupedNav(PERMISSIONS)) {
      const icons = g.items.map((i) => i.icon);
      expect(new Set(icons).size, `nhóm ${g.id}: ${icons.join(', ')}`).toBe(icons.length);
    }
  });
  it('trang đầu là mục đầu tiên được phép', () => {
    expect(homeOf(PERMISSIONS)).toBe('/');
    expect(homeOf(['PROCESS_PAYOUT'])).toBe('/withdrawals');
    expect(homeOf([])).toBe('/account');
  });
  it('đường dẫn → mục nav', () => {
    expect(navOf('/')?.section).toBe('overview');
    expect(navOf('/product-moderation/1283')?.section).toBe('product_moderation');
    expect(navOf('/cod-reconciliation')?.perm).toBe('PROCESS_PAYOUT');
    expect(navOf('/khong-co')).toBeNull();
  });
});
