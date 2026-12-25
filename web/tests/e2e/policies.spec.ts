// Mọi trang chính sách ở cả hai khổ màn (plan 2026-12-24 đồng bộ, CS04.03): đúng một tiêu đề chính, trang không tràn ngang,
// bảng rộng cuộn trong khung riêng, liên kết trong bài mở được. Danh sách trang lấy từ sitemap nên trang mới tự được kiểm.
import { expect, test } from '@playwright/test';

test('mọi trang chính sách đọc được ở khổ hiện tại', async ({ page, request }) => {
  test.setTimeout(90_000);
  const sitemap = await (await request.get('/sitemap.xml')).text();
  const paths = [
    ...new Set([...sitemap.matchAll(/<loc>[^<]*?(\/policies\/[\w-]+)<\/loc>/g)].map((m) => m[1]!)),
  ];
  expect(paths.length).toBeGreaterThan(20);

  const links = new Set<string>();
  for (const path of paths) {
    await page.goto(path, { waitUntil: 'domcontentloaded' });
    const found = await page.evaluate(() => ({
      h1: document.querySelectorAll('h1').length,
      overflow: document.documentElement.scrollWidth - window.innerWidth,
      // Bảng rộng hơn màn hình thì chính nó hoặc một phần tử bao phải cuộn ngang được
      stuck: [...document.querySelectorAll('table')].filter((t) => {
        if (t.scrollWidth <= window.innerWidth) return false;
        for (let e: Element | null = t; e; e = e.parentElement)
          if (/auto|scroll/.test(getComputedStyle(e).overflowX)) return false;
        return true;
      }).length,
      links: [...document.querySelectorAll('main a[href^="/"]')].map(
        (a) => new URL((a as HTMLAnchorElement).href).pathname,
      ),
    }));
    expect.soft(found.h1, `${path}: số tiêu đề chính`).toBe(1);
    expect.soft(found.overflow, `${path}: tràn ngang`).toBeLessThanOrEqual(0);
    expect.soft(found.stuck, `${path}: bảng không cuộn được`).toBe(0);
    found.links.forEach((l) => links.add(l));
  }
  for (const l of links) expect.soft((await request.get(l)).status(), l).toBeLessThan(400);
});
