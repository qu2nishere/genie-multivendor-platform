// E2E bộ lọc (plan 2026-12-23 U05): khoảng ngày, loại, hãng, trạng thái nằm trên URL nên tải lại vẫn giữ; lọc không ra thì
// báo riêng và có nút xóa; nút "Chạy đối soát" ở Sổ cái.
import { expect, test, type Page } from '@playwright/test';

test.describe.configure({ timeout: 60_000 });
test.use({ actionTimeout: 8_000 });

async function open(
  page: Page,
  baseURL: string,
  path: string,
  state: Record<string, unknown> = {},
) {
  await page.context().addCookies([{ name: 'genie_logged_in', value: '1', url: baseURL }]);
  await page.addInitScript((s) => {
    sessionStorage.setItem('genie.popup.seen', '1');
    if (sessionStorage.getItem('e2e.seeded')) return;
    sessionStorage.setItem('e2e.seeded', '1');
    for (const [k, v] of Object.entries(s))
      sessionStorage.setItem(`genie.mock.${k}`, JSON.stringify(v));
  }, state);
  await page.goto(path, { waitUntil: 'networkidle' });
}

const main = (page: Page) => page.locator('main');
const param = (page: Page, k: string) => new URL(page.url()).searchParams.get(k);
async function pick(page: Page, box: string, option: string) {
  await main(page).getByRole('combobox', { name: box }).click();
  await page.getByRole('option', { name: option, exact: true }).click();
}

const entry = (seq: number, at: string, reference: string) => ({
  seq,
  created_at: `${at}+07:00`,
  event_type: 'ESCROW_IN',
  reference,
  account: 'BANK',
  debit: 100_000,
  credit: null,
});
const LEDGER = [
  entry(4, '2026-06-20T00:00:00', 'REF-SAU'),
  entry(3, '2026-06-19T23:59:59', 'REF-CUOI-NGAY'),
  entry(2, '2026-06-19T00:00:00', 'REF-DAU-NGAY'),
  entry(1, '2026-06-01T10:00:00', 'REF-CU'),
];

test('sổ cái: lọc đúng một ngày Việt Nam, tải lại vẫn giữ, xóa lọc trở về đủ dòng', async ({
  page,
  baseURL,
}) => {
  await open(page, baseURL!, '/admin/ledger', { 'admin.ledger': LEDGER });
  const rows = main(page).locator('tbody tr');
  await expect(rows).toHaveCount(4);
  await pick(page, 'Khoảng thời gian', 'Tự chọn ngày');
  await main(page).getByLabel('Từ ngày').fill('2026-06-19');
  await main(page).getByLabel('Đến ngày').fill('2026-06-19');
  await expect(rows).toHaveCount(2);
  await expect(main(page)).toContainText('REF-CUOI-NGAY');
  await expect(main(page)).toContainText('REF-DAU-NGAY');

  await page.reload({ waitUntil: 'networkidle' });
  await expect(rows).toHaveCount(2);
  expect([param(page, 'range'), param(page, 'from'), param(page, 'to')]).toEqual([
    'CUSTOM',
    '2026-06-19',
    '2026-06-19',
  ]);
  // file xuất dùng cùng bộ lọc
  const file = page.waitForEvent('download');
  await main(page).getByRole('button', { name: 'Xuất sổ cái' }).click();
  const chunks: Buffer[] = [];
  for await (const c of await (await file).createReadStream()) chunks.push(c as Buffer);
  const csv = Buffer.concat(chunks).toString('utf8');
  expect(csv).toContain('REF-DAU-NGAY');
  expect(csv).not.toContain('REF-SAU');

  await main(page).getByRole('button', { name: 'Xóa bộ lọc' }).click();
  await expect(rows).toHaveCount(4);
  expect(new URL(page.url()).search).toBe('');
});

test('sổ cái: ngày đảo ngược báo ngay và khóa nút xuất; lọc không ra có câu riêng', async ({
  page,
  baseURL,
}) => {
  await open(page, baseURL!, '/admin/ledger?range=CUSTOM&from=2026-06-19&to=2026-06-10', {
    'admin.ledger': LEDGER,
  });
  await expect(main(page).getByRole('alert')).toContainText('“Đến ngày” không được trước');
  await expect(main(page).getByRole('button', { name: 'Xuất sổ cái' })).toBeDisabled();
  await main(page).getByLabel('Từ ngày').fill('2026-06-09');
  await expect(main(page).getByRole('alert')).toHaveCount(0);
  await expect(main(page)).toContainText('Không có kết quả nào khớp bộ lọc.');
  await main(page).getByRole('button', { name: 'Xóa bộ lọc' }).last().click();
  await expect(main(page).locator('tbody tr')).toHaveCount(4);
});

