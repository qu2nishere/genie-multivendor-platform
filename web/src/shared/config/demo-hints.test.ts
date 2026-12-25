// Mã thử, mật khẩu thử chỉ được hiện khi nhóm API đó đang dùng dữ liệu mẫu (plan 2026-12-24 CU03.03).
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';

const root = join(process.cwd(), 'src/features');
const files = readdirSync(root, { recursive: true, encoding: 'utf8' }).filter((f) =>
  /\.(tsx|astro)$/.test(f),
);

describe('gợi ý dữ liệu thử', () => {
  const using = files
    .map((f) => ({ f, src: readFileSync(join(root, f), 'utf8') }))
    .filter(({ src }) => /t\('(auth\.(otp|login)|account\.otp)\.demo'/.test(src));

  it('có nơi dùng để kiểm', () => expect(using.length).toBeGreaterThan(0));
  it.each(using.map((u) => [u.f, u.src]))('%s chỉ hiện sau điều kiện isMocked', (_f, src) => {
    expect(src).toMatch(/isMocked\('/);
    // ngay trước chỗ in phải là một điều kiện: `{USE_MOCK && …}`, `{demo && …}`, `{isMocked('…') && …}`
    for (const m of src.matchAll(/t\('(?:auth\.(?:otp|login)|account\.otp)\.demo'/g)) {
      expect(src.slice(Math.max(0, m.index - 160), m.index)).toMatch(
        /\{(USE_MOCK|demo|isMocked\('[\w-]+'\)) &&/,
      );
    }
  });
});
