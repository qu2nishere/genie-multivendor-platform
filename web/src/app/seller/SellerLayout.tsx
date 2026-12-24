// Khung Seller Center (prototype VendorShell.jsx) — plan G11.03: thanh bên tối 11 mục (huy hiệu đơn chờ
// xác nhận / chat chưa đọc, mục bị khóa khi chưa KYC), chip shop + trạng thái KYC, thanh trên (tiêu đề,
// tìm nhanh, ngôn ngữ, theme, chuông, trợ giúp, tài khoản). Màn hẹp: đầu trang còn một dòng, thanh bên thành ngăn kéo
// chứa cả tìm nhanh, ngôn ngữ, theme, trợ giúp (SideNav — plan 2026-12-23 U06.05). Bỏ bảng "Mô phỏng KYC" (D5).
import { useEffect, type ReactNode } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import { useSellerOrders } from '@/features/seller-orders';
import { isMocked } from '@/shared/config/env';
import { signOut } from '@/features/auth';
import { useSellerChatBadgeSync } from '@/features/chat';
import {
  kycGroup,
  navBadge,
  sectionAllowed,
  type KycGroup,
  type SellerContext,
  type SellerSection,
} from '@/features/seller-settings';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { Icon, LangSwitch, toast, type IconName } from '@/shared/ui';
import { GenieLogo, ThemePicker } from '@/shared/ui/brand';
import {
  shellHeaderClass,
  shellTitleClass,
  SideNav,
  SideNavButton,
  useSideNav,
  type SideNavState,
} from '../SideNav';
import { AccountMenu, NotifBell, SellerSearch } from './HeaderParts';
import { KycGate } from './KycGate';
import { NAV, sectionOf } from './nav';

const KYC_CHIP: Record<KycGroup, { icon: IconName; cls: string }> = {
  VERIFIED: { icon: 'badge-check', cls: 'text-mint-100' },
  WAITING: { icon: 'clock', cls: 'text-gold-400' },
  NOT_SUBMITTED: { icon: 'clock', cls: 'text-gold-400' },
  REJECTED: { icon: 'triangle-alert', cls: 'text-flash-100' },
  SUPPLEMENT: { icon: 'triangle-alert', cls: 'text-flash-100' },
};

const navCls =
  'flex flex-none items-center gap-[11px] px-3 h-11 rounded-md border-0 text-left text-sm no-underline hover:no-underline focus-visible:outline-none focus-visible:shadow-focus';

function HelpLink({ className }: { className: string }) {
  const { t } = useT();
  return (
    <a href="/policies/help-center" className={className} aria-label={t('seller.shell.help')}>
      <Icon name="circle-help" size={20} />
    </a>
  );
}

