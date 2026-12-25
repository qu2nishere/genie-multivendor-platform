#!/usr/bin/env node
// Chạy trọn các luồng trên backend thật rồi đối chiếu sổ cái (plan 2026-12-23 quét toàn diện N10.03, K01–K08).
// Cách dựng môi trường riêng: scripts/dev/e2e-stack.md. Cổng thanh toán, hãng vận chuyển ở chế độ giả lập (stub).
//   BASE=http://localhost:18080 MAILPIT=http://localhost:58025 PG=genie-e2e-postgres-1 node scripts/dev/real-run.mjs [mã luồng…]
// Không ghi mã luồng thì chạy mọi luồng không cần dịch vụ ngoài. Luồng cần dịch vụ thật (AI, FEES) phải gọi đích danh.
// Script TẠO đơn, tài khoản, giao dịch thật trong CSDL nó trỏ tới — chỉ chạy với CSDL thử.
import { check, ctx, newBuyer, results } from './real-run/lib.mjs';
import { moneyFlows } from './real-run/money.mjs';
import { booksFlows } from './real-run/books.mjs';
import { platformFlows } from './real-run/platform.mjs';
import { shopFlows } from './real-run/shop.mjs';
import { handoverFlows } from './real-run/handover.mjs';
import { externalFlows as services } from './real-run/external.mjs';
import { gatewayFlows } from './real-run/gateway.mjs';

const only = process.argv.slice(2);
const { LEDGER, WITHDRAW_LIMITS, ...money } = moneyFlows;
// Chỉ chạy khi gọi tên: cần dịch vụ thật, hoặc chạy lâu vì phải đợi mã xác minh.
const externalFlows = { ...services, ...gatewayFlows, WITHDRAW_LIMITS };
const flows = {
  ...money,
  ...booksFlows,
  ...platformFlows,
  ...shopFlows,
  ...handoverFlows,
  LEDGER,
  ...externalFlows,
};
const unknown = only.filter((n) => !flows[n]);
if (unknown.length) {
  console.error(`Không có luồng ${unknown.join(', ')}. Có: ${Object.keys(flows).join(', ')}`);
  process.exit(2);
}

ctx.buyer = await newBuyer();
for (const [name, run] of Object.entries(flows)) {
  if (only.length ? !only.includes(name) : externalFlows[name]) continue;
  console.log(`\n== ${name}`);
  try {
    await run();
  } catch (e) {
    check(`${name}-DỪNG`, 'Luồng dừng giữa chừng', false, String(e.message));
  }
}
const failed = results.filter((r) => !r.ok);
console.log(
  `\n${results.length - failed.length}/${results.length} phép kiểm đạt${failed.length ? `; sai: ${failed.map((r) => r.id).join(', ')}` : ''}`,
);
process.exit(failed.length ? 1 : 0);
