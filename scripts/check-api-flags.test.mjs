// node --test scripts/check-api-flags.test.mjs (plan 2026-12-23 rà soát F01.03)
import assert from 'node:assert/strict';
import test from 'node:test';
import { flagsInConfig, flagsInSource, problems } from './check-api-flags.mjs';

test('reads flags from source', () => {
  const src = `const A = isMocked('cart');\nif (isMocked("seller-search")) {}\nisMocked(\n  'x',\n);`;
  assert.deepEqual(flagsInSource(src), ['cart', 'seller-search', 'x']);
});

test('reads the three config shapes', () => {
  assert.deepEqual(flagsInConfig('# PUBLIC_REAL_API=no\nPUBLIC_REAL_API=a, b\r\n'), ['a', 'b']);
  assert.deepEqual(flagsInConfig('ARG PUBLIC_REAL_API=a,b\nENV PUBLIC_REAL_API=$X'), ['a', 'b']);
  assert.deepEqual(flagsInConfig('  PUBLIC_REAL_API: ${PUBLIC_REAL_API:-a,b}'), ['a', 'b']);
  assert.equal(flagsInConfig('PUBLIC_USE_MOCK=true'), null);
});

test('reports missing, unknown, early and repeated flags', () => {
  const pending = { later: 'x' };
  assert.deepEqual(problems(['a', 'later'], ['a'], pending), []);
  assert.deepEqual(problems(['a', 'b'], ['a'], pending), ['thiếu: b']);
  assert.deepEqual(problems(['a'], ['a', 'z'], pending), ['không có trong mã nguồn: z']);
  assert.deepEqual(problems(['a', 'later'], ['a', 'later'], pending), [
    'chưa có backend mà đã bật: later',
  ]);
  assert.deepEqual(problems(['a'], ['a', 'a'], pending), ['lặp: a']);
  assert.equal(problems(['a'], null, pending).length, 1);
});
