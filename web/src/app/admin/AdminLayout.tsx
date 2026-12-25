// Khung Admin Portal (prototype AdminShell.jsx) — plan G12.03: thanh bên tối lọc theo quyền,
// huy hiệu hàng chờ (G12.05), chip quyền; thanh trên (tiêu đề, "Staff RBAC", ngôn ngữ, theme, chuông, menu tài khoản
// ảnh + tên — plan B1 2026-11-20, thay thẻ tài khoản ở đáy thanh bên). Màn hẹp: đầu trang một dòng, thanh bên thành ngăn kéo (SideNav).
// Bỏ ô "Xem với vai trò" (PREVIEW_ROLES — D5).
import { useEffect, useState, type ReactNode } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { badgeLabel, useAdminQueues } from '@/features/admin-dashboard';
import type { AdminMe } from '@/features/admin-system';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { Badge, Icon, LangSwitch } from '@/shared/ui';
import { GenieLogo, ThemePicker } from '@/shared/ui/brand';
import {
  shellHeaderClass,
  shellTitleClass,
  SideNav,
  SideNavButton,
  useSideNav,
  type SideNavState,
} from '../SideNav';
import { AdminAccountMenu } from './AdminAccountMenu';
import { AdminBell } from './AdminBell';
import { groupedNav, navOf, type AdminNavGroupId, type AdminNavItem } from './nav';

const navCls =
  'flex flex-none items-center gap-[11px] px-3 h-10 rounded-md border-0 text-left text-[13.5px] no-underline hover:no-underline focus-visible:outline-none focus-visible:shadow-focus';

const COLLAPSED_STORAGE_KEY = 'genie.admin.nav_collapsed';

function readCollapsedGroups(): Partial<Record<AdminNavGroupId, boolean>> {
  try {
    const raw = localStorage.getItem(COLLAPSED_STORAGE_KEY);
    if (!raw) return {};
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === 'object'
      ? (parsed as Partial<Record<AdminNavGroupId, boolean>>)
      : {};
  } catch {
    return {};
  }
}

/** Nhãn chức danh: Admin / Moderator / … (dịch qua admin.perm.title.*). */
function useRoleLabel(me: AdminMe): string {
  const { t } = useT();
  return me.role === 'ADMIN'
    ? t('admin.perm.title.ADMIN')
    : t(`admin.perm.title.${me.staffTitle ?? 'CUSTOM'}`);
}

