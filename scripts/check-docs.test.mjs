// node --test scripts/check-docs.test.mjs (plan 2026-12-23 quét toàn diện T01.02)
import assert from 'node:assert/strict';
import test from 'node:test';
import {
  applyAllow,
  checklistProblems,
  coverageProblems,
  endpointsInController,
  endpointsInDoc,
  entitySections,
  enumsIn,
  inRepo,
  linkTargets,
  localLinks,
  matchesEndpoint,
  missingColumns,
  normPath,
  persistedEnumTypes,
  quotedPaths,
  schemaOf,
  testCases,
} from './check-docs.mjs';

test('reads controller endpoints and ignores variable names', () => {
  const src = `@RequestMapping("/api/v1/orders")
    class A { @GetMapping void a(){} @PostMapping("/{orderId}/cancel") void b(){}
    @GetMapping(value = {"/x", "/y"}, produces = "text/csv") void c(){} }`;
  assert.deepEqual(endpointsInController(src), [
    'GET /orders',
    'POST /orders/{}/cancel',
    'GET /orders/x',
    'GET /orders/y',
  ]);
  assert.equal(normPath('/api/v1/orders/{id}?page=1'), '/orders/{}');
});

test('reads documented endpoints, headings only when asked', () => {
  const md = '#### `GET /a/{id}?q` · `PUT /a/{id}`\ntên cũ `POST /old`';
  assert.deepEqual([...endpointsInDoc(md).keys()], ['GET /a/{}', 'PUT /a/{}', 'POST /old']);
  assert.deepEqual([...endpointsInDoc(md, true).keys()], ['GET /a/{}', 'PUT /a/{}']);
});

test('replays migrations in order', () => {
  const { tables, indexes } = schemaOf([
    `CREATE TABLE a (id BIGINT PRIMARY KEY, price NUMERIC(19, 2) DEFAULT 0, -- giá, có dấu phẩy
       note VARCHAR(10) DEFAULT 'x;y', CONSTRAINT ck CHECK (price > 0), UNIQUE (note));
     CREATE INDEX idx_a_note ON a (note);`,
    `ALTER TABLE a ADD COLUMN b INT, DROP COLUMN note; DROP INDEX idx_a_note;
     CREATE UNIQUE INDEX IF NOT EXISTS uk_a_b ON a (b) WHERE b IS NOT NULL;`,
  ]);
  assert.deepEqual([...tables.get('a')], ['id', 'price', 'b']);
  assert.deepEqual([...indexes], [['uk_a_b', 'a']]);
});

test('finds columns that the entity reference does not mention', () => {
  const doc = '# x\n## 1. `A`\nBảng: `a_items`\nprivate Long orderId;\nprivate Category category;\n## 2. B\nshippingCarrier';
  const tables = new Map([['a_items', new Set(['order_id', 'category_id', 'shipping_carrier'])]]);
  assert.deepEqual(missingColumns(tables, entitySections(doc)), ['a_items.shipping_carrier']);
});

test('reads enums with bodies, arguments and comments', () => {
  const src = `Tổng hợp 63 enum dùng trong TLCN
    enum A { X, Y } // enum lưu
    enum B implements I { P("a, b"), /* bỏ */ Q(Z); private final int n; B(int n) {} }`;
  assert.deepEqual([...enumsIn(src)], [
    ['A', ['X', 'Y']],
    ['B', ['P', 'Q']],
  ]);
  assert.deepEqual(
    persistedEnumTypes('@Enumerated(EnumType.STRING)\n@Column(length = 20)\nprivate Kind kind;'),
    ['Kind'],
  );
});

test('keeps only links to files in the repo', () => {
  const md = '[a](b/c.md#x) [w](https://x.y) [k](#neo) `[m](bỏ.md)` [d](<Quản Lý.xlsx>) [e](Qu%E1%BA%A3n.md)';
  assert.deepEqual(localLinks(md), ['b/c.md', 'Quản Lý.xlsx', 'Quản.md']);
});

test('finds file paths written in backticks and skips patterns', () => {
  const md = '`docs/a/B.md` · `web/src/x.test.ts` · `src/features/<x>/` · `**/*.ts` · `npm run test` · `c1.md`';
  assert.deepEqual(quotedPaths(md), ['docs/a/B.md', 'web/src/x.test.ts']);
});

