// Nhãn hành động ghép khóa lúc chạy (`admin-system.audit.actions.${action}`) nên check-i18n không thấy — đối chiếu thẳng với
// enum AuditAction của backend: thêm mã mới mà quên nhãn thì màn Nhật ký hiện chữ thô (plan 2026-12-23 rà soát F04.07).
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import en from '@/i18n/en.json';
import vi from '@/i18n/vi.json';

const java = (path: string) =>
  readFileSync(resolve(process.cwd(), '../server-spring/src/main/java/com/genie', path), 'utf8');

/** Mã của một enum Java: phần trước dấu `;` (hoặc `}`), bỏ chú thích và tham số trong ngoặc. */
function enumCodes(path: string): string[] {
  const src = java(path);
  const body = src
    .slice(src.indexOf('{', src.indexOf('public enum')) + 1)
    .replace(/\/\/.*$/gm, '')
    .replace(/\([^)]*\)/g, '');
  return body.slice(0, body.search(/[;}]/)).match(/\b[A-Z][A-Z_]+\b/g) ?? [];
}

const actions = enumCodes('common/audit/AuditAction.java');
// Vai trò ghi trong nhật ký: vai trò tài khoản, chức danh nhân viên, cùng hai giá trị của AuditActor
const roles = [
  ...enumCodes('common/domain/UserRole.java'),
  ...enumCodes('admin/staff/domain/StaffTitle.java'),
  'SYSTEM',
  'ANONYMOUS',
];

describe('nhãn nhật ký', () => {
  it('mọi AuditAction có nhãn ở cả hai ngôn ngữ', () => {
    expect(actions.length).toBeGreaterThan(60);
    for (const dict of [vi, en]) {
      const labels: Record<string, string> = dict['admin-system'].audit.actions;
      expect(actions.filter((a) => !labels[a])).toEqual([]);
    }
  });

  it('mọi vai trò trong nhật ký có nhãn ở cả hai ngôn ngữ (plan 2026-12-23 U07.03)', () => {
    expect(roles).toEqual(expect.arrayContaining(['VENDOR', 'CUSTOMER', 'CS_SPECIALIST']));
    for (const dict of [vi, en]) {
      const labels: Record<string, string> = dict['admin-system'].audit.roles;
      expect(roles.filter((r) => !labels[r])).toEqual([]);
    }
  });
});
