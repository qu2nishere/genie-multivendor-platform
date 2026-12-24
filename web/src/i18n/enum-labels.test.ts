// Mọi giá trị enum mà backend có thể trả ra màn hình phải có nhãn ở vi và en (plan 2026-12-24 đồng bộ, SL06.01).
// Khóa ghép lúc chạy (`orders.status.${o.status}`) nên check-i18n không thấy: thiếu nhãn là người dùng đọc mã thô.
// Thêm giá trị vào enum Java mà quên nhãn thì test đỏ và in đúng khóa còn thiếu. AuditAction, vai trò: audit-labels.test.ts.
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import en from './en.json';
import vi from './vi.json';

interface Rule {
  /** Tệp Java, tính từ `com/genie/`. */
  java: string;
  /** Khóa nhãn; `*` là chỗ đặt giá trị. */
  keys: string[];
  /** Giá trị không bao giờ tới màn đó, kèm lý do. */
  skip?: Record<string, string>;
}

const RULES: Rule[] = [
  {
    java: 'shipping/shipment/domain/CarrierType.java',
    keys: ['orders.carrier.*', 'seller-settings.shipping.carriers.*.name'],
  },
  { java: 'common/domain/PaymentMethod.java', keys: ['orders.pay.*', 'checkout.pay.*.name'] },
  {
    java: 'support/refund/domain/RefundStatus.java',
    keys: ['refunds.status.*.label', 'refunds.status.*.note', 'seller-orders.returns.status.*'],
  },
  { java: 'support/refund/domain/RefundReasonCode.java', keys: ['refunds.reason.*'] },
  {
    java: 'support/refund/domain/RefundRequestType.java',
    keys: ['refunds.type.*', 'seller-orders.returns.type.*'],
  },
  {
    java: 'support/refund/domain/DisputeOutcome.java',
    keys: ['admin-disputes.outcomes.*.label', 'admin-disputes.resolve.done.*'],
  },
  { java: 'support/refund/domain/AtFaultParty.java', keys: ['admin-disputes.fault.*'] },
  {
    java: 'payment/vnpay/domain/PaymentRefundStatus.java',
    keys: ['admin-disputes.gateway.status.*'],
  },
  { java: 'payment/claim/domain/CarrierClaimKind.java', keys: ['admin-disputes.claims.kind.*'] },
  {
    java: 'payment/claim/domain/CarrierClaimStatus.java',
    keys: ['admin-disputes.claims.status.*'],
  },
  {
    java: 'payment/settlement/domain/SettlementKind.java',
    keys: ['admin-finance.settlement.kind.*'],
  },
  {
    java: 'payment/settlement/domain/SettlementStatus.java',
    keys: ['admin-finance.settlement.status.*'],
  },
  {
    java: 'payment/ledger/domain/FinancialEventType.java',
    keys: ['admin-finance.ledger.events.*'],
  },
  { java: 'payment/ledger/domain/LedgerAccount.java', keys: ['admin-finance.ledger.accounts.*'] },
  { java: 'payment/sepay/domain/TransferType.java', keys: ['admin-finance.bank.types.*'] },
  {
    java: 'catalog/product/domain/ProductCondition.java',
    keys: ['seller-products.basic.conditions.*', 'admin-moderation.product.condition.*'],
  },
  { java: 'catalog/product/domain/ShippingPayer.java', keys: ['admin-moderation.product.payer.*'] },
  {
    java: 'catalog/proposal/domain/CategoryProposalStatus.java',
    keys: ['seller-products.catalog.state.*'],
  },
  { java: 'catalog/attribute/domain/AttributeDataType.java', keys: ['admin-catalog.attr.types.*'] },
  {
    java: 'catalog/moderation/application/AiCheck.java',
    keys: ['admin-moderation.product.ai_check.*'],
  },
  {
    java: 'catalog/moderation/domain/ModerationDecision.java',
    keys: ['admin-moderation.product.ai_suggest.*'],
  },
  {
    java: 'vendor/shop/domain/BusinessType.java',
    keys: ['admin-kyc.business.*', 'seller-onboarding.landing.types.*'],
  },
  { java: 'vendor/kyc/domain/KycRejectReason.java', keys: ['admin-kyc.reasons.*'] },
  { java: 'vendor/kyc/domain/KycOverallResult.java', keys: ['admin-kyc.ai.*'] },
  {
    java: 'vendor/kyc/domain/KycDocumentType.java',
    keys: ['admin-kyc.docs.*', 'seller-onboarding.kyc.docs.*'],
  },
  {
    java: 'promotion/voucher/domain/VoucherStatus.java',
    keys: ['admin-marketing.vouchers.status.*', 'seller-promotions.status.*'],
  },
  {
    java: 'promotion/flashsale/domain/FlashSaleStatus.java',
    keys: ['admin-marketing.flash.status.*'],
  },
  {
    java: 'promotion/flashsale/domain/FlashSaleItemStatus.java',
    keys: ['admin-marketing.flash.item_status.*', 'seller-promotions.flash.status.*'],
  },
  {
    java: 'admin/banner/domain/BannerPosition.java',
    keys: ['admin-marketing.banner.positions.*.label'],
  },
  { java: 'admin/banner/domain/BannerState.java', keys: ['admin-marketing.banner.state.*'] },
  { java: 'admin/rbac/domain/StaffPermissionEnum.java', keys: ['admin.perm.*'] },
  { java: 'admin/staff/domain/StaffTitle.java', keys: ['admin.perm.title.*'] },
  { java: 'auth/profile/domain/Gender.java', keys: ['account.profile.genders.*'] },
  { java: 'auth/address/domain/AddressLabel.java', keys: ['account.address.label.*'] },
  { java: 'common/audit/AuditCategory.java', keys: ['admin-system.audit.cats.*'] },
  {
    java: 'notification/platform/domain/PlatformNotificationTarget.java',
    keys: ['admin-marketing.notif.targets.*'],
  },
  {
    java: 'social/review/domain/ReviewReportReason.java',
    keys: ['reviews.report.reasons.*', 'admin-moderation.reviews.reasons.*'],
  },
  { java: 'order/order/domain/OrderStatus.java', keys: ['orders.status.*'] },
  { java: 'order/order/domain/CancelledBy.java', keys: ['seller-orders.cancelled.*'] },
  {
    java: 'order/order/domain/CancelledBy.java',
    keys: ['orders.cancelled_note.*'],
    skip: { SYSTEM: 'máy hủy thì câu theo lý do: HANDOVER_TIMEOUT, PAYMENT_TIMEOUT' },
  },
  {
    java: 'shipping/shipment/domain/ShipmentTrackingStatus.java',
    keys: ['seller-orders.shipment.*'],
  },
  {
    java: 'payment/vnpay/domain/PaymentRefundPurpose.java',
    keys: ['admin-disputes.payment_refunds.purpose.*', 'refunds.payment_refunds.*'],
    skip: {
      REFUND_REQUEST: 'lệnh của yêu cầu trả hàng nằm trong chi tiết yêu cầu, danh sách này lọc bỏ',
    },
  },
  {
    java: 'auth/profile/domain/AccountStatus.java',
    keys: ['admin-system.users.status.*'],
    skip: {
      UNVERIFIED: 'UserAdminService quy về ACTIVE hoặc bỏ khỏi danh sách',
      ANONYMIZED: 'UserAdminService quy về ACTIVE hoặc bỏ khỏi danh sách',
      DELETED: 'UserAdminService quy về ACTIVE hoặc bỏ khỏi danh sách',
    },
  },
  {
    java: 'order/cart/application/PurchaseRules.java',
    keys: ['cart.line.unavailable.*'],
    skip: {
      OWN_PRODUCT: 'PurchaseRules đổi thành PRODUCT_UNAVAILABLE trước khi trả',
      CART_FULL: 'PurchaseRules đổi thành PRODUCT_UNAVAILABLE trước khi trả',
    },
  },
  {
    java: 'catalog/product/domain/ProductStatus.java',
    keys: ['seller-products.list.status.*'],
    skip: { FLAGGED: 'shop thấy như PENDING_APPROVAL', DELETED: 'đã xóa thì không liệt kê' },
  },
  {
    java: 'catalog/product/domain/ProductStatus.java',
    keys: ['admin-catalog.products.status.*'],
    skip: {
      FLAGGED: 'gộp vào PENDING_APPROVAL',
      DRAFT: 'câu truy vấn bỏ qua',
      DELETED: 'câu truy vấn bỏ qua',
    },
  },
  { java: 'vendor/shop/domain/KycStatus.java', keys: ['admin-finance.withdrawals.kyc.*'] },
  {
    java: 'vendor/shop/domain/KycStatus.java',
    keys: ['admin-kyc.status.*'],
    skip: {
      NOT_SUBMITTED: 'chưa nộp thì không có trong hàng chờ',
      AI_PROCESSING: 'statusKey gộp vào PENDING',
      MANUAL_REVIEW: 'statusKey gộp vào PENDING',
    },
  },
  {
    java: 'promotion/stacking/application/IneligibleReason.java',
    keys: ['checkout.voucher.reason.*'],
  },
  { java: 'promotion/voucher/domain/DiscountType.java', keys: ['admin-marketing.vouchers.kind.*'] },
  {
    java: 'common/domain/UserRole.java',
    keys: ['admin-system.users.roles.*'],
    skip: {
      STAFF: 'nhân viên nằm ở màn Nhân viên, không ở màn Người dùng',
      ADMIN: 'nhân viên nằm ở màn Nhân viên, không ở màn Người dùng',
    },
  },
  { java: 'order/order/application/CustomerCancelReason.java', keys: ['orders.cancel.reasons.*'] },
  {
    java: 'order/order/application/OrderLifecycleService.java',
    keys: ['seller-orders.reject.reasons.*'],
    skip: {
      CANNOT_DELIVER_AREA: 'web gọi là UNSERVICEABLE_AREA (seller-orders/domain/order.rules.ts)',
    },
  },
];