test('sổ cái: chạy đối soát hiện kết quả', async ({ page, baseURL }) => {
  await open(page, baseURL!, '/admin/ledger');
  await main(page).getByRole('button', { name: 'Chạy đối soát' }).click();
  const dialog = page.getByRole('dialog', { name: 'Kết quả đối soát' });
  await expect(dialog).toContainText('Không có lệch. Đã kiểm 11 mục');
});

test('đòi hãng: lọc loại và hãng, số trên tab đổi theo, đổi tab vẫn giữ lọc', async ({
  page,
  baseURL,
}) => {
  await open(page, baseURL!, '/admin/carrier-claims');
  const rows = main(page).locator('tbody tr');
  const before = await rows.count();
  expect(before).toBeGreaterThan(0);
  await pick(page, 'Lọc theo hãng vận chuyển', 'Genie Express');
  await expect(main(page)).toContainText('Không có kết quả nào khớp bộ lọc.');
  await main(page)
    .getByRole('tab', { name: /Đang đòi hãng/ })
    .click();
  expect(param(page, 'carrier')).toBe('GENIE_EXPRESS');
  await main(page)
    .getByRole('tab', { name: /Chờ xác minh/ })
    .click();
  await main(page).getByRole('button', { name: 'Xóa bộ lọc' }).first().click();
  await expect(rows).toHaveCount(before);
  await pick(page, 'Lọc theo loại', 'Mất khi đi giao');
  expect(param(page, 'kind')).toBe('LOST_OUTBOUND');
});

test('tất toán: lọc loại và trạng thái', async ({ page, baseURL }) => {
  const slip = (id: number, kind: string, status: string) => ({
    id,
    code: `STL-${id}`,
    kind,
    counterparty: 'GHN',
    settled_amount: 1000,
    bank_amount: 1000,
    difference_amount: 0,
    difference_reason: null,
    status,
    created_at: '2026-06-10T10:00:00+07:00',
    posted_at: null,
    transfer: null,
    items: [],
    entries: [],
  });
  await open(page, baseURL!, '/admin/settlements', {
    'admin.settlements': [
      slip(3, 'CARRIER_PAYMENT', 'PENDING'),
      slip(2, 'CARRIER_PAYMENT', 'POSTED'),
      slip(1, 'GATEWAY_PAYOUT', 'POSTED'),
    ],
  });
  const rows = main(page).locator('tbody tr');
  await expect(rows).toHaveCount(3);
  await pick(page, 'Lọc theo trạng thái', 'Đã ghi sổ');
  await expect(rows).toHaveCount(2);
  await page.goto('/admin/settlements?kind=CARRIER_PAYMENT&status=POSTED', {
    waitUntil: 'networkidle',
  });
  await expect(rows).toHaveCount(1);
  await expect(rows).toContainText('STL-2');
});

test('đơn của shop: lọc theo ngày đặt, số trên tab theo cùng khoảng, đổi tab giữ khoảng ngày', async ({
  page,
  baseURL,
}) => {
  await open(page, baseURL!, '/seller/orders');
  const cards = main(page).locator('article');
  const all = await cards.count();
  await pick(page, 'Khoảng thời gian', 'Hôm nay');
  await expect.poll(() => cards.count()).toBeLessThan(all);
  await main(page)
    .getByRole('tab', { name: /Đã giao/ })
    .click();
  expect([param(page, 'tab'), param(page, 'range')]).toEqual(['DELIVERED', 'TODAY']);
  await page.reload({ waitUntil: 'networkidle' });
  await expect(main(page).getByRole('combobox', { name: 'Khoảng thời gian' })).toContainText(
    'Hôm nay',
  );
  await main(page).getByRole('button', { name: 'Xóa bộ lọc' }).first().click();
  expect(param(page, 'range')).toBeNull();
  expect(param(page, 'tab')).toBe('DELIVERED');
});

test('nhật ký: bộ lọc nằm trên URL, mặc định 7 ngày qua', async ({ page, baseURL }) => {
  await open(page, baseURL!, '/admin/audit-logs');
  await expect(main(page).getByRole('combobox', { name: 'Khoảng thời gian' })).toContainText(
    '7 ngày qua',
  );
  await main(page)
    .getByRole('textbox', { name: 'Tìm' })
    .or(main(page).getByRole('searchbox'))
    .first()
    .fill('khong-co-dau');
  await expect(main(page)).toContainText('Không có kết quả nào khớp bộ lọc.');
  expect(param(page, 'q')).toBe('khong-co-dau');
});
