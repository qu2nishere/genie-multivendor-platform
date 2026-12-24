import type { ElementType, HTMLAttributes, ReactNode } from 'react';
import { cn } from '@/shared/lib/cn';
import { Icon, type IconName } from './icon/Icon';

// Card, PanelHead, SectionHead (plan G06.19) — khung thẻ và tiêu đề khối dùng lặp ở nhiều màn.

export interface CardProps extends HTMLAttributes<HTMLElement> {
  as?: ElementType;
  /** Đệm trong; mặc định 22px như thẻ của Account prototype. */
  padding?: 'none' | 'sm' | 'md' | 'lg';
}

const PAD = { none: '', sm: 'p-3.5', md: 'p-[22px]', lg: 'p-7' } as const;

/** Thẻ nền trắng (.lz-card): viền mảnh, bo 16px, đổ bóng nhẹ. */
export function Card({ as: Tag = 'div', padding = 'md', className, children, ...rest }: CardProps) {
  return (
    <Tag
      className={cn(
        'lz-card bg-surface-card border border-line-subtle rounded-lg shadow-sm',
        PAD[padding],
        className,
      )}
      {...rest}
    >
      {children}
    </Tag>
  );
}

export interface PanelHeadProps {
  icon?: IconName;
  title: ReactNode;
  sub?: ReactNode;
  /** Cấp tiêu đề — giữ đúng thứ tự trên trang (R18). */
  level?: 2 | 3;
  action?: ReactNode;
  id?: string;
}

/**
 * Tiêu đề khối trong trang tài khoản: icon trong ô xám, tên khối, dòng phụ, đường kẻ dưới. Màn hẹp thì nút xuống dòng riêng
 * để tên khối không bị ép (plan 2026-12-23 U06.04).
 */
export function PanelHead({ icon, title, sub, level = 2, action, id }: PanelHeadProps) {
  const H = `h${level}` as 'h2' | 'h3';
  return (
    <div
      className={cn(
        'flex flex-wrap items-center gap-x-3.5 gap-y-3',
        sub && 'pb-4 mb-1 border-b border-line-subtle',
      )}
    >
      <div className="flex flex-1 items-center gap-3.5 min-w-[200px] max-sm:basis-full">
        {icon && (
          <span className="w-10 h-10 rounded-md bg-gray-50 grid place-items-center flex-none text-brand-500">
            <Icon name={icon} size={20} />
          </span>
        )}
        <div className="flex-1 min-w-0">
          <H id={id} className="m-0 font-semibold text-xl leading-snug text-strong">
            {title}
          </H>
          {sub && <p className="mt-0.5 mb-0 text-sm text-muted">{sub}</p>}
        </div>
      </div>
      {action}
    </div>
  );
}

export interface SectionHeadProps {
  title: ReactNode;
  sub?: ReactNode;
  /** Liên kết "Xem tất cả ›" bên phải. */
  moreHref?: string;
  moreLabel?: ReactNode;
  level?: 1 | 2 | 3;
  /** Vạch màu bên trái (đầu trang Gợi ý hôm nay / danh mục). */
  accent?: boolean;
  aside?: ReactNode;
  id?: string;
  className?: string;
}

/** Tiêu đề khối trên trang storefront: tiêu đề + mô tả + "Xem thêm ›". */
export function SectionHead({
  title,
  sub,
  moreHref,
  moreLabel,
  level = 2,
  accent,
  aside,
  id,
  className,
}: SectionHeadProps) {
  const H = `h${level}` as 'h1' | 'h2' | 'h3';
  return (
    <div
      className={cn(
        'flex items-end justify-between gap-3 flex-wrap',
        accent && 'border-l-4 border-primary pl-3.5',
        className,
      )}
    >
      <div className="min-w-0">
        <H
          id={id}
          className={cn(
            'm-0 text-strong',
            level === 1 ? 'font-bold text-3xl leading-snug' : 'font-bold text-xl leading-snug',
          )}
        >
          {title}
        </H>
        {sub && <p className="mt-1 mb-0 text-sm text-muted">{sub}</p>}
      </div>
      {aside}
      {moreHref && (
        <a
          href={moreHref}
          className="inline-flex items-center gap-1 text-sm font-semibold text-link"
        >
          {moreLabel}
          <Icon name="chevron-right" size={14} />
        </a>
      )}
    </div>
  );
}
