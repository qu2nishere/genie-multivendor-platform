#!/usr/bin/env node
// So docs/ với code: API, bảng, cột, chỉ mục, enum, mã lỗi, liên kết, số liệu, mục lục kiểm thử, checklist
// (plan 2026-12-23 quét toàn diện T01). Lệch mà chưa có trong scripts/docs-check-allow.json thì báo đỏ.
//   node scripts/check-docs.mjs           kiểm
//   node scripts/check-docs.mjs --write   sinh lại khối số liệu ở docs/Document/README.md
import { execFileSync } from 'node:child_process';
import { existsSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { basename, dirname, join, normalize } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const JAVA = 'server-spring/src/main/java/com/genie';
const MIGRATIONS = 'server-spring/src/main/resources/db/migration';
const DOC = 'docs/Document';
const API_SPEC = `${DOC}/document/API_SPEC.md`;
const ENTITY = `${DOC}/diagrams/ClassDiagram/ENTITY.md`;
const CHECKLIST = `${DOC}/CHECKLIST_TIEN_DO_UC.md`;
const INDEX = `${DOC}/README.md`;
const TESTS = 'docs/kiem-thu';
const FULL_TESTS = `${TESTS}/toan-dien`;
const USECASES = `${DOC}/diagrams/UseCaseDiagram/Usecase.md`;
const ALLOW = 'scripts/docs-check-allow.json';
const STATS = /<!-- so-lieu:dau -->[\s\S]*?<!-- so-lieu:cuoi -->/;

const uniq = (xs) => [...new Set(xs)].sort();
const minus = (a, b) => uniq(a).filter((x) => !b.has(x));

// ===== Đọc code =====

/** `/orders/{orderId}/items?page` → `/orders/{}/items` để so hai phía không phụ thuộc tên biến. */
export const normPath = (p) =>
  p
    .split('?')[0]
    .replace('/api/v1', '')
    .replace(/\{[^}]*\}/g, '{}')
    .replace(/[/`.,]+$/, '');

/** Mọi "GET /đường/dẫn" của một controller. */
export function endpointsInController(src) {
  const base = /@RequestMapping\(\s*(?:(?:value|path)\s*=\s*)?"([^"]*)"/.exec(src)?.[1] ?? '';
  const out = [];
  for (const m of src.matchAll(/@(Get|Post|Put|Patch|Delete)Mapping(?:\(([^)]*)\))?/g)) {
    const args = (m[2] ?? '').split(/produces|consumes/)[0];
    const paths = [...args.matchAll(/"(\/[^"]*|)"/g)].map((x) => x[1]);
    for (const p of paths.length ? paths : [''])
      out.push(`${m[1].toUpperCase()} ${normPath(base + p)}`);
  }
  return out;
}

/**
 * Mọi "GET /đường/dẫn" được nhắc trong một tài liệu → dòng đầu tiên nhắc tới. `headingsOnly`: chỉ lấy chỗ đặc tả API
 * (tiêu đề `#### `), bỏ qua chỗ viết gộp, tên cũ trong bảng so sánh và API của bên ngoài.
 */
export function endpointsInDoc(text, headingsOnly = false) {
  const out = new Map();
  text.split('\n').forEach((line, i) => {
    if (headingsOnly && !line.startsWith('#')) return;
    for (const m of line.matchAll(/\b(GET|POST|PUT|PATCH|DELETE)\s+(\/[A-Za-z0-9_\-/{}?&=.,]+)/g)) {
      const key = `${m[1]} ${normPath(m[2])}`;
      if (!out.has(key)) out.set(key, i + 1);
    }
  });
  return out;
}

/** Lược đồ cuối cùng sau khi chạy lần lượt các migration (chỉ những lệnh dự án đang dùng). */
export function schemaOf(sqlFiles) {
  const tables = new Map();
  const indexes = new Map();
  for (const raw of sqlFiles) {
    const sql = raw.replace(/--[^\n]*/g, '').replace(/'(?:[^']|'')*'/g, "''");
    for (const stmt of sql.split(';').map((s) => s.trim())) {
      let m = /^CREATE TABLE (?:IF NOT EXISTS )?(\w+)\s*\(([\s\S]*)\)[^)]*$/i.exec(stmt);
      if (m) {
        const cols = splitTop(m[2]).map((c) => /^"?(\w+)"?\s/.exec(c)?.[1]);
        const skip = /^(constraint|primary|unique|foreign|check|exclude|like)$/i;
        tables.set(m[1], new Set(cols.filter((c) => c && !skip.test(c))));
        continue;
      }
      m = /^ALTER TABLE (?:IF EXISTS )?(?:ONLY )?(\w+)/i.exec(stmt);
      if (m) {
        const cols = tables.get(m[1]) ?? new Set();
        for (const a of stmt.matchAll(/ADD COLUMN (?:IF NOT EXISTS )?(\w+)/gi)) cols.add(a[1]);
        for (const a of stmt.matchAll(/DROP COLUMN (?:IF EXISTS )?(\w+)/gi)) cols.delete(a[1]);
        tables.set(m[1], cols);
        continue;
      }
      m = /^CREATE (?:UNIQUE )?INDEX (?:CONCURRENTLY )?(?:IF NOT EXISTS )?(\w+)\s+ON\s+(\w+)/i.exec(
        stmt,
      );
      if (m) indexes.set(m[1], m[2]);
      m = /^DROP INDEX (?:IF EXISTS )?(\w+)/i.exec(stmt);
      if (m) indexes.delete(m[1]);
      m = /^DROP TABLE (?:IF EXISTS )?(\w+)/i.exec(stmt);
      if (m) tables.delete(m[1]);
    }
  }
  return { tables, indexes };
}

