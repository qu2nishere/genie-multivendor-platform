#!/usr/bin/env node
// Chặn từ kỹ thuật, từ viết tắt và chính tả kiểu cũ lọt vào chữ trên giao diện (plan 2026-12-24 đồng bộ, CU07).
// Danh sách theo docs/tu-dien-giao-dien.md: sửa từ điển trước rồi sửa ở đây. Chạy trong `npm run verify` và CI.
import { readdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');

const ALL = ['buyer', 'seller', 'admin'];

/**
 * `words`: so nguyên từ, không phân biệt hoa thường; `exact`: so đúng chữ hoa (từ viết tắt dễ trùng từ thường).
 * `who`: bề mặt bị cấm. `lang`: chỉ kiểm một ngôn ngữ. `except`: cụm từ chứa từ cấm nhưng hợp lệ.
 */
export const RULES = [
  { words: ['escrow', 'ký quỹ'], who: ALL, use: 'tiền Genie đang giữ' },
  { words: ['GMV', 'gross'], who: ALL, use: 'doanh thu / tổng giá trị đơn' },
  { exact: ['Net', 'NET'], who: ALL, lang: 'vi', use: 'shop thực nhận' },
  { words: ['commission'], who: ALL, lang: 'vi', use: 'phí hoa hồng' },
  {
    words: ['KYC', 'eKYC'],
    who: ['buyer', 'seller'],
    use: 'xác minh danh tính',
  },
  { words: ['vendor', 'nhà bán'], who: ALL, use: 'shop / người bán' },
  {
    words: ['seller', 'seller center'],
    who: ALL,
    lang: 'vi',
    use: 'Kênh Người bán',
  },
  { words: ['admin console', 'admin portal'], who: ALL, use: 'trang quản trị' },
  { words: ['3PL', 'ĐVVC'], who: ALL, use: 'đơn vị vận chuyển' },
  { words: ['carrier'], who: ALL, lang: 'vi', use: 'đơn vị vận chuyển' },
  { words: ['SKU'], who: ['buyer'], use: 'phân loại' },
  {
    exact: ['CK', 'ND', 'HSD', 'CTK', 'VĐ', 'STK', 'SP', 'ĐH', 'KH'],
    who: ALL,
    lang: 'vi',
    use: 'viết đủ chữ',
  },
  { words: ['CTR'], who: ALL, use: 'tỷ lệ bấm' },
  { words: ['RBAC'], who: ALL, use: 'phân quyền' },
  {
    words: [
      'webhook',
      'API',
      'backend',
      'frontend',
      'server',
      'cron',
      'endpoint',
      'token',
      'payload',
      'database',
      'cache',
    ],
    who: ALL,
    use: 'nói việc xảy ra với người dùng',
  },
  {
    words: ['log', 'gateway', 'upload', 'login', 'mobile', 'mock', 'demo'],
    who: ALL,
    lang: 'vi',
    use: 'tiếng Việt',
  },
  { words: ['TODO', 'undefined', 'null', 'lorem'], who: ALL, use: 'chữ thật' },
  {
    exact: ['Xu', 'xu', 'Mall'],
    except: ['Xu hướng', 'xu hướng'],
    who: ALL,
    lang: 'vi',
    use: 'Điểm Genie / Chính hãng',
  },
  {
    words: ['khoá', 'xoá', 'hoá', 'huỷ', 'tuỳ', 'thoả', 'uỷ', 'toà'],
    who: ALL,
    lang: 'vi',
    use: 'khóa, xóa, hóa, hủy, tùy, thỏa, ủy, tòa',
  },
];

/** Khóa (hoặc nhánh khóa kết thúc bằng `.*`) được dùng từ cấm, kèm lý do. Không còn dùng thì phép kiểm đỏ. */
export const ALLOWED = {
  '_meta.convention': 'ghi chú cho người viết code, không hiện ra màn hình',
  'auth.login.demo': 'chỉ hiện khi web chạy dữ liệu mẫu',
  'auth.otp.demo': 'chỉ hiện khi web chạy dữ liệu mẫu',
};

/** Bề mặt của một khóa; phần dùng chung (`common`, `errors`, `ui`…) theo mức chặt nhất là người mua. */
export function surfaceOf(key) {
  const top = key.split('.')[0];
  if (top === 'admin' || top.startsWith('admin-')) return 'admin';
  return top === 'seller' || top.startsWith('seller-') ? 'seller' : 'buyer';
}

const escape = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const pattern = (words, flags) =>
  new RegExp(`(?<![\\p{L}\\p{N}_])(?:${words.map(escape).join('|')})(?![\\p{L}\\p{N}_])`, flags);

/** Từ cấm trong một câu: [{ word, use }]. Bỏ chỗ điền `{…}`, thẻ HTML, địa chỉ trang và email. */
export function badWords(text, surface, lang) {
  const plain = text
    .normalize('NFC')
    .replace(/\{[^}]*\}/g, ' ')
    .replace(/<[^>]*>/g, ' ')
    .replace(/\S+@\S+|https?:\/\/\S+/g, ' ');
  return RULES.filter((r) => r.who.includes(surface) && (!r.lang || r.lang === lang)).flatMap(
    (r) => {
      const text = (r.except ?? []).reduce((s, x) => s.replaceAll(x, ' '), plain);
      const m = pattern(r.words ?? r.exact, r.words ? 'iu' : 'u').exec(text);
      return m ? [{ word: m[0], use: r.use }] : [];
    },
  );
}

