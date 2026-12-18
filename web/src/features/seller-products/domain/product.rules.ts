// Quy tắc đăng bán (API_SPEC 10.5; prototype Products.jsx): ma trận phân loại, giới hạn, thông số bắt buộc,
// giấy tờ theo ngành, cảnh báo giá 0, cần kiểm duyệt lại khi sửa sản phẩm đang bán.
import type {
  ListingRules,
  OptionGroup,
  ProductForm,
  ProductStatus,
  SpecRow,
  VariantRow,
} from './product.types';

export const MAX_IMAGES = 8;
export const MAX_GROUPS = 2;
export const MAX_VARIANTS = 50;
export const MAX_DOCS = 4;
/** Giá trị một dòng thông số (được xuống dòng) — khớp backend `ProductWriteService.MAX_SPEC_VALUE`. */
export const SPEC_VALUE_MAX = 1000;
export const DESC_MAX = 10_000;
export const PRE_ORDER_MIN = 7;
export const PRE_ORDER_MAX = 30;

/** Tên nhóm phân loại gợi ý (prototype GROUP_NAMES) — shop vẫn tự đặt tên được. */
export const GROUP_NAMES = [
  'Màu sắc',
  'Kích thước',
  'Chất liệu',
  'Kiểu dáng',
  'Phiên bản',
  'Dung lượng',
  'Hương vị',
  'Số lượng',
  'Loại',
  'Combo',
];

export const variantKey = (options: string[]): string => options.join('|');

/**
 * "Áp dụng hàng loạt" có lọc theo giá trị: `match[k]` = giá trị của nhóm k cần khớp (null = mọi giá trị).
 * Vd giá theo Dung lượng, màu nào cũng như nhau: match = ['128 GB', null] → đặt giá cho mọi màu của 128 GB.
 * Ô để trống (null) trong `patch` thì giữ nguyên. Trả thêm số phân loại đã đổi.
 */
export function applyBulk(
  variants: VariantRow[],
  match: (string | null)[],
  patch: { price: number | null; stock: number | null },
): { variants: VariantRow[]; count: number } {
  let count = 0;
  const next = variants.map((v) => {
    const hit = match.every((m, k) => m === null || v.options[k] === m);
    if (!hit) return v;
    count++;
    return { ...v, price: patch.price ?? v.price, stock: patch.stock ?? v.stock };
  });
  return { variants: next, count };
}

/** Mọi tổ hợp giá trị của các nhóm có giá trị (thứ tự nhóm → thứ tự giá trị). */
export function combos(groups: OptionGroup[]): string[][] {
  const active = groups.filter((g) => g.values.length > 0);
  if (active.length === 0) return [[]];
  return active.reduce<string[][]>(
    (acc, g) => acc.flatMap((c) => g.values.map((v) => [...c, v.value])),
    [[]],
  );
}

/** Dựng lại bảng biến thể theo nhóm, giữ giá / tồn / SKU / id của tổ hợp đã có. */
export function syncVariants(groups: OptionGroup[], current: VariantRow[]): VariantRow[] {
  const byKey = new Map(current.map((v) => [variantKey(v.options), v]));
  const single = current.length === 1 && current[0].options.length === 0 ? current[0] : null;
  return combos(groups).map((options) => {
    const hit = byKey.get(variantKey(options));
    if (hit) return hit;
    // Từ "không phân loại" sang có phân loại: mang giá / tồn đơn lẻ sang các dòng mới
    return {
      id: null,
      options,
      sku: null,
      price: single?.price ?? null,
      stock: single?.stock ?? null,
    };
  });
}

/** SKU hiển thị khi server chưa sinh (prototype: SKU·ĐE·BL). */
export const skuPreview = (options: string[]): string =>
  options.length ? `SKU·${options.map((v) => v.slice(0, 2).toUpperCase()).join('·')}` : 'SKU';

/** Số biến thể có giá 0 / trống VÀ tồn 0 / trống — hỏi lại trước khi gửi (cảnh báo phía client). */
export const zeroVariants = (variants: VariantRow[]): number =>
  variants.filter((v) => !v.price && !v.stock).length;