/** Danh sách mã mà câu truy vấn tự đặt (không phải enum): hằng `<tên> = Set.of(…)` hoặc `List.of(…)`. */
const LISTS = [
  {
    java: 'payment/wallet/application/SellerWalletQuery.java',
    name: 'TYPES',
    key: 'seller-wallet.type.*',
  },
  {
    java: 'vendor/analytics/application/SellerReportQueries.java',
    name: 'SOURCES',
    key: 'seller-analytics.sources.*',
  },
];

const java = (path: string) =>
  readFileSync(resolve(process.cwd(), '../server-spring/src/main/java/com/genie', path), 'utf8');

/** Giá trị của enum Java: phần trước dấu `;` (hoặc `}`), bỏ chú thích và tham số trong ngoặc. */
function enumCodes(path: string): string[] {
  const body = java(path)
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/\/\/.*$/gm, '')
    .replace(/"[^"]*"/g, '');
  const values = body
    .slice(body.indexOf('{', body.search(/\benum\s+\w+/)) + 1)
    .replace(/\((?:[^()]|\([^()]*\))*\)/g, '');
  return values.slice(0, values.search(/[;}]/)).match(/\b[A-Z][A-Z_0-9]+\b/g) ?? [];
}

function label(dict: unknown, key: string): unknown {
  return key
    .split('.')
    .reduce<unknown>((o, k) => (o as Record<string, unknown> | undefined)?.[k], dict);
}

