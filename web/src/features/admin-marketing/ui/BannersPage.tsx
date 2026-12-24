// Banner trang chủ (prototype admin/Banners.jsx) — plan G12.36: lọc vị trí (?position=), bảng Banner /
// Vị trí / Thời gian / Hiển thị – Bấm / CTR / Trạng thái; Xem (mở trang storefront), Sửa, Tắt ngay /
// Bật lại, Xóa (chỉ khi đã tắt hoặc kết thúc); Thêm banner.
import { useState } from 'react';
import { errorMessage } from '@/shared/api/errors';
import { useT } from '@/shared/hooks/useT';
import {
  Button,
  ConfirmDialog,
  EmptyList,
  EmptyState,
  Skeleton,
  TablePager,
  Tabs,
  toast,
} from '@/shared/ui';
import {
  useAllBanners,
  useBanners,
  useDeleteBanner,
  useSetBannerActive,
} from '../application/useMarketing';
import { BANNER_POSITIONS } from '../domain/marketing.rules';
import type { AdminBanner } from '../domain/marketing.types';
import { BannerModal } from './BannerModal';
import { BannerRows } from './BannerRows';

export default function BannersPage() {
  const { t } = useT();
  const { query: all, filters, setFilters, filtered, clearFilters, pager } = useBanners();
  // form cần đủ banner của mọi vị trí để đếm chỗ và gợi ý thứ tự
  const every = useAllBanners().data ?? [];
  const toggle = useSetBannerActive();
  const del = useDeleteBanner();
  const [modal, setModal] = useState<{ editing: AdminBanner | null } | null>(null);
  const [deleting, setDeleting] = useState<AdminBanner | null>(null);
  if (all.isError)
    return (
      <EmptyState
        icon="triangle-alert"
        title={t('common.state.error')}
        text={errorMessage(all.error, t)}
      />
    );
  const list = all.data?.items ?? [];
  const setActive = (b: AdminBanner) =>
    toggle.mutate(
      { id: b.id, active: !b.active },
      {
        onSuccess: () =>
          toast.success(t(`admin-marketing.banner.${b.active ? 'turned_off' : 'turned_on'}`)),
        onError: (e) => toast.error(errorMessage(e, t)),
      },
    );
  return (
    <div className="max-w-[1180px]">
      <div className="flex items-center gap-3 mb-3.5 flex-wrap">
        <div className="flex-1 min-w-0 overflow-x-auto">
          <Tabs
            value={filters.position || 'ALL'}
            onChange={(v) => setFilters({ position: v === 'ALL' ? '' : v })}
            aria-label={t('admin-marketing.banner.position')}
            items={[
              { id: 'ALL', label: t('admin-marketing.banner.all') },
              ...BANNER_POSITIONS.map((p) => ({
                id: p,
                label: t(`admin-marketing.banner.positions.${p}.label`),
              })),
            ]}
          />
        </div>
        <Button iconLeft="plus" onClick={() => setModal({ editing: null })}>
          {t('admin-marketing.banner.add')}
        </Button>
      </div>
      <div className="bg-surface-card rounded-lg shadow-sm">
        {all.isPending ? (
          <Skeleton lines={6} className="p-5" />
        ) : list.length === 0 ? (
          <EmptyList
            text={t('admin-marketing.banner.empty')}
            filtered={filtered}
            onClear={clearFilters}
          />
        ) : (
          <BannerRows
            rows={list}
            onEdit={(b) => setModal({ editing: b })}
            onToggle={setActive}
            onDelete={setDeleting}
          />
        )}
        {pager && <TablePager {...pager} unit={t('ui.unit.banner')} />}
      </div>
      <BannerModal
        open={!!modal}
        editing={modal?.editing ?? null}
        rows={every}
        onClose={() => setModal(null)}
      />
      <ConfirmDialog
        open={!!deleting}
        tone="danger"
        title={t('admin-marketing.banner.delete_title')}
        message={t('admin-marketing.banner.delete_desc', { title: deleting?.title ?? '' })}
        confirmLabel={t('admin-marketing.banner.delete_confirm')}
        loading={del.isPending}
        onCancel={() => setDeleting(null)}
        onConfirm={() =>
          deleting &&
          del.mutate(deleting.id, {
            onSuccess: () => {
              toast.success(t('admin-marketing.banner.deleted'));
              setDeleting(null);
            },
            onError: (e) => toast.error(errorMessage(e, t)),
          })
        }
      />
    </div>
  );
}