function Sidebar({
  me,
  active,
  nav,
}: {
  me: AdminMe;
  active: AdminNavItem | null;
  nav: SideNavState;
}) {
  const { t } = useT();
  const queues = useAdminQueues();
  const role = useRoleLabel(me);
  const groups = groupedNav(me.permissions);
  const [collapsed, setCollapsed] = useState<Partial<Record<AdminNavGroupId, boolean>>>(() =>
    readCollapsedGroups(),
  );

  // Tự mở nhóm chứa mục đang truy cập (vd đi từ thông báo hoặc URL trực tiếp)
  useEffect(() => {
    const groupId = active?.group;
    if (!groupId) return;
    setCollapsed((prev) => {
      if (!prev[groupId]) return prev;
      const next = { ...prev, [groupId]: false };
      try {
        localStorage.setItem(COLLAPSED_STORAGE_KEY, JSON.stringify(next));
      } catch {
        // bỏ qua nếu trình duyệt chặn localStorage
      }
      return next;
    });
  }, [active?.group]);

  const toggleGroup = (id: AdminNavGroupId) => {
    setCollapsed((prev) => {
      const next = { ...prev, [id]: !prev[id] };
      try {
        localStorage.setItem(COLLAPSED_STORAGE_KEY, JSON.stringify(next));
      } catch {
        // bỏ qua nếu trình duyệt chặn localStorage
      }
      return next;
    });
  };

  const renderItem = (n: AdminNavItem) => {
    const on = n.section === active?.section;
    const badge = n.badge ? badgeLabel(queues.data?.[n.badge]) : null;
    return (
      <NavLink
        key={n.section}
        to={n.to}
        end={n.to === '/'}
        aria-current={on ? 'page' : undefined}
        className={cn(
          navCls,
          on
            ? 'bg-white/10 text-white font-semibold'
            : 'text-white/[.65] font-medium hover:bg-white/[.06] hover:text-white',
        )}
      >
        <Icon name={n.icon} size={17} className={on ? 'text-accent' : undefined} />
        <span className="flex-1 truncate">{t(`admin.shell.nav.${n.section}`)}</span>
        {badge && (
          <span
            className="bg-accent text-accent-on text-[11px] font-bold min-w-[18px] h-[18px] rounded-[9px] grid place-items-center px-[5px]"
            aria-label={t('admin.shell.badge', { count: badge })}
          >
            {badge}
          </span>
        )}
      </NavLink>
    );
  };

  return (
    <SideNav
      nav={nav}
      label={t('admin.shell.nav_label')}
      className="bg-[var(--side-bg,var(--ink-950))]"
    >
      <div className="px-[18px] pt-4 pb-3.5">
        <Link to="/" aria-label={t('admin.shell.home')} className="inline-flex no-underline">
          <GenieLogo size={34} tone="light" sub={t('admin.shell.title')} />
        </Link>
      </div>
      <div className="mx-3 mb-3 px-3 py-2 rounded-md flex items-center gap-2 bg-[rgba(11,127,171,.14)] border border-solid border-[rgba(11,127,171,.3)]">
        <Icon name="shield-check" size={15} className="text-blue-500" />
        <span className="text-[11px] font-semibold text-white/[.82]">
          {t('admin.shell.role_chip', { role })}
        </span>
      </div>
      <nav
        aria-label={t('admin.shell.nav_label')}
        className="flex-1 min-h-0 px-3 pt-1 pb-4 flex flex-col gap-0.5 overflow-y-auto [scrollbar-width:thin]"
      >
        {groups.map((group, idx) => {
          if (!group.id) {
            return (
              <div key="pinned" className="flex flex-col gap-0.5">
                {group.items.map(renderItem)}
              </div>
            );
          }
          const groupId = group.id;
          const isCollapsed = !!collapsed[groupId];
          const pendingSum = group.items.reduce(
            (sum, item) => sum + (item.badge ? (queues.data?.[item.badge] ?? 0) : 0),
            0,
          );
          const groupBadge = isCollapsed ? badgeLabel(pendingSum) : null;
          return (
            <div
              key={groupId}
              className={cn(
                'flex flex-col gap-0.5',
                idx > 0 && 'mt-2.5 pt-2.5 border-0 border-t border-solid border-white/[.08]',
              )}
            >
              <button
                type="button"
                aria-expanded={!isCollapsed}
                onClick={() => toggleGroup(groupId)}
                className="w-full flex items-center gap-1.5 px-3 py-1 mb-0.5 bg-transparent border-0 rounded cursor-pointer text-left text-[11px] font-semibold uppercase tracking-[0.06em] text-white/45 hover:text-white/75 transition-colors"
              >
                <span className="flex-1 truncate">{t(`admin.shell.nav_groups.${groupId}`)}</span>
                {groupBadge && (
                  <span
                    className="bg-accent text-accent-on text-[10px] font-bold min-w-[16px] h-[16px] rounded-[8px] grid place-items-center px-[4px]"
                    aria-label={t('admin.shell.badge', { count: groupBadge })}
                  >
                    {groupBadge}
                  </span>
                )}
                <Icon
                  name="chevron-down"
                  size={13}
                  className={cn(
                    'text-white/40 transition-transform duration-150',
                    isCollapsed && '-rotate-90',
                  )}
                />
              </button>
              <div className={cn('flex flex-col gap-0.5', isCollapsed && 'hidden')}>
                {group.items.map(renderItem)}
              </div>
            </div>
          );
        })}
      </nav>
      {nav.narrow && (
        <div className="mx-3 py-3 flex items-center gap-2 border-0 border-t border-solid border-white/10">
          <LangSwitch />
          <ThemePicker className="gn-iconbtn !text-white/70" />
        </div>
      )}
    </SideNav>
  );
}

export function AdminLayout({ me, children }: { me: AdminMe; children: ReactNode }) {
  const { t } = useT();
  const { pathname } = useLocation();
  const nav = useSideNav();
  const active = navOf(pathname);
  const roleLabel = useRoleLabel(me);
  const title = active ? t(`admin.shell.nav.${active.section}`) : t('admin.shell.not_found.title');

  useEffect(() => {
    document.title = `${title} · ${t('admin.shell.title')} · Genie`;
    window.scrollTo(0, 0);
  }, [title, pathname, t]);

  return (
    <div className="grid grid-cols-[236px_minmax(0,1fr)] min-h-screen bg-surface-page max-md:grid-cols-1">
      <Sidebar me={me} active={active} nav={nav} />
      <div className="flex flex-col min-w-0">
        <header className={shellHeaderClass}>
          <SideNavButton nav={nav} label={t('admin.shell.open_nav')} />
          <h1 className={shellTitleClass}>{title}</h1>
          {!nav.narrow && (
            <Badge variant="outline" className="ml-1">
              Staff RBAC
            </Badge>
          )}
          <div className="ml-auto flex items-center gap-2 max-md:flex-none max-md:pr-1.5">
            {!nav.narrow && (
              <>
                <LangSwitch />
                <ThemePicker className="gn-iconbtn" />
              </>
            )}
            <AdminBell />
            <AdminAccountMenu me={me} roleLabel={roleLabel} />
          </div>
        </header>
        <main className="flex-1 px-7 pt-6 pb-[60px] min-w-0 max-md:px-3 max-md:pt-3.5 max-md:pb-10">
          {children}
        </main>
      </div>
    </div>
  );
}