export const invalidPrice = (v: VariantRow): boolean => v.price !== null && v.price <= 0;

/** Thông số bắt buộc của ngành còn thiếu giá trị. */
export function missingSpecs(specs: SpecRow[], rules: ListingRules | null | undefined): string[] {
  if (!rules) return [];
  return rules.attributes
    .filter((a) => a.required)
    .map((a) => a.name)
    .filter((n) => !specs.some((s) => s.name.trim() === n && s.value.trim()));
}

/** Gợi ý thông số chưa có trong bảng. */
export const suggestedSpecs = (
  specs: SpecRow[],
  rules: ListingRules | null | undefined,
): string[] =>
  (rules?.attributes ?? [])
    .map((a) => a.name)
    .filter((n) => !specs.some((s) => s.name.trim() === n));

const SPEC_HEADER_NAMES = new Set(['tên thông số', 'thông số', 'thuộc tính', 'name', 'attribute']);
const SPEC_HEADER_VALUES = new Set(['giá trị', 'nội dung', 'chi tiết', 'value', 'detail']);

const cleanSpecName = (s: string) =>
  s
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/[:：]+$/, '')
    .trim();

const cleanSpecValue = (s: string) =>
  s
    .replace(/\r\n?/g, '\n')
    .split('\n')
    .map((line) => line.replace(/[ \t]+/g, ' ').trim())
    .filter(Boolean)
    .join('\n')
    .slice(0, SPEC_VALUE_MAX);

const isHeaderRow = (r: SpecRow) =>
  SPEC_HEADER_NAMES.has(r.name.toLowerCase()) && SPEC_HEADER_VALUES.has(r.value.toLowerCase());

/** Trích text giữ xuống dòng từ một ô HTML (`<br>`, `<p>`, `<li>`, `<div>`). */
function cellText(el: Element): string {
  const clone = el.cloneNode(true) as Element;
  clone.querySelectorAll('br').forEach((br) => br.replaceWith('\n'));
  clone.querySelectorAll('p, li, div').forEach((blk) => blk.append('\n'));
  return clone.textContent ?? '';
}

const stripHtmlCell = (s: string) =>
  s
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(p|li|div)\s*>/gi, '\n')
    .replace(/<[^>]*>/g, '')
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'");

function parseHtmlSpecs(html: string): SpecRow[] {
  if (!html) return [];
  const rows: SpecRow[] = [];

  if (typeof DOMParser !== 'undefined') {
    const doc = new DOMParser().parseFromString(html, 'text/html');
    for (const tr of Array.from(doc.querySelectorAll('tr'))) {
      const cells = Array.from(tr.children).filter((c) => c.tagName === 'TD' || c.tagName === 'TH');
      if (cells.length < 2) continue;
      const name = cleanSpecName(cellText(cells[0]));
      const value = cleanSpecValue(
        cells
          .slice(1)
          .map(cellText)
          .filter((s) => s.trim())
          .join(' '),
      );
      if (name && value) rows.push({ name, value });
    }
    if (rows.length === 0) {
      for (const dl of Array.from(doc.querySelectorAll('dl'))) {
        let currentName = '';
        for (const child of Array.from(dl.children)) {
          if (child.tagName === 'DT') {
            currentName = cleanSpecName(cellText(child));
          } else if (child.tagName === 'DD' && currentName) {
            const value = cleanSpecValue(cellText(child));
            if (value) rows.push({ name: currentName, value });
            currentName = '';
          }
        }
      }
    }
  } else {
    for (const tr of html.matchAll(/<tr\b[^>]*>([\s\S]*?)<\/tr>/gi)) {
      const cells = Array.from(tr[1].matchAll(/<t[dh]\b[^>]*>([\s\S]*?)<\/t[dh]>/gi), (m) =>
        stripHtmlCell(m[1]),
      );
      if (cells.length < 2) continue;
      const name = cleanSpecName(cells[0]);
      const value = cleanSpecValue(
        cells
          .slice(1)
          .filter((s) => s.trim())
          .join(' '),
      );
      if (name && value) rows.push({ name, value });
    }
    if (rows.length === 0) {
      for (const pair of html.matchAll(
        /<dt\b[^>]*>([\s\S]*?)<\/dt>\s*<dd\b[^>]*>([\s\S]*?)<\/dd>/gi,
      )) {
        const name = cleanSpecName(stripHtmlCell(pair[1]));
        const value = cleanSpecValue(stripHtmlCell(pair[2]));
        if (name && value) rows.push({ name, value });
      }
    }
  }

  return rows.length > 0 && isHeaderRow(rows[0]) ? rows.slice(1) : rows;
}