const missing = (key: string, codes: string[]) =>
  codes
    .map((c) => key.replace('*', c))
    .flatMap((k) => [
      ...(typeof label(vi, k) === 'string' ? [] : [`vi ${k}`]),
      ...(typeof label(en, k) === 'string' ? [] : [`en ${k}`]),
    ]);

describe('nhãn của enum backend', () => {
  it.each(RULES)('$java', ({ java: path, keys, skip = {} }) => {
    const codes = enumCodes(path);
    expect(codes.length, 'không đọc được giá trị nào của enum').toBeGreaterThan(1);
    // Ngoại lệ đã bị xóa khỏi enum thì bỏ luôn ở đây
    expect(Object.keys(skip).filter((c) => !codes.includes(c))).toEqual([]);
    const shown = codes.filter((c) => !(c in skip));
    expect(keys.flatMap((k) => missing(k, shown))).toEqual([]);
  });

  it.each(LISTS)('$java $name', ({ java: path, name, key }) => {
    const list = new RegExp(`${name} = (?:Set|List)\\.of\\(([^)]*)\\)`).exec(java(path))?.[1] ?? '';
    const codes = [...list.matchAll(/"(\w+)"/g)].map((m) => m[1]!);
    expect(codes.length, 'không đọc được danh sách').toBeGreaterThan(1);
    expect(missing(key, codes)).toEqual([]);
  });
});