test('links must point at files or folders in git, not at the author’s disk', () => {
  const targets = linkTargets(['docs/a/x.md', 'README.md']);
  assert.ok(inRepo('docs/a/x.md', targets));
  assert.ok(inRepo('docs/a/', targets));
  assert.ok(inRepo('docs/b/../../README.md', targets));
  assert.ok(!inRepo('../elsewhere/x.md', targets));
  assert.ok(!inRepo('docs/a/ignored.md', targets));
});

test('checks checklist rows against their marks and totals', () => {
  const row = (id, marks, status) => `| \`UC-A-${id}\` | Tên | S1 | \`/x\` | ${marks} | ${status} | N |`;
  const text = (done, doing) =>
    [
      '| Tổng use case | **3** |',
      `| Đã triển khai (đủ lớp) | **${done}** |`,
      `| Đang triển khai | **${doing}** |`,
      row('01', '☑ | ☑ | ☑ | ☑ | ☑', '✅ Đã triển khai'),
      row('02', '— | ☑ | ☑ | — | ☑', '✅ Đã triển khai'),
      row('03', '☑ | ☑ | ☑ | ☑ | ☐', '🟡 Đang triển khai'),
    ].join('\n');
  assert.deepEqual(checklistProblems(text(2, 1)), []);
  assert.equal(checklistProblems(text(1, 1)).length, 1);
  assert.equal(checklistProblems(text(2, 1).replace('☐', '☑')).length, 1);
});

test('allow list hides known gaps and complains when a gap is gone', () => {
  const found = [
    { key: 'a', message: 'a thiếu' },
    { key: 'b', message: 'b thiếu' },
  ];
  assert.deepEqual(applyAllow('g', found, { g: { a: 'lý do' } }), ['b thiếu']);
  assert.match(applyAllow('g', [], { g: { a: 'lý do' } })[0], /không còn cần/);
});

test('matches a concrete value against a path variable, but not another route', () => {
  const code = new Set(['POST /auth/oauth/{}/token', 'GET /orders/{}']);
  assert.ok(matchesEndpoint('POST /auth/oauth/google/token', code));
  assert.ok(matchesEndpoint('GET /orders/{}', code));
  assert.ok(!matchesEndpoint('GET /auth/oauth/google/token', code));
  assert.ok(!matchesEndpoint('GET /orders/1/items', code));
});

test('compares use cases, test cases and the coverage table', () => {
  const md = '## UC-A-01 — Tên\n| TC-A01-01 | Chính | x | y | ☐ |\n| TC-A01-02 | Biên | x | y | ☐ |\n## E2E-01\n| TC-E2E-01-01 | Chính | x | y | ☐ |';
  const readme = (total, chinh, bien, all) =>
    `**Tổng: ${all} ca**\n| Use case | Tên | Tổng | Chính | Biên |\n|---|---|---:|---:|---:|\n| [UC-A-01](a.md#x) | Tên | ${total} | ${chinh} | ${bien} |`;
  const cases = testCases(md);
  assert.deepEqual(cases.map((c) => c.uc), ['UC-A-01', 'UC-A-01', null]);
  assert.deepEqual(coverageProblems(['UC-A-01'], cases, readme(2, 1, 1, 3)), []);
  assert.equal(coverageProblems(['UC-A-01'], cases, readme(3, 1, 1, 3)).length, 1);
  assert.equal(coverageProblems(['UC-A-01'], cases, readme(2, 2, '', 3)).length, 2);
  assert.equal(coverageProblems(['UC-A-01'], cases, readme(2, 1, 1, 9)).length, 1);
  assert.deepEqual(coverageProblems(['UC-A-01', 'UC-B-02'], cases, readme(2, 1, 1, 3)), ['UC-B-02 chưa có ca kiểm thử']);
  assert.equal(coverageProblems([], cases, readme(2, 1, 1, 3)).length, 1);
  const twice = [...cases, { ...cases[0] }, { id: 'TC-B09-01', type: 'Chính', uc: 'UC-A-01' }];
  const found = coverageProblems(['UC-A-01'], twice, readme(4, 3, 1, 5));
  assert.deepEqual(found, ['TC-B09-01 nằm trong mục UC-A-01', 'TC-A01-01 bị trùng mã']);
});