/** Tách TSV có hỗ trợ ô bọc ngoặc kép nhiều dòng (định dạng Excel / Google Sheets). */
function parseTsvMatrix(text: string): string[][] {
  const rows: string[][] = [];
  let row: string[] = [];
  let cell = '';
  let inQuotes = false;
  const s = text.replace(/\r\n?/g, '\n');

  for (let i = 0; i < s.length; i++) {
    const ch = s[i];
    if (inQuotes) {
      if (ch === '"' && s[i + 1] === '"') {
        cell += '"';
        i++;
      } else if (ch === '"') {
        inQuotes = false;
      } else {
        cell += ch;
      }
    } else if (ch === '"' && cell.length === 0) {
      inQuotes = true;
    } else if (ch === '\t') {
      row.push(cell);
      cell = '';
    } else if (ch === '\n') {
      row.push(cell);
      rows.push(row);
      row = [];
      cell = '';
    } else {
      cell += ch;
    }
  }
  row.push(cell);
  rows.push(row);
  return rows;
}

/**
 * Tách dữ liệu bảng 2 cột khi người bán sao chép từ Excel / Google Sheets / trang web rồi dán vào bảng Thông số:
 * 1) Bảng HTML (`<table>`, `<dl>`) · 2) Văn bản tách Tab (`\t`) · 3) Nhiều dòng dạng `Tên: Giá trị`.
 * Trả mảng rỗng nếu chỉ là chuỗi đơn bình thường (để trình duyệt dán vào 1 ô như cũ).
 */
export function parseSpecPaste(plain: string, html?: string): SpecRow[] {
  const fromHtml = html ? parseHtmlSpecs(html) : [];
  if (fromHtml.length > 0) return fromHtml;

  const raw = (plain ?? '').trim();
  if (!raw) return [];

  if (raw.includes('\t')) {
    const rows = parseTsvMatrix(raw)
      .filter((cols) => cols.length >= 2)
      .map((cols) => ({
        name: cleanSpecName(cols[0]),
        value: cleanSpecValue(
          cols
            .slice(1)
            .filter((c) => c.trim())
            .join(' '),
        ),
      }))
      .filter((r) => r.name && r.value);
    return rows.length > 0 && isHeaderRow(rows[0]) ? rows.slice(1) : rows;
  }

  const lines = raw
    .replace(/\r\n?/g, '\n')
    .split('\n')
    .map((l) => l.trim())
    .filter(Boolean);
  if (lines.length < 2) return [];

  const kv: SpecRow[] = [];
  for (const line of lines) {
    const m = /^([^:\n]{1,100}):\s+(.+)$/.exec(line);
    if (!m || /^https?$/i.test(m[1].trim())) continue;
    const name = cleanSpecName(m[1]);
    const value = cleanSpecValue(m[2]);
    if (name && value) kv.push({ name, value });
  }
  return kv.length >= 2 ? kv : [];
}

