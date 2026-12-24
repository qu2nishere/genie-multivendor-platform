/// <reference path="../.astro/types.d.ts" />
/// <reference types="astro/client" />

declare namespace App {
  interface Locals {
    lang: 'vi' | 'en';
    /** Trang khách đang mở, để trang 503 có nút thử lại đúng chỗ. */
    requested?: string;
  }
}

interface ImportMetaEnv {
  readonly PUBLIC_WEB_URL?: string;
  readonly PUBLIC_API_URL?: string;
  readonly PUBLIC_S3_URL?: string;
  readonly INTERNAL_API_URL?: string;
  readonly PUBLIC_USE_MOCK?: string;
  readonly PUBLIC_REAL_API?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}

interface Window {
  __GENIE_ENV__?: Partial<Record<keyof ImportMetaEnv, string>>;
}

// tsc thuần (npm run check) không đọc được .astro; astro check vẫn dùng kiểu thật của từng file.
declare module '*.astro' {
  const Component: (props: Record<string, unknown>) => unknown;
  export default Component;
}
