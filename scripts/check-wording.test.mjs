// node --test scripts/check-wording.test.mjs (plan 2026-12-24 đồng bộ, CU07.03)
import assert from 'node:assert/strict';
import test from 'node:test';
import { badWords, flatten, problems, rawText, surfaceOf } from './check-wording.mjs';

const words = (text, surface = 'buyer', lang = 'vi') =>
  badWords(text, surface, lang).map((b) => b.word);

test('finds banned words in any letter case', () => {
  assert.deepEqual(words('Tiền trong Escrow'), ['Escrow']);
  assert.deepEqual(words('tiền ESCROW'), ['ESCROW']);
  assert.deepEqual(words('Tiền ký quỹ'), ['ký quỹ']);
});

test('ignores banned words inside other words', () => {
  assert.deepEqual(words('Blog và catalog của shop'), []);
  assert.deepEqual(words('Capital, dược phẩm, KHUYẾN MÃI'), []);
  assert.deepEqual(words('Xu hướng tuần này'), []);
  assert.deepEqual(words('Nhận 100 Xu'), ['Xu']);
});

test('reads decomposed accents and skips placeholders, tags and addresses', () => {
  assert.deepEqual(words('ký quỹ'.normalize('NFD')), ['ký quỹ']);
  assert.deepEqual(words('{token} <b class="api">x</b> login@genie.vn https://genie.vn/api'), []);
});

test('applies each list to the right audience and language', () => {
  assert.equal(surfaceOf('admin-kyc.title'), 'admin');
  assert.equal(surfaceOf('seller.shell.nav'), 'seller');
  assert.equal(surfaceOf('administrator.x'), 'buyer');
  assert.deepEqual(words('Hồ sơ KYC', 'admin'), []);
  assert.deepEqual(words('Hồ sơ KYC', 'seller'), ['KYC']);
  assert.deepEqual(words('Net revenue', 'seller', 'en'), []);
  assert.deepEqual(words('Đã huỷ đơn'), ['huỷ']);
});

test('finds text written straight into a component', () => {
  const src =
    '// GMV\n<th>GMV</th> {x.views} · CTR {x.rate} <Logo sub="Admin Console" /> {t(\'a.gmv\')}';
  assert.deepEqual(rawText(src), ['GMV', '· CTR', 'Admin Console']);
});

test('flattens nested keys', () => {
  assert.deepEqual(flatten({ a: { b: 'x' }, c: 'y' }), [
    ['a.b', 'x'],
    ['c', 'y'],
  ]);
});

test('honours exceptions and reports the unused ones', () => {
  const dicts = { vi: { auth: { demo: 'demo' } }, en: { auth: { demo: 'x' } } };
  assert.equal(problems(dicts, {}).length, 1);
  assert.deepEqual(problems(dicts, { 'auth.demo': 'lý do' }), []);
  assert.deepEqual(problems(dicts, { 'auth.*': 'lý do' }), []);
  assert.deepEqual(problems(dicts, { 'auth.demo': 'lý do', 'x.y': 'cũ' }), [
    'ngoại lệ không còn dùng: x.y',
  ]);
});
