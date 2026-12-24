// @vitest-environment node
import { AsyncLocalStorage } from 'node:async_hooks';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from './errors';
import { request } from './http';
import { isNotFoundError, isUnavailableError, orNull } from './page-error';
import { registerServerContext, type ServerContext } from './server-context';

const scope = new AsyncLocalStorage<ServerContext>();
const visitor = (forwardedFor: string | null): ServerContext => ({ forwardedFor, memo: new Map() });
const fetchMock = vi.fn<typeof fetch>();
const sentTo = (i: number) =>
  (fetchMock.mock.calls[i][1]?.headers as Record<string, string>)['X-Forwarded-For'];

beforeEach(() => {
  registerServerContext(() => scope.getStore());
  fetchMock.mockImplementation(async (url) => {
    await new Promise((r) => setTimeout(r, 5));
    return Response.json({ code: 'SUCCESS', status: 200, message: 'OK', data: String(url) });
  });
  vi.stubGlobal('fetch', fetchMock);
});
afterEach(() => {
  fetchMock.mockReset();
  vi.unstubAllGlobals();
});

describe('SSR gọi backend thay khách', () => {
  it('gửi kèm nguyên chuỗi địa chỉ, hai request song song không lẫn nhau', async () => {
    await Promise.all([
      scope.run(visitor('203.0.113.7, 10.0.0.2'), () => request('/public/a', { auth: false })),
      scope.run(visitor('198.51.100.9'), () => request('/public/b', { auth: false })),
    ]);
    const byUrl = Object.fromEntries(
      fetchMock.mock.calls.map((c, i) => [String(c[0]).slice(-1), sentTo(i)]),
    );
    expect(byUrl).toEqual({ a: '203.0.113.7, 10.0.0.2', b: '198.51.100.9' });
  });

  it('không có địa chỉ hoặc ngoài SSR thì không gửi header', async () => {
    await scope.run(visitor(null), () => request('/public/a', { auth: false }));
    await request('/public/a', { auth: false });
    expect([sentTo(0), sentTo(1)]).toEqual([undefined, undefined]);
  });

  it('GET trùng địa chỉ trong một trang chỉ gọi một lần; khách khác hoặc tham số khác thì gọi riêng', async () => {
    const get = (page: number) => request('/public/products', { auth: false, query: { page } });
    await scope.run(visitor('1.1.1.1'), () => Promise.all([get(1), get(1), get(2)]));
    expect(fetchMock).toHaveBeenCalledTimes(2);
    await scope.run(visitor('2.2.2.2'), () => get(1));
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it('POST không bao giờ dùng lại kết quả', async () => {
    const post = () => request('/x', { method: 'POST', auth: false, body: {} });
    await scope.run(visitor('1.1.1.1'), () => Promise.all([post(), post()]));
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});

describe('phân loại lỗi khi dựng trang', () => {
  const err = (status: number, code = 'GNE-X') => new ApiError({ code, status, message: '' });

  it('chỉ 404 / 410 là "không tìm thấy"', () => {
    expect([404, 410].map((s) => isNotFoundError(err(s)))).toEqual([true, true]);
    expect([400, 429, 500, 503, 0].some((s) => isNotFoundError(err(s)))).toBe(false);
  });

  it('quá hạn mức, 5xx, hết giờ, mất kết nối là "đang bận"', () => {
    expect([429, 500, 503].every((s) => isUnavailableError(err(s)))).toBe(true);
    expect(isUnavailableError(err(0, 'CLIENT-NETWORK'))).toBe(true);
    expect(isUnavailableError(err(0, 'CLIENT-TIMEOUT'))).toBe(true);
    expect(isUnavailableError(err(404))).toBe(false);
    expect(isUnavailableError(new Error('lỗi trong code'))).toBe(false);
  });

  it('orNull: 404 → null, lỗi khác ném tiếp', async () => {
    await expect(orNull(Promise.reject(err(404)))).resolves.toBeNull();
    await expect(orNull(Promise.reject(err(429)))).rejects.toMatchObject({ status: 429 });
  });
});
