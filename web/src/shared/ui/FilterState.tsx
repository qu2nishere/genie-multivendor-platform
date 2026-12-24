import type { ReactNode } from 'react';
import { useT } from '@/shared/hooks/useT';
import { Button } from './Button';
import { EmptyState } from './EmptyState';
import type { IconName } from './icon/Icon';

/** Nút "Xóa bộ lọc" ở cuối thanh công cụ — chỉ hiện khi đang lọc (plan 2026-12-23 U05.06). */
export function ClearFilters({ show, onClick }: { show: boolean; onClick: () => void }) {
  const { t } = useT();
  if (!show) return null;
  return (
    <Button variant="ghost" size="sm" iconLeft="x" className="self-center" onClick={onClick}>
      {t('ui.filter.clear')}
    </Button>
  );
}

/** Danh sách trống: "chưa có gì" (`text`) khác "lọc không ra", trường hợp sau có nút xóa bộ lọc. */
export function EmptyList({
  text,
  filtered,
  onClear,
  icon,
}: {
  text: ReactNode;
  filtered: boolean;
  onClear: () => void;
  icon?: IconName;
}) {
  const { t } = useT();
  return filtered ? (
    <EmptyState
      compact
      icon="search"
      text={t('ui.filter.no_match')}
      action={
        <Button variant="outline" size="sm" onClick={onClear}>
          {t('ui.filter.clear')}
        </Button>
      }
    />
  ) : (
    <EmptyState compact icon={icon} text={text} />
  );
}
