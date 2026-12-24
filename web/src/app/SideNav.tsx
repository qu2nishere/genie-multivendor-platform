// Thanh bên của Seller Center và Admin Console (plan 2026-12-23 U06.05): màn rộng đứng cố định bên trái; màn hẹp thành ngăn
// kéo mở bằng nút ở đầu trang, để nội dung không bị menu chiếm nửa màn hình.
import { useEffect, useRef, useState, type ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import { useEscapeLayer } from '@/shared/hooks/useEscapeLayer';
import { useFocusTrap } from '@/shared/hooks/useFocusTrap';
import { MQ, useMediaQuery } from '@/shared/hooks/useMediaQuery';
import { useScrollLock } from '@/shared/hooks/useScrollLock';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { Icon } from '@/shared/ui';

const NAV_ID = 'side-nav';

export interface SideNavState {
  /** Màn hẹp (≤ 768 px): thanh bên là ngăn kéo. */
  narrow: boolean;
  open: boolean;
  setOpen: (open: boolean) => void;
}

/** Trạng thái ngăn kéo; đổi trang thì tự đóng. */
export function useSideNav(): SideNavState {
  const narrow = useMediaQuery(MQ.narrow);
  const [open, setOpen] = useState(false);
  const { key } = useLocation();
  useEffect(() => setOpen(false), [key, narrow]);
  return { narrow, open: narrow && open, setOpen };
}

export function SideNav({
  nav: { narrow, open, setOpen },
  label,
  className,
  children,
}: {
  nav: SideNavState;
  label: string;
  className?: string;
  children: ReactNode;
}) {
  const { t } = useT();
  const ref = useRef<HTMLElement>(null);
  useScrollLock(open);
  useFocusTrap(ref, open);
  useEscapeLayer(open, ref, () => setOpen(false));
  return (
    <>
      {open && (
        <div
          aria-hidden="true"
          className="fixed inset-0 z-overlay bg-black/50"
          onClick={() => setOpen(false)}
        />
      )}
      <aside
        ref={ref}
        id={NAV_ID}
        {...(open ? { role: 'dialog', 'aria-modal': true, 'aria-label': label } : {})}
        className={cn(
          'flex flex-col h-screen',
          narrow
            ? 'fixed inset-y-0 left-0 z-modal w-[288px] max-w-[86vw] shadow-xl transition-[transform,visibility] duration-200'
            : 'sticky top-0',
          narrow && !open && 'invisible -translate-x-full',
          className,
        )}
      >
        {narrow && (
          <button
            type="button"
            data-skip-autofocus
            onClick={() => setOpen(false)}
            aria-label={t('common.action.close')}
            className="absolute right-2 top-2.5 grid h-10 w-10 place-items-center rounded-md border-0 bg-transparent text-white/70 cursor-pointer hover:text-white focus-visible:outline-none focus-visible:shadow-focus"
          >
            <Icon name="x" size={20} />
          </button>
        )}
        {children}
      </aside>
    </>
  );
}

/** Nút mở ngăn kéo ở đầu trang — chỉ có ở màn hẹp. */
export function SideNavButton({ nav, label }: { nav: SideNavState; label: string }) {
  if (!nav.narrow) return null;
  return (
    <button
      type="button"
      className="gn-iconbtn flex-none"
      aria-label={label}
      aria-expanded={nav.open}
      aria-controls={NAV_ID}
      onClick={() => nav.setOpen(true)}
    >
      <Icon name="menu" size={22} />
    </button>
  );
}

/** Đầu trang của hai khu quản lý: một dòng ở mọi khổ màn. */
export const shellHeaderClass =
  'h-16 bg-surface-card border-0 border-b border-solid border-line flex items-center gap-4 px-7 sticky top-0 z-sticky max-md:h-14 max-md:px-2 max-md:gap-1.5';
export const shellTitleClass =
  'gn-page-title m-0 text-2xl font-bold text-strong max-md:flex-1 max-md:min-w-0 max-md:text-[17px] max-md:leading-tight max-md:line-clamp-2';