/** Tách theo dấu phẩy ở mức ngoài cùng của ngoặc. */
function splitTop(s) {
  const out = [''];
  let depth = 0;
  for (const ch of s) {
    if (ch === '(') depth++;
    if (ch === ')') depth--;
    if (ch === ',' && depth === 0) out.push('');
    else out[out.length - 1] += ch;
  }
  return out.map((x) => x.trim());
}

const camel = (s) => s.replace(/_([a-z0-9])/g, (_, c) => c.toUpperCase());

/** Phần của ENTITY nói về từng bảng: từ dòng `Bảng: …` tới mục `## ` kế tiếp. */
export function entitySections(text) {
  const out = new Map();
  for (const part of text.split(/^## /m)) {
    const tables = [
      ...(/^Bảng: (.*)$/m.exec(part)?.[1] ?? '').matchAll(/`([a-z_]+)`/g),
      ...part.matchAll(/@Table\(name = "([a-z_]+)"/g),
    ].map((m) => m[1]);
    for (const t of tables) out.set(t, `${out.get(t) ?? ''}\n${part}`);
  }
  return out;
}

/** `bảng.cột` không được nhắc (dạng cột hoặc dạng thuộc tính Java) ở phần của bảng đó. */
export function missingColumns(tables, sections) {
  const out = [];
  for (const [t, cols] of tables) {
    const text = sections.get(t);
    if (!text) continue;
    for (const c of cols) {
      // Quan hệ JPA có thể ghi `category` cho cột `category_id`
      const names = [c, camel(c), camel(c.replace(/_id$/, ''))].filter((n) => n.length > 1);
      if (!names.some((n) => new RegExp(`\\b${n}\\b`, 'i').test(text))) out.push(`${t}.${c}`);
    }
  }
  return out;
}

/** Tên enum → danh sách giá trị. Hiểu cả enum có tham số và có thân lớp. */
export function enumsIn(text) {
  const out = new Map();
  const clean = text.replace(/\/\*[\s\S]*?\*\//g, '').replace(/\/\/[^\n]*/g, '');
  for (const m of clean.matchAll(/\benum ([A-Z]\w*)\s*(?:implements [\w<>, ]+)?\{/g)) {
    let depth = 1;
    let i = m.index + m[0].length;
    let body = '';
    while (i < clean.length && depth > 0) {
      const ch = clean[i++];
      if (ch === '{' || ch === '(') depth++;
      else if (ch === '}' || ch === ')') depth--;
      else if (depth === 1 && ch === ';') break;
      else if (depth === 1) body += ch;
    }
    out.set(
      m[1],
      body
        .replace(/"[^"]*"/g, '')
        .split(',')
        .map((v) => v.replace(/@\w+/g, '').trim())
        .filter((v) => /^[A-Z][A-Z0-9_]*$/.test(v)),
    );
  }
  return out;
}

/** Tên kiểu của mọi thuộc tính `@Enumerated` (enum lưu xuống CSDL). */
export const persistedEnumTypes = (src) =>
  [...src.matchAll(/@Enumerated[\s\S]*?private\s+(\w+)\s+\w+/g)].map((m) => m[1]);

export const errorCodesIn = (text) => new Set(text.match(/GNE-[A-Z]{3,4}-\d{4}\b/g) ?? []);

/** Liên kết markdown tới file trong repo (bỏ http, mỏ neo, mail). */
/** Mọi tệp trong git và thư mục chứa chúng: liên kết phải mở được trên GitHub, không chỉ trên máy người viết. */
export function linkTargets(tracked) {
  const out = new Set(['.']);
  for (const f of tracked) {
    for (let p = f; p !== '.' && !out.has(p); p = dirname(p)) out.add(p);
  }
  return out;
}

export const inRepo = (path, targets) =>
  targets.has(normalize(path).replaceAll('\\', '/').replace(/\/$/, ''));

export function localLinks(text) {
  const body = text.replace(/```[\s\S]*?```/g, '').replace(/`[^`\n]*`/g, '');
  return [...body.matchAll(/\]\((?:<([^>]+)>|([^)\s]+))(?:\s+"[^"]*")?\)/g)]
    .map((m) => m[1] ?? m[2])
    .filter((h) => !/^(https?:|mailto:|#)/.test(h))
    .map((h) => decodeURIComponent(h.split('#')[0]))
    .filter(Boolean);
}

/** Nơi các đường dẫn viết tắt trong CLAUDE.md tính từ; bảng plan tính từ `plan/<ngày>`. */
const GUIDE_BASES = ['.', DOC, 'web', 'web/src', 'server-spring', 'scripts/seed/excel'];

/** Đường dẫn file viết trong dấu nháy ngược (có thư mục và phần mở rộng; bỏ mẫu chứa `<…>`, `*`, `{…}`). */
export const quotedPaths = (text) =>
  uniq(
    [...text.replace(/```[\s\S]*?```/g, '').matchAll(/`([^`\n]+)`/g)]
      .map((m) => m[1])
      .filter((p) =>
        /^(?:[\w.@-]+\/)+[\w.@-]+\.(?:md|mjs|py|sh|ps1|ts|tsx|css|json|java|sql|ya?ml|astro|xlsx)$/.test(p),
      ),
  );

/** Kiểm checklist: trạng thái từng dòng phải khớp 5 ô, và số tổng phải khớp số dòng. */
export function checklistProblems(text) {
  const out = [];
  const rows = [];
  for (const line of text.split('\n')) {
    const m = /^\| `(UC-[A-Z]+-\d+)` \|/.exec(line);
    if (!m) continue;
    const cells = line.split('|').map((c) => c.trim());
    const at = cells.findIndex((c, i) => i > 2 && /^[☑◐☐—]$/.test(c));
    if (at < 0) continue;
    const marks = cells.slice(at, at + 5);
    const done = cells[at + 5].startsWith('✅');
    const full = marks.every((c) => c === '☑' || c === '—');
    if (done !== full)
      out.push(`${m[1]}: 5 ô là ${marks.join(' ')} nhưng trạng thái ghi "${done ? '✅' : '🟡'}"`);
    rows.push(done);
  }
  const total = (label) =>
    Number(new RegExp(`^\\| ${label}[^|]*\\| \\*\\*(\\d+)\\*\\*`, 'm').exec(text)?.[1]);
  const doneCount = rows.filter(Boolean).length;
  for (const [label, n] of [
    ['Tổng use case', rows.length],
    ['Đã triển khai', doneCount],
    ['Đang triển khai', rows.length - doneCount],
  ]) {
    if (total(label) !== n) out.push(`"${label}" ghi ${total(label)}, đếm được ${n}`);
  }
  return out;
}

/**
 * API trong tài liệu có trong code không: đoạn `{…}` của code nhận mọi giá trị cụ thể, vd `/auth/oauth/google/token` khớp
 * `/auth/oauth/{}/token`.
 */
export function matchesEndpoint(documented, code) {
  if (code.has(documented)) return true;
  const want = documented.split('/');
  return [...code].some((k) => {
    const have = k.split('/');
    return have.length === want.length && have.every((seg, i) => seg === want[i] || seg === '{}');
  });
}

/** Use case và ca kiểm thử của một file kịch bản toàn diện: `## UC-X-01 — …` rồi các dòng `| TC-X01-01 | Loại |`. */
export function testCases(text) {
  const out = [];
  let uc = null;
  for (const line of text.split('\n')) {
    if (line.startsWith('## ')) uc = /^## (UC-[A-Z]+-\d+)\b/.exec(line)?.[1] ?? null;
    const m = /^\| (TC-[A-Z0-9]+-[0-9-]+) \| ([^|]+) \|/.exec(line);
    if (m) out.push({ id: m[1], type: m[2].trim(), uc });
  }
  return out;
}

/** Lỗi giữa danh sách use case, các ca và bảng phủ ở README của bộ kịch bản. */
export function coverageProblems(useCases, cases, readme) {
  const out = [];
  const known = new Set(useCases);
  const ids = cases.map((c) => c.id);
  const count = new Map();
  for (const c of cases) {
    if (c.uc) count.set(c.uc, (count.get(c.uc) ?? 0) + 1);
    if (c.uc && !c.id.startsWith(`TC-${c.uc.slice(3).replace('-', '')}-`))
      out.push(`${c.id} nằm trong mục ${c.uc}`);
  }
  for (const id of uniq(ids.filter((x, i) => ids.indexOf(x) !== i))) out.push(`${id} bị trùng mã`);
  for (const uc of useCases) if (!count.has(uc)) out.push(`${uc} chưa có ca kiểm thử`);
  for (const uc of count.keys()) if (!known.has(uc)) out.push(`${uc} có ca nhưng không có trong Usecase.md`);

  const header = /^\| Use case \| Tên \| Tổng \|(.*)\|$/m.exec(readme)?.[1];
  const types = (header ?? '').split('|').map((t) => t.trim());
  const listed = new Set();
  for (const m of readme.matchAll(/^\| \[(UC-[A-Z]+-\d+)\][^|]*\|[^|]*\| (\d+) \|(.*)\|$/gm)) {
    const [, uc, total, rest] = m;
    listed.add(uc);
    if (Number(total) !== (count.get(uc) ?? 0))
      out.push(`${uc}: bảng phủ ghi ${total} ca, đếm được ${count.get(uc) ?? 0}`);
    rest.split('|').forEach((cell, i) => {
      const n = cases.filter((c) => c.uc === uc && c.type === types[i]).length;
      if (Number(cell.trim() || 0) !== n)
        out.push(`${uc}: bảng phủ ghi ${cell.trim() || 0} ca ${types[i]}, đếm được ${n}`);
    });
  }
  for (const uc of count.keys()) if (!listed.has(uc)) out.push(`${uc} thiếu dòng ở bảng phủ`);
  const all = /\*\*Tổng: (\d+) ca\*\*/.exec(readme)?.[1];
  if (Number(all) !== cases.length) out.push(`README ghi tổng ${all ?? '(không thấy)'} ca, đếm được ${cases.length}`);
  return out;
}

/** Trừ các chỗ đã cho phép; ngoại lệ không còn dùng tới cũng là lỗi để danh sách không phình ra. */
export function applyAllow(group, found, allow) {
  const list = allow[group] ?? {};
  const seen = new Set(found.map((f) => f.key));
  return [
    ...found.filter((f) => !(f.key in list)).map((f) => f.message),
    ...Object.keys(list)
      .filter((k) => !seen.has(k))
      .map((k) => `ngoại lệ "${k}" không còn cần, xóa khỏi ${ALLOW}`),
  ];
}

// ===== Chạy trên repo =====

function run() {
  const read = (p) => readFileSync(join(ROOT, p), 'utf8').replace(/\r\n/g, '\n');
  const tracked = execFileSync('git', ['ls-files', '-co', '--exclude-standard', '-z'], {
    cwd: ROOT,
    maxBuffer: 1 << 26,
  })
    .toString('utf8')
    .split('\0')
    .filter((f) => f && existsSync(join(ROOT, f)));
  const java = tracked
    .filter((f) => f.startsWith(JAVA) && f.endsWith('.java'))
    .map((f) => [f, read(f)]);
  const migrations = readdirSync(join(ROOT, MIGRATIONS))
    .filter((f) => /^V\d+__/.test(f))
    .sort((a, b) => parseInt(a.slice(1), 10) - parseInt(b.slice(1), 10));
  const spec = read(API_SPEC);
  const entity = read(ENTITY);
  const checklist = read(CHECKLIST);
  const allow = JSON.parse(read(ALLOW));

  const code = new Set(
    java
      .filter(([f]) => f.endsWith('Controller.java'))
      .flatMap(([, s]) => endpointsInController(s))
      .filter((k) => !/ \/(dev|actuator)\b/.test(k)),
  );
  const documented = endpointsInDoc(spec);
  const defined = endpointsInDoc(spec, true);
  const { tables, indexes } = schemaOf(migrations.map((f) => read(`${MIGRATIONS}/${f}`)));
  const sections = entitySections(entity);
  const codeEnums = new Map(java.flatMap(([, s]) => [...enumsIn(s)]));
  const persisted = uniq(java.flatMap(([, s]) => persistedEnumTypes(s))).filter((e) =>
    codeEnums.has(e),
  );
  const docEnums = enumsIn(entity.slice(entity.indexOf('# PHỤ LỤC A')));
  const backendErrors = errorCodesIn(read(`${JAVA}/common/error/ErrorCode.java`));
  const specErrors = new Set(
    [...spec.matchAll(/^\| `(GNE-[A-Z]{3,4}-\d{4})` \| \d{3}/gm)].map((m) => m[1]),
  );
  const webErrors = errorCodesIn(read('web/src/shared/api/error-codes.ts'));
  const scenarios = readdirSync(join(ROOT, TESTS)).filter(
    (f) => f.endsWith('.md') && f !== 'README.md',
  );

  const rows = [
    [
      'Use case',
      (checklist.match(/^\| `UC-/gm) ?? []).length,
      `[CHECKLIST_TIEN_DO_UC.md](CHECKLIST_TIEN_DO_UC.md)`,
    ],
    ['Bảng CSDL', tables.size, '[ENTITY.md](diagrams/ClassDiagram/ENTITY.md)'],
    [
      'Enum lưu xuống CSDL',
      persisted.length,
      '[ENTITY.md](diagrams/ClassDiagram/ENTITY.md) Phụ lục A',
    ],
    ['Chỉ mục tạo riêng', indexes.size, '[ENTITY.md](diagrams/ClassDiagram/ENTITY.md) mục 13.1'],
    ['Migration mới nhất', `V${parseInt(migrations.at(-1).slice(1), 10)}`, `\`${MIGRATIONS}\``],
    ['API', code.size, '[API_SPEC.md](document/API_SPEC.md)'],
    ['Mã lỗi', backendErrors.size, '[API_SPEC.md](document/API_SPEC.md) mục 15'],
  ];
  const stats = [
    '<!-- so-lieu:dau -->',
    '| Số liệu | Giá trị | Chi tiết ở |',
    '|---|---:|---|',
    ...rows.map((r) => `| ${r.join(' | ')} |`),
    '<!-- so-lieu:cuoi -->',
  ].join('\n');
  const index = read(INDEX);
  if (process.argv.includes('--write')) {
    writeFileSync(
      join(ROOT, INDEX),
      index.replace(STATS, () => stats),
    );
    console.log(`Đã sinh lại khối số liệu ở ${INDEX}`);
    return;
  }

  // LLD và Document_Vi chép lại danh sách bảng, mã lỗi (LLD thêm tác vụ nền) để đọc rời: phải khớp tuyệt đối
  const jobs = new Set(
    java.filter(([, s]) => /^\s*@Scheduled\(/m.test(s)).map(([f]) => basename(f, '.java')),
  );
  const designDiff = ['LLD.md', 'Document_Vi.md'].flatMap((name) => {
    const text = read(`docs/Document/document/${name}`);
    const rowKeys = (re) => new Set([...text.matchAll(re)].map((m) => m[1]));
    const lists = [
      ['bảng', new Set(tables.keys()), rowKeys(/^\| \d+ \| `([a-z_]+)` \| `\w+` \|/gm)],
      ['mã lỗi', backendErrors, rowKeys(/^\| `(GNE-[A-Z]{3,4}-\d{4})` \|/gm)],
    ];
    if (name === 'LLD.md')
      lists.push(['tác vụ', jobs, rowKeys(/^\| `(\w+(?:Job|Sweeper|Service))` \|/gm)]);
    return lists.flatMap(([what, inCode, inDoc]) => [
      ...minus(inCode, inDoc).map((k) => ({
        key: `${name}:${k}`,
        message: `${name} thiếu ${what} ${k}`,
      })),
      ...minus(inDoc, inCode).map((k) => ({
        key: `${name}:${k}`,
        message: `${name} thừa ${what} ${k}`,
      })),
    ]);
  });

  const item = (hint) => (key) => ({ key, message: `${key}: ${hint}` });
  const enumDiff = persisted.flatMap((e) => {
    const doc = docEnums.get(e);
    if (!doc) return [{ key: e, message: `${e}: enum lưu CSDL chưa có ở ENTITY Phụ lục A` }];
    const a = minus(codeEnums.get(e), new Set(doc));
    const b = minus(doc, new Set(codeEnums.get(e)));
    return a.length || b.length
      ? [
          {
            key: e,
            message: `${e}: ENTITY thiếu [${a}]${b.length ? `, thừa [${b}]` : ''}`,
          },
        ]
      : [];
  });
  const targets = linkTargets(tracked);
  const links = tracked
    .filter(
      (f) => f.endsWith('.md') && !f.startsWith('server-python/') && !f.includes('node_modules'),
    )
    .flatMap((f) =>
      localLinks(read(f))
        .filter(
          (h) => !inRepo(h.startsWith('/') ? h.slice(1) : join(dirname(f), h), targets),
        )
        .map((h) => ({
          key: `${f} → ${h}`,
          message: `${f}: liên kết hỏng ${h}`,
        })),
    );
  const usecases = read(USECASES);
  const cases = readdirSync(join(ROOT, FULL_TESTS))
    .filter((f) => /^\d.*\.md$/.test(f))
    .flatMap((f) => testCases(read(`${FULL_TESTS}/${f}`)));
  const useCaseIds = uniq([...usecases.matchAll(/^### (UC-[A-Z]+-\d+)\b/gm)].map((m) => m[1]));
  // Plan là lịch sử, không kiểm: mã lỗi ở đó đúng vào ngày viết
  const strayErrors = tracked
    .filter((f) => f.endsWith('.md') && (f.startsWith('docs/') || !f.includes('/')) && f !== 'CHANGELOG.md')
    .flatMap((f) =>
      minus(errorCodesIn(read(f)), backendErrors).map((k) => ({ key: k, message: `${f}: ${k} không có trong ErrorCode.java` })),
    );
  const guideBases = [
    ...GUIDE_BASES,
    ...[...targets].filter((t) => /^plan\/\d{4}-\d{2}-\d{2}$/.test(t)),
  ];
  const checks = {
    'API có trong code, thiếu ở API_SPEC': [
      'api',
      minus(code, new Set(documented.keys())).map(item('thêm vào API_SPEC')),
    ],
    'API có ở API_SPEC, không có trong code': [
      'apiDocOnly',
      minus(defined.keys(), code)
        .filter((k) => !k.includes(' /dev/'))
        .map((k) => ({
          key: k,
          message: `${API_SPEC}:${defined.get(k)} ${k}: bỏ hoặc sửa`,
        })),
    ],
    'Bảng thiếu ở ENTITY': [
      'table',
      minus(tables.keys(), new Set(sections.keys())).map(item('thêm mục cho bảng')),
    ],
    'Cột thiếu ở ENTITY': [
      'column',
      missingColumns(tables, sections).map(item('thêm vào phần của bảng')),
    ],
    'Chỉ mục thiếu ở ENTITY': [
      'index',
      uniq(indexes.keys())
        .filter((i) => !new RegExp(`\\b${i}\\b`).test(entity))
        .map(item('thêm vào ENTITY mục 13.1')),
    ],
    'Enum lệch ENTITY': ['enum', enumDiff],
    'Mã lỗi thiếu ở API_SPEC': [
      'error',
      minus(backendErrors, specErrors).map(item('thêm vào API_SPEC mục 15')),
    ],
    'Mã lỗi API_SPEC không có trong backend': [
      'errorDocOnly',
      minus(specErrors, backendErrors).map(item('bỏ khỏi API_SPEC mục 15')),
    ],
    'Tài liệu thiết kế lệch code (bảng, mã lỗi, tác vụ nền)': ['design', designDiff],
    'Mã lỗi thiếu ở web': [
      'errorWeb',
      minus(backendErrors, webErrors).map(item('thêm vào error-codes.ts, vi.json, en.json')),
    ],
    'Liên kết hỏng': ['link', links],
    'Đường dẫn trong CLAUDE.md không mở được': [
      'guidePath',
      quotedPaths(read('CLAUDE.md'))
        .filter((p) => !guideBases.some((b) => inRepo(join(b, p), targets)))
        .map(item('sửa lại đường dẫn trong CLAUDE.md')),
    ],
    'Kịch bản kiểm thử chưa có trong mục lục': [
      'scenario',
      scenarios
        .filter((f) => !read(`${TESTS}/README.md`).includes(f))
        .map(item(`thêm vào ${TESTS}/README.md`)),
    ],
    'API trong Usecase.md không có trong code': [
      'usecaseApi',
      [...endpointsInDoc(usecases)]
        .filter(([k]) => !matchesEndpoint(k, code))
        .map(([k, line]) => ({ key: k, message: `${USECASES}:${line} ${k}: sửa theo API_SPEC` })),
    ],
    'Mã lỗi lạ trong tài liệu': ['errorStray', strayErrors],
    'Use case, ca kiểm thử và bảng phủ': [
      'coverage',
      coverageProblems(useCaseIds, cases, read(`${FULL_TESTS}/README.md`)).map((m) => ({
        key: m,
        message: m,
      })),
    ],
    Checklist: ['checklist', checklistProblems(checklist).map((m) => ({ key: m, message: m }))],
    'Khối số liệu': [
      'stats',
      STATS.exec(index)?.[0] === stats
        ? []
        : [
            {
              key: 'stats',
              message: `${INDEX} đã cũ, chạy: node scripts/check-docs.mjs --write`,
            },
          ],
    ],
  };
  let failed = 0;
  for (const [title, [group, found]] of Object.entries(checks)) {
    const problems = applyAllow(group, found, allow);
    if (!problems.length) continue;
    failed += problems.length;
    console.error(`\n✗ ${title} (${problems.length})`);
    for (const p of problems) console.error(`  - ${p}`);
  }
  if (process.argv.includes('--dump')) {
    // Lập danh sách ngoại lệ ban đầu từ hiện trạng
    console.log(
      JSON.stringify(
        Object.fromEntries(Object.values(checks).map(([g, f]) => [g, f.map((x) => x.key)])),
        null,
        2,
      ),
    );
  }
  if (failed) {
    console.error(
      `\n${failed} chỗ tài liệu lệch với code. Bảng "đổi gì thì sửa file nào": ${INDEX}`,
    );
    process.exit(1);
  }
  const left = Object.values(allow).reduce((n, g) => n + Object.keys(g).length, 0);
  console.log(`Tài liệu khớp với code (${left} ngoại lệ có lý do).`);
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) run();
