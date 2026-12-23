#!/usr/bin/env node
// Giả lập hành trình vận đơn của hãng trên máy dev (plan sửa sổ cái L04.08) — gọi webhook thật của backend
// POST /api/v1/shipping/{carrier}/webhook/{secret} (CarrierWebhookController) theo đúng payload GHN.
//
//   node scripts/webhooks/carrier-journey.mjs --tracking GHN123 --status lost
//   node scripts/webhooks/carrier-journey.mjs --tracking GHN123 --journey lost      # picked → storing → lost
//   node scripts/webhooks/carrier-journey.mjs --tracking GHN123 --journey delivered # picked → storing → delivering → delivered
//
// Tham số: --carrier (mặc định GHN), --api (mặc định http://localhost:8080/api/v1), --secret (mặc định biến môi trường
// <CARRIER>_WEBHOOK_SECRET, đọc cả file .env ở gốc repo). Chỉ dùng cho máy dev — không trỏ vào máy chủ thật.
import { existsSync, readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const JOURNEYS = {
  lost: ['picked', 'storing', 'lost'],
  delivered: ['picked', 'storing', 'delivering', 'delivered'],
  failed: ['picked', 'storing', 'delivering', 'delivery_fail', 'return', 'returned'],
};

function args(argv) {
  const out = {};
  for (let i = 0; i < argv.length; i += 1) {
    if (argv[i].startsWith('--')) out[argv[i].slice(2)] = argv[i + 1];
  }
  return out;
}

function dotenv() {
  const file = resolve(dirname(fileURLToPath(import.meta.url)), '../../.env');
  if (!existsSync(file)) return {};
  return Object.fromEntries(
    readFileSync(file, 'utf8')
      .split(/\r?\n/)
      .filter((l) => /^[A-Z0-9_]+=/.test(l))
      .map((l) => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1).replace(/^"|"$/g, '')]),
  );
}

const a = args(process.argv.slice(2));
const carrier = (a.carrier ?? 'GHN').toUpperCase();
const api = (a.api ?? 'http://localhost:8080/api/v1').replace(/\/$/, '');
const secret = a.secret ?? process.env[`${carrier}_WEBHOOK_SECRET`] ?? dotenv()[`${carrier}_WEBHOOK_SECRET`];
if (!a.tracking || (!a.status && !a.journey) || !secret) {
  console.error('Cần --tracking và --status / --journey; secret lấy từ --secret hoặc ' + `${carrier}_WEBHOOK_SECRET.`);
  process.exit(1);
}
const steps = a.journey ? JOURNEYS[a.journey] : [a.status];
if (!steps) {
  console.error(`Hành trình lạ: ${a.journey}. Có: ${Object.keys(JOURNEYS).join(', ')}`);
  process.exit(1);
}

const start = Date.now() - steps.length * 60_000;
for (const [i, status] of steps.entries()) {
  const body = {
    OrderCode: a.tracking,
    Status: status,
    Time: new Date(start + i * 60_000).toISOString(),
    Warehouse: 'Kho giả lập',
    Reason: `Giả lập ${status}`,
  };
  const res = await fetch(`${api}/shipping/${carrier.toLowerCase()}/webhook/${encodeURIComponent(secret)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  console.log(`${status.padEnd(14)} → HTTP ${res.status}`);
  if (!res.ok) process.exit(1);
}