/** Đoạn chữ viết thẳng trong component (không qua `t()`): giữa hai thẻ, sau biểu thức, thuộc tính chữ, tiêu đề tab. */
export function rawText(source) {
  const code = source
    .replace(/\/\*[\s\S]*?\*\//g, ' ')
    .replace(/(^|\s)\/\/.*$/gm, '$1')
    .replace(/<!--[\s\S]*?-->/g, ' ');
  const parts = [
    ...code.matchAll(/(?<!=)>([^<>{}=;()]+)(?=[<{])/g),
    ...code.matchAll(/\}([^<>{}=;()`]+)(?=[<{])/g),
    ...code.matchAll(/\s(?:sub|title|label|alt|placeholder|aria-label)="([^"]+)"/g),
    ...code.matchAll(/document\.title = `([^`]+)`/g),
  ];
  return parts.map((m) => m[1].replace(/\$?\{[^}]*\}/g, ' ').trim()).filter(Boolean);
}

export function flatten(node, prefix = '') {
  return Object.entries(node).flatMap(([k, v]) =>
    typeof v === 'object' && v !== null
      ? flatten(v, `${prefix}${k}.`)
      : [[`${prefix}${k}`, String(v)]],
  );
}

/** Lỗi của một bộ từ điển `{ vi, en }`; mảng rỗng = đúng. */
export function problems(dicts, allowed = ALLOWED) {
  const used = new Set();
  const out = [];
  for (const [lang, dict] of Object.entries(dicts)) {
    for (const [key, text] of flatten(dict)) {
      const found = badWords(text, surfaceOf(key), lang);
      if (!found.length) continue;
      const rule = Object.keys(allowed).find((a) =>
        a.endsWith('.*') ? key.startsWith(a.slice(0, -1)) : a === key,
      );
      if (rule) used.add(rule);
      else
        for (const f of found)
          out.push(`${lang} ${key}: "${f.word}" → ${f.use}\n    ${text.slice(0, 140)}`);
    }
  }
  for (const a of Object.keys(allowed)) if (!used.has(a)) out.push(`ngoại lệ không còn dùng: ${a}`);
  return out;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const read = (l) =>
    JSON.parse(readFileSync(join(ROOT, 'web', 'src', 'i18n', `${l}.json`), 'utf8'));
  // Trang chính sách chỉ có tiếng Việt, tính như chữ dành cho người mua: khóa là `policies-html.<slug>`
  const dir = join(ROOT, 'web', 'src', 'features', 'policies', 'infrastructure', 'content');
  const pages = Object.fromEntries(
    readdirSync(dir).map((f) => [f.replace('.html', ''), readFileSync(join(dir, f), 'utf8')]),
  );
  const errors = problems({ vi: { ...read('vi'), 'policies-html': pages }, en: read('en') });
  const src = join(ROOT, 'web', 'src');
  for (const f of readdirSync(src, { recursive: true })) {
    const path = String(f).replaceAll('\\', '/');
    if (!/\.(tsx|astro)$/.test(path) || /(^|\/)dev\//.test(path)) continue;
    const surface = surfaceOf(path.replace(/^(features|app|pages)\//, '').replace('/', '.'));
    for (const text of rawText(readFileSync(join(src, path), 'utf8')))
      for (const b of badWords(text, surface, 'en'))
        errors.push(`${path}: "${b.word}" → ${b.use} (chữ viết thẳng, chưa qua t())`);
  }
  if (errors.length) {
    console.error(
      `Chữ trên giao diện có ${errors.length} chỗ sai từ điển (docs/tu-dien-giao-dien.md):\n`,
    );
    for (const e of errors) console.error(`- ${e}`);
    process.exit(1);
  }
  console.log(`Chữ trên giao diện OK — ${Object.keys(ALLOWED).length} ngoại lệ có lý do.`);
}
