import { useT } from '@/shared/hooks/useT';
import type { MoreState } from '@/shared/hooks/useCursorList';
import { cn } from '@/shared/lib/cn';
import { Button } from './Button';

/** Nút "Xem thêm" cuối danh sách tải theo con trỏ; hết dữ liệu thì không hiện. */
export function LoadMore({ more, className }: { more: MoreState; className?: string }) {
  const { t } = useT();
  if (!more.has) return null;
  return (
    <div className={cn('flex justify-center mt-4', className)}>
      <Button variant="outline" size="sm" loading={more.loading} onClick={more.load}>
        {t('ui.pager.more')}
      </Button>
    </div>
  );
}
