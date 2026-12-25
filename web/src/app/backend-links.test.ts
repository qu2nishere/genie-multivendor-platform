// Đường dẫn backend gắn vào thông báo và email phải có trang thật (plan 2026-12-24 đồng bộ, NT00.03): trước đây 7 cảnh báo cho
// nhân viên trỏ tới /admin/finance và /admin/disputes, bấm vào là "Không tìm thấy trang".
import { readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { expect, it } from 'vitest';

const JAVA = resolve(process.cwd(), '../server-spring/src/main/java/com/genie');
const routesOf = (area: string) =>
  [
    ...readFileSync(resolve(process.cwd(), `src/app/${area}/routes.tsx`), 'utf8').matchAll(
      /path: '([^']+)'/g,
    ),
  ].map((m) => new RegExp(`^/${area}${m[1] === '/' ? '' : m[1]!.replace(/:[^/]+/g, '[^/]+')}/?$`));

it('mọi đường dẫn /admin, /seller trong mã backend đều mở được', () => {
  const routes = [...routesOf('admin'), ...routesOf('seller')];
  expect(routes.length).toBeGreaterThan(30);
  const dead = new Set<string>();
  for (const f of readdirSync(JAVA, { recursive: true })) {
    if (!String(f).endsWith('.java')) continue;
    // `"/admin/…"` đứng riêng là đường dẫn web; đường dẫn API nằm trong `/api/v1/…` hoặc trong annotation @…Mapping
    const code = readFileSync(join(JAVA, String(f)), 'utf8').replace(/@\w+Mapping\([^)]*\)/g, '');
    for (const [, link] of code.matchAll(/"(\/(?:admin|seller)(?:\/[^"?]*)?)[^"]*"/g))
      if (!routes.some((r) => r.test(link!)))
        dead.add(`${String(f).replaceAll('\\', '/')}: ${link}`);
  }
  expect([...dead]).toEqual([]);
});
