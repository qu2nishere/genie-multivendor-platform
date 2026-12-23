// Nhãn hành động ghép khóa lúc chạy (`admin-system.audit.actions.${action}`) nên check-i18n không thấy — đối chiếu thẳng với
// enum AuditAction của backend: thêm mã mới mà quên nhãn thì màn Nhật ký hiện chữ thô (plan 2026-12-23 rà soát F04.07).
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import en from '@/i18n/en.json';
import vi from '@/i18n/vi.json';

const source = readFileSync(
  resolve(process.cwd(), '../server-spring/src/main/java/com/genie/common/audit/AuditAction.java'),
  'utf8',
);
const body = source
  .slice(source.indexOf('{', source.indexOf('public enum')))
  .replace(/\/\/.*$/gm, '');
const actions = body.slice(0, body.indexOf(';')).match(/\b[A-Z][A-Z_]+\b/g) ?? [];

describe('nhãn nhật ký', () => {
  it('mọi AuditAction có nhãn ở cả hai ngôn ngữ', () => {
    expect(actions.length).toBeGreaterThan(60);
    for (const dict of [vi, en]) {
      const labels: Record<string, string> = dict['admin-system'].audit.actions;
      expect(actions.filter((a) => !labels[a])).toEqual([]);
    }
  });
});
