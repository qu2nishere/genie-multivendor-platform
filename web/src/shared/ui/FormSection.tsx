import type { ReactNode } from 'react';
import { cn } from '@/shared/lib/cn';
import { Icon, type IconName } from './icon/Icon';

// FormSection, FormGrid (plan G06.28) — thay Section lặp ở form quản trị / người bán. Ô ngày: DateField.tsx.

export interface FormSectionProps {
  title: ReactNode;
  icon?: IconName;
  description?: ReactNode;
  action?: ReactNode;
  children: ReactNode;
  className?: string;
  id?: string;
}

/** Khối form nền trắng, tiêu đề có icon xanh (prototype VendorPages Section). */
export function FormSection({
  title,
  icon,
  description,
  action,
  children,
  className,
  id,
}: FormSectionProps) {
  return (
    <section
      aria-labelledby={id}
      className={cn('bg-surface-card rounded-lg shadow-sm p-5', className)}
    >
      <div className="flex items-center gap-2 mb-4">
        {icon && <Icon name={icon} size={18} className="text-brand-500" />}
        <h2 id={id} className="m-0 flex-1 font-bold text-base text-strong">
          {title}
        </h2>
        {action}
      </div>
      {description && <p className="-mt-2 mb-4 text-sm text-muted">{description}</p>}
      {children}
    </section>
  );
}

/** Lưới 2 cột cho form dài, thu 1 cột ở màn hẹp. */
export function FormGrid({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('grid grid-cols-1 md:grid-cols-2 gap-4', className)}>{children}</div>;
}
