#!/usr/bin/env node
// Xuất OpenAPI từ backend đang chạy vào docs/openapi/openapi.json (plan tài liệu T02.06).
// Dùng: node scripts/export-openapi.mjs [gốc backend, mặc định http://localhost:8080]
// Khóa được sắp thứ tự và bỏ "servers" để hai lần xuất cùng code cho ra đúng một tệp, diff trong PR chỉ còn thay đổi thật.
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const base = (process.argv[2] ?? 'http://localhost:8080').replace(/\/$/, '');
const out = fileURLToPath(new URL('../docs/openapi/openapi.json', import.meta.url));

const sorted = (v) =>
  Array.isArray(v)
    ? v.map(sorted)
    : v && typeof v === 'object'
      ? Object.fromEntries(
          Object.keys(v)
            .sort()
            .map((k) => [k, sorted(v[k])]),
        )
      : v;

const res = await fetch(`${base}/v3/api-docs`);
if (!res.ok) {
  console.error(`Không đọc được ${base}/v3/api-docs (HTTP ${res.status}). Backend đã chạy chưa?`);
  process.exit(1);
}
const spec = await res.json();
delete spec.servers;
// Công cụ chỉ có ở máy dev (PAYMENT_MODE=stub, profile local) không thuộc hợp đồng API.
for (const p of Object.keys(spec.paths ?? {})) if (p.startsWith('/api/v1/dev/')) delete spec.paths[p];

writeFileSync(out, `${JSON.stringify(sorted(spec), null, 1)}\n`);
console.log(`Đã ghi ${Object.keys(spec.paths ?? {}).length} đường dẫn vào docs/openapi/openapi.json`);
