// Thanh bên Admin Portal (prototype admin/data.jsx NAV) — 18 mục, route + mã quyền theo plan mục 4.4.
// Huy hiệu lấy từ GET /admin/queues (prototype ghi cứng trong NAV) — plan G12.05.
import type { QueueKey } from '@/features/admin-dashboard';
import type { PermissionCode } from '@/shared/auth/permissions';
import type { IconName } from '@/shared/ui';

export type AdminSection =
  | 'overview'
  | 'kyc'
  | 'refunds'
  | 'carrier_claims'
  | 'reviews'
  | 'withdrawals'
  | 'cod'
  | 'commission'
  | 'ledger'
  | 'bank_transactions'
  | 'settlements'
  | 'audit'
  | 'catalog'
  | 'product_moderation'
  | 'users'
  | 'vouchers'
  | 'flash_sale'
  | 'banners'
  | 'notifications'
  | 'rbac'
  | 'account';

export type AdminNavGroupId = 'moderation' | 'finance' | 'marketing' | 'system';

export const NAV_GROUP_ORDER: readonly AdminNavGroupId[] = [
  'moderation',
  'finance',
  'marketing',
  'system',
] as const;

export interface AdminNavItem {
  section: AdminSection;
  /** Đường dẫn trong SPA (basename /admin). */
  to: string;
  icon: IconName;
  /** Nhóm trên thanh bên; không đặt = ghim đầu (Tổng quan). */
  group?: AdminNavGroupId;
  /** Không có = mọi nhân viên (Tài khoản). */
  perm?: PermissionCode;
  badge?: QueueKey;
}

export interface AdminNavGroup {
  id: AdminNavGroupId | null;
  items: AdminNavItem[];
}

export const NAV: AdminNavItem[] = [
  // Ghim đầu
  { section: 'overview', to: '/', icon: 'layout-dashboard', perm: 'VIEW_DASHBOARD' },

  // Kiểm duyệt & Xử lý
  {
    section: 'kyc',
    to: '/kyc',
    icon: 'user-check',
    group: 'moderation',
    perm: 'REVIEW_KYC',
    badge: 'kycPending',
  },
  {
    section: 'product_moderation',
    to: '/product-moderation',
    icon: 'clipboard-check',
    group: 'moderation',
    perm: 'MANAGE_CATALOG',
    badge: 'productsPending',
  },
  {
    section: 'refunds',
    to: '/refunds',
    icon: 'undo-2',
    group: 'moderation',
    perm: 'HANDLE_DISPUTE',
    badge: 'disputesOpen',
  },
  {
    section: 'carrier_claims',
    to: '/carrier-claims',
    icon: 'package',
    group: 'moderation',
    perm: 'HANDLE_DISPUTE',
    badge: 'carrierClaimsPending',
  },
  {
    section: 'reviews',
    to: '/reviews',
    icon: 'star',
    group: 'moderation',
    perm: 'MODERATE_REVIEW',
  },

  // Tài chính
  {
    section: 'withdrawals',
    to: '/withdrawals',
    icon: 'hand-coins',
    group: 'finance',
    perm: 'PROCESS_PAYOUT',
    badge: 'withdrawalsPending',
  },
  {
    section: 'cod',
    to: '/cod-reconciliation',
    icon: 'receipt',
    group: 'finance',
    perm: 'PROCESS_PAYOUT',
    badge: 'codRemittancesWaiting',
  },
  {
    section: 'commission',
    to: '/commission',
    icon: 'percent',
    group: 'finance',
    perm: 'UPDATE_COMMISSION',
  },
  {
    section: 'ledger',
    to: '/ledger',
    icon: 'scale',
    group: 'finance',
    perm: 'VIEW_FINANCE',
  },
  {
    section: 'bank_transactions',
    to: '/bank-transactions',
    icon: 'refresh-cw',
    group: 'finance',
    perm: 'VIEW_FINANCE',
  },
  {
    section: 'settlements',
    to: '/settlements',
    icon: 'circle-check',
    group: 'finance',
    perm: 'VIEW_FINANCE',
  },

  // Danh mục & Marketing
  {
    section: 'catalog',
    to: '/catalog',
    icon: 'boxes',
    group: 'marketing',
    perm: 'MANAGE_CATALOG',
  },
  {
    section: 'vouchers',
    to: '/vouchers',
    icon: 'ticket',
    group: 'marketing',
    perm: 'MANAGE_VOUCHER',
  },
  {
    section: 'flash_sale',
    to: '/flash-sales',
    icon: 'zap',
    group: 'marketing',
    perm: 'MANAGE_VOUCHER',
  },
  {
    section: 'banners',
    to: '/banners',
    icon: 'image',
    group: 'marketing',
    perm: 'MANAGE_VOUCHER',
  },
  {
    section: 'notifications',
    to: '/notifications',
    icon: 'bell',
    group: 'marketing',
    perm: 'MANAGE_PLATFORM_NOTIFICATION',
  },

  // Hệ thống & Tài khoản
  {
    section: 'users',
    to: '/users',
    icon: 'user',
    group: 'system',
    perm: 'MANAGE_USER',
  },
  {
    section: 'rbac',
    to: '/staff',
    icon: 'shield-check',
    group: 'system',
    perm: 'MANAGE_RBAC',
  },
  {
    section: 'audit',
    to: '/audit-logs',
    icon: 'file-text',
    group: 'system',
    perm: 'VIEW_AUDIT_LOG',
  },
  {
    section: 'account',
    to: '/account',
    icon: 'settings',
    group: 'system',
  },
];

/** Đoạn đầu đường dẫn → mục nav (null = không có màn, 404 nội bộ). */
const SEGMENT: Record<string, AdminSection> = Object.fromEntries(
  NAV.map((n) => [n.to.replace(/^\//, ''), n.section]),
);

export function navOf(pathname: string): AdminNavItem | null {
  const seg = pathname.replace(/^\/+/, '').split('/')[0] ?? '';
  const section = SEGMENT[seg];
  return section ? (NAV.find((n) => n.section === section) ?? null) : null;
}

/** Mục được phép: không yêu cầu quyền hoặc có mã quyền (chỉ ẩn / hiện — server mới kiểm, TS 5.4). */
export const allowed = (n: AdminNavItem, perms: readonly PermissionCode[]): boolean =>
  !n.perm || perms.includes(n.perm);

/** Trang mở đầu: mục đầu tiên người dùng có quyền (Tổng quan với Admin). */
export const homeOf = (perms: readonly PermissionCode[]): string =>
  NAV.find((n) => allowed(n, perms))?.to ?? '/account';

/** Gom các mục được phép theo nhóm xử lý của Admin (ẩn nhóm trống). */
export function groupedNav(perms: readonly PermissionCode[]): AdminNavGroup[] {
  const visible = NAV.filter((n) => allowed(n, perms));
  const groups: AdminNavGroup[] = [];
  const pinned = visible.filter((n) => !n.group);
  if (pinned.length > 0) groups.push({ id: null, items: pinned });
  for (const id of NAV_GROUP_ORDER) {
    const items = visible.filter((n) => n.group === id);
    if (items.length > 0) groups.push({ id, items });
  }
  return groups;
}