/** Độ dài chữ của mô tả HTML (bỏ thẻ, gộp thực thể) — giới hạn 10.000 ký tự. */
export function textLength(html: string): number {
  return html
    .replace(/<(br|\/p|\/li|\/h[1-6])\s*\/?>/gi, '\n')
    .replace(/<[^>]*>/g, '')
    .replace(/&nbsp;/g, ' ')
    .replace(/&[a-z#0-9]+;/gi, 'x')
    .trim().length;
}

export type PublishIssue =
  | 'images'
  | 'name'
  | 'category'
  | 'documents'
  | 'specs'
  | 'price'
  | 'variants_limit'
  | 'description'
  | 'weight'
  | 'pre_order';

/** Kiểm đủ điều kiện "Đăng bán / Gửi duyệt" (10.5 `submit = true`). Lưu nháp không kiểm. */
export function publishIssues(
  f: ProductForm,
  rules: ListingRules | null | undefined,
): PublishIssue[] {
  const out: PublishIssue[] = [];
  if (f.images.length === 0 || f.images.length > MAX_IMAGES) out.push('images');
  if (f.name.trim().length < 5) out.push('name');
  // Ô chọn chỉ ghi ngành lá (2 cấp thật / 3 cấp mock) → có đường dẫn là đủ
  if (f.categoryPath.length === 0) out.push('category');
  if (rules?.requiresDocuments && f.documents.length === 0) out.push('documents');
  if (missingSpecs(f.specs, rules).length) out.push('specs');
  if (f.variants.length > MAX_VARIANTS) out.push('variants_limit');
  if (f.variants.some((v) => v.price === null || v.price <= 0 || (v.stock !== null && v.stock < 0)))
    out.push('price');
  if (textLength(f.descriptionHtml) > DESC_MAX) out.push('description');
  if (!f.weightGrams || f.weightGrams <= 0) out.push('weight');
  if (
    f.isPreOrder &&
    (f.preOrderDays === null || f.preOrderDays < PRE_ORDER_MIN || f.preOrderDays > PRE_ORDER_MAX)
  )
    out.push('pre_order');
  return out;
}

/**
 * Sửa sản phẩm đang bán mà đổi tên / ảnh / mô tả / danh mục / thương hiệu / giấy tờ → phải duyệt lại;
 * chỉ đổi giá, tồn → giữ trạng thái (10.5).
 */
export function requiresReview(
  status: ProductStatus,
  before: ProductForm,
  after: ProductForm,
): boolean {
  if (status !== 'PUBLISHED') return false;
  const keys = (x: { objectKey: string }[]) => x.map((m) => m.objectKey).join(',');
  return (
    before.name.trim() !== after.name.trim() ||
    keys(before.images) !== keys(after.images) ||
    before.descriptionHtml !== after.descriptionHtml ||
    before.categoryPath.at(-1)?.id !== after.categoryPath.at(-1)?.id ||
    (before.brand?.name ?? '') !== (after.brand?.name ?? '') ||
    keys(before.documents) !== keys(after.documents)
  );
}

/** Chỉ xem khi đang chờ duyệt (10.5). */
export const isReadOnly = (s: ProductStatus | undefined): boolean => s === 'PENDING_APPROVAL';

export const STATUS_BADGE: Record<
  ProductStatus,
  {
    variant: 'success' | 'warning' | 'danger' | 'neutral';
    icon: 'circle-check' | 'clock' | 'triangle-alert' | 'eye-off' | 'file-text';
  }
> = {
  PUBLISHED: { variant: 'success', icon: 'circle-check' },
  PENDING_APPROVAL: { variant: 'warning', icon: 'clock' },
  REJECTED: { variant: 'danger', icon: 'triangle-alert' },
  HIDDEN: { variant: 'neutral', icon: 'eye-off' },
  DRAFT: { variant: 'neutral', icon: 'file-text' },
};

/** Form trống cho "Thêm sản phẩm". */
export const emptyForm = (): ProductForm => ({
  images: [],
  video: null,
  documents: [],
  name: '',
  categoryPath: [],
  brand: null,
  condition: 'NEW',
  origin: '',
  specs: [],
  descriptionHtml: '',
  groups: [],
  variantImageGroup: null,
  variants: [{ id: null, options: [], sku: null, price: null, stock: null }],
  weightGrams: null,
  dims: { length: null, width: null, height: null },
  shippingPayer: 'BUYER',
  isPreOrder: false,
  preOrderDays: null,
});