function Sidebar({
  ctx,
  active,
  nav,
}: {
  ctx: SellerContext;
  active: SellerSection | null;
  nav: SideNavState;
}) {
  const { t } = useT();
  const g = kycGroup(ctx.kycStatus);
  const chip = KYC_CHIP[g];
  const newOrders = useSellerOrders(
    { tab: 'NEW', size: 1 },
    g === 'VERIFIED' && !isMocked('seller-orders'),
  );
  return (
    <SideNav
      nav={nav}
      label={t('seller.shell.nav_label')}
      className="bg-[var(--side-bg,var(--ink-900))]"
    >
      <div className="px-[18px] pt-4 pb-3.5">
        <a href="/seller" aria-label={t('seller.shell.home')} className="inline-flex no-underline">
          <GenieLogo size={34} tone="light" sub={t('seller.shell.title')} />
        </a>
      </div>
      <div className="mx-3 mb-3 px-3 py-2.5 bg-white/[.06] rounded-md flex items-center gap-2.5">
        <div className="w-[34px] h-[34px] rounded-sm bg-primary text-white grid place-items-center font-extrabold text-[15px] flex-none">
          {ctx.shop.name.trim().charAt(0).toUpperCase()}
        </div>
        <div className="min-w-0">
          <div className="font-semibold text-[13px] text-white truncate">{ctx.shop.name}</div>
          <div className={cn('inline-flex items-center gap-1 text-[11px]', chip.cls)}>
            <Icon name={chip.icon} size={12} />
            {t(`seller.shell.kyc.${g}`)}
          </div>
        </div>
      </div>
      {nav.narrow && (
        <div className="mx-3 mb-2">
          <SellerSearch />
        </div>
      )}
      <nav
        aria-label={t('seller.shell.nav_label')}
        className="flex-1 min-h-0 px-3 py-1 flex flex-col gap-0.5 overflow-y-auto [scrollbar-width:thin]"
      >
        {NAV.map((n) => {
          const on = n.section === active;
          const ok = sectionAllowed(n.section, ctx.kycStatus);
          const badge =
            n.section === 'orders' && !isMocked('seller-orders')
              ? (newOrders.data?.counts.NEW ?? 0)
              : navBadge(n.section, ctx);
          const label = t(`seller.shell.nav.${n.section}`);
          if (!ok)
            return (
              <button
                key={n.section}
                type="button"
                aria-disabled="true"
                onClick={() => toast.info(t('seller.shell.locked_toast'))}
                className={cn(
                  navCls,
                  'bg-transparent cursor-not-allowed text-white/30 font-medium',
                )}
              >
                <Icon name={n.icon} size={19} />
                <span className="flex-1 whitespace-nowrap">{label}</span>
                <Icon name="lock" size={14} className="opacity-70" />
              </button>
            );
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
                  : 'text-white/[.66] font-medium hover:bg-white/[.06] hover:text-white',
              )}
            >
              <Icon name={n.icon} size={19} className={on ? 'text-accent' : undefined} />
              <span className="flex-1 whitespace-nowrap">{label}</span>
              {badge > 0 && (
                <span
                  className="bg-accent text-accent-on text-[11px] font-bold min-w-[18px] h-[18px] rounded-[9px] grid place-items-center px-[5px]"
                  aria-label={t('seller.shell.badge', { count: badge })}
                >
                  {badge}
                </span>
              )}
            </NavLink>
          );
        })}
      </nav>
      {nav.narrow && (
        <div className="mx-3 pt-3 flex items-center gap-2 border-0 border-t border-solid border-white/10">
          <LangSwitch />
          <ThemePicker className="gn-iconbtn !text-white/70" />
          <HelpLink className="gn-iconbtn !text-white/70" />
        </div>
      )}
      <div className="p-3">
        <button
          type="button"
          onClick={() => void signOut()}
          className={cn(
            navCls,
            'w-full bg-transparent cursor-pointer text-white/50 font-medium hover:text-white',
          )}
        >
          <Icon name="log-out" size={19} />
          {t('seller.shell.sign_out')}
        </button>
      </div>
    </SideNav>
  );
}

export function SellerLayout({ ctx, children }: { ctx: SellerContext; children: ReactNode }) {
  useSellerChatBadgeSync(); // badge nav Chat đổi ngay khi có tin mới (plan 2026-11-26 chat M06.04)
  const { t } = useT();
  const { pathname } = useLocation();
  const nav = useSideNav();
  const section = sectionOf(pathname);
  const title = section ? t(`seller.shell.nav.${section}`) : t('seller.shell.not_found.title');
  const locked = section !== null && !sectionAllowed(section, ctx.kycStatus);

  useEffect(() => {
    document.title = `${title} · ${t('seller.shell.title')} · Genie`;
    window.scrollTo(0, 0);
  }, [title, pathname, t]);

  return (
    <div className="grid grid-cols-[232px_minmax(0,1fr)] min-h-screen bg-surface-page max-md:grid-cols-1">
      <Sidebar ctx={ctx} active={section} nav={nav} />
      <div className="flex flex-col min-w-0">
        <header className={shellHeaderClass}>
          <SideNavButton nav={nav} label={t('seller.shell.open_nav')} />
          <h1 className={shellTitleClass}>{title}</h1>
          <div className="ml-auto flex items-center gap-2 max-md:flex-none max-md:pr-1.5">
            {!nav.narrow && (
              <>
                <SellerSearch />
                <LangSwitch />
                <ThemePicker className="gn-iconbtn" />
              </>
            )}
            <NotifBell />
            {!nav.narrow && (
              <>
                <HelpLink className="gn-iconbtn" />
                <div className="w-px h-7 bg-line mx-1" aria-hidden="true" />
              </>
            )}
            <AccountMenu shopName={ctx.shop.name} />
          </div>
        </header>
        <main className="flex-1 px-7 pt-6 pb-[60px] min-w-0 max-md:px-3 max-md:pt-3.5 max-md:pb-10">
          {locked ? <KycGate status={ctx.kycStatus} /> : children}
        </main>
      </div>
    </div>
  );
}
