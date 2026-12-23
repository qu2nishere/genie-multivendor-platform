#!/usr/bin/env node
// So cờ isMocked('…') trong web/src với PUBLIC_REAL_API ở các file cấu hình — quên thêm cờ là màn đã có backend vẫn
// hiện dữ liệu giả mà không ai biết (plan 2026-12-23 rà soát F01). Chạy trong `npm run verify` và CI.
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');

/** File phải khai đủ cờ (có trong git). */
const CONFIGS = [
  'web/.env.example',
  'web/Dockerfile',
  'deploy/.env.example',
  'deploy/docker-compose.yml',
];
/** File riêng của từng máy: thiếu cờ chỉ cảnh báo. */
const LOCAL = 'web/.env';

/** Cờ chưa có backend → chưa được bật. Ghi lý do; làm xong API thì xóa dòng. */
export const PENDING = {
  'seller-search': 'chưa có GET /seller/search',
};

/** Mọi tên cờ trong mã nguồn (bỏ file test). */
export function flagsInSource(text) {
  return [...text.matchAll(/\bisMocked\(\s*['"]([^'"]+)['"]\s*,?\s*\)/g)].map((m) => m[1]);
}

/** Danh sách cờ của một file cấu hình; null khi không khai. Nhận `A=x`, `ARG A=x` và `A: ${A:-x}`. */
export function flagsInConfig(text) {
  const m =
    /^\s*PUBLIC_REAL_API:\s*\$\{PUBLIC_REAL_API:-([^}]*)\}/m.exec(text) ??
    /^(?:ARG )?PUBLIC_REAL_API=([^\r\n]*)/m.exec(text);
  if (!m) return null;
  return m[1]
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
}

/** Lỗi của một danh sách so với mã nguồn (mảng rỗng = đúng). */
export function problems(source, listed, pending = PENDING) {
  if (listed === null) return ['không tìm thấy PUBLIC_REAL_API'];
  const code = new Set(source);
  const have = new Set(listed);
  const out = [];
  const missing = [...code].filter((f) => !have.has(f) && !(f in pending));
  const unknown = [...have].filter((f) => !code.has(f));
  const early = [...have].filter((f) => f in pending);
  const twice = [...have].filter((f) => listed.indexOf(f) !== listed.lastIndexOf(f));
  if (missing.length) out.push(`thiếu: ${missing.sort().join(', ')}`);
  if (unknown.length) out.push(`không có trong mã nguồn: ${unknown.sort().join(', ')}`);
  if (early.length) out.push(`chưa có backend mà đã bật: ${early.sort().join(', ')}`);
  if (twice.length) out.push(`lặp: ${twice.sort().join(', ')}`);
  return out;
}

function sourceFlags() {
  const src = join(ROOT, 'web', 'src');
  const flags = new Set();
  for (const f of readdirSync(src, { recursive: true, withFileTypes: true })) {
    if (!f.isFile() || !/\.(ts|tsx|astro)$/.test(f.name) || /\.test\.tsx?$/.test(f.name)) continue;
    flagsInSource(readFileSync(join(f.parentPath, f.name), 'utf8')).forEach((x) => flags.add(x));
  }
  return flags;
}

function main() {
  const code = sourceFlags();
  let failed = false;
  const stale = Object.keys(PENDING).filter((f) => !code.has(f));
  if (stale.length) {
    failed = true;
    console.error(`PENDING có cờ không còn trong mã nguồn: ${stale.join(', ')}`);
  }
  for (const file of CONFIGS) {
    const errs = problems(code, flagsInConfig(readFileSync(join(ROOT, file), 'utf8')));
    if (errs.length) {
      failed = true;
      console.error(`${file}\n  ${errs.join('\n  ')}`);
    }
  }
  const local = join(ROOT, LOCAL);
  if (existsSync(local)) {
    const errs = problems(code, flagsInConfig(readFileSync(local, 'utf8')));
    if (errs.length) console.warn(`Cảnh báo — ${LOCAL} (máy này)\n  ${errs.join('\n  ')}`);
  }
  if (failed) process.exit(1);
  console.log(`Cờ API OK — ${code.size} cờ, ${Object.keys(PENDING).length} chờ backend.`);
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) main();
