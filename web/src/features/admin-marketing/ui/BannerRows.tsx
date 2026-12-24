// Danh sách banner: bảng ở màn rộng, thẻ ở màn hẹp (plan 2026-12-23 U06.02, QU6). Nút thao tác chỉ có biểu tượng để bảng vừa
// khổ 1280 px, cột thời gian không bị che.
import { MQ, useMediaQuery } from '@/shared/hooks/useMediaQuery';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { formatDate, formatNumber, formatPercent } from '@/shared/lib/format';
import { Badge, Icon, IconButton, type BadgeVariant } from '@/shared/ui';
import { canDeleteBanner, ctr, parseLink, previewPath } from '../domain/marketing.rules';
import type { AdminBanner, BannerState } from '../domain/marketing.types';

const ST: Record<BannerState, BadgeVariant> = {
  LIVE: 'success',
  SCHEDULED: 'primary',
  ENDED: 'neutral',
  OFF: 'danger',
};
const th = 'px-3 py-[11px] whitespace-nowrap font-semibold text-xs text-muted text-left bg-gray-25';
const td = 'px-3 py-[11px] whitespace-nowrap';

export interface BannerRowsProps {
  rows: AdminBanner[];
  onEdit: (b: AdminBanner) => void;
  onToggle: (b: AdminBanner) => void;
  onDelete: (b: AdminBanner) => void;
}

/** Chữ dựng sẵn cho một banner — dùng chung cho dòng bảng và thẻ. */
function useBannerText() {
  const { t, locale } = useT();
  return (b: AdminBanner) => {
    const link = parseLink(b.targetUrl);
    const rate = ctr(b);
    return {
      target: `${t(`admin-marketing.banner.link.types.${link.type}`)}${link.value ? `: ${link.value}` : ''}`,
      position: t(`admin-marketing.banner.positions.${b.position}.label`),
      where: t(`admin-marketing.banner.positions.${b.position}.where`),
      from: formatDate(b.startsAt, { locale }),
      to: formatDate(b.endsAt, { locale }),
      views: `${formatNumber(b.impressions, { locale })} / ${formatNumber(b.clicks, { locale })}`,
      rate: rate === null ? '—' : formatPercent(rate, { locale, digits: 1 }),
    };
  };
}

function State({ b }: { b: AdminBanner }) {
  const { t } = useT();
  return <Badge variant={ST[b.state]}>{t(`admin-marketing.banner.state.${b.state}`)}</Badge>;
}

function Actions({
  b,
  onEdit,
  onToggle,
  onDelete,
}: { b: AdminBanner } & Omit<BannerRowsProps, 'rows'>) {
  const { t } = useT();
  const view = t('admin-marketing.banner.view');
  const size = 'w-9 h-9 max-md:w-11 max-md:h-11';
  return (
    <div className="flex gap-0.5 justify-end items-center">
      <a
        href={previewPath(b)}
        target="_blank"
        rel="noopener"
        aria-label={view}
        title={view}
        className={cn(
          size,
          'inline-grid place-items-center flex-none rounded-md text-body hover:bg-gray-100 focus-visible:outline-none focus-visible:shadow-focus',
        )}
      >
        <Icon name="external-link" size={17} />
      </a>
      <IconButton
        icon="pencil"
        iconSize={17}
        className={size}
        label={t('admin-marketing.banner.edit')}
        onClick={() => onEdit(b)}
      />
      <IconButton
        icon="power"
        iconSize={17}
        className={cn(size, b.active ? '!text-red-600' : '!text-mint-600')}
        label={t(`admin-marketing.banner.${b.active ? 'off' : 'on'}`)}
        onClick={() => onToggle(b)}
      />
      {canDeleteBanner(b) && (
        <IconButton
          icon="trash-2"
          iconSize={17}
          className={cn(size, '!text-red-600')}
          label={t('admin-marketing.banner.delete')}
          onClick={() => onDelete(b)}
        />
      )}
    </div>
  );
}

export function BannerRows({ rows, ...act }: BannerRowsProps) {
  const { t } = useT();
  const text = useBannerText();
  const narrow = useMediaQuery(MQ.narrow);

  if (narrow)
    return (
      <ul className="m-0 p-0 list-none">
        {rows.map((b, i) => {
          const x = text(b);
          return (
            <li
              key={b.id}
              className={cn(
                'px-3.5 pt-3.5 pb-1.5 text-[13px] text-body',
                i > 0 && 'border-0 border-t border-solid border-line-subtle',
              )}
            >
              <div className="flex items-start gap-3">
                <img
                  src={b.imageUrl}
                  alt=""
                  width={96}
                  height={50}
                  className="w-24 h-[50px] rounded-sm object-cover flex-none"
                />
                <div className="flex-1 min-w-0">
                  <div className="font-semibold text-strong line-clamp-2 break-words">
                    {b.title}
                  </div>
                  <div className="text-xs text-muted truncate">{x.target}</div>
                </div>
                <State b={b} />
              </div>
              <dl className="mt-2.5 mb-0 grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 tabular-nums">
                <dt className="text-muted">{t('admin-marketing.banner.col.position')}</dt>
                <dd className="m-0 text-right">
                  {x.position}
                  {b.category && ` · ${b.category.name}`}
                </dd>
                <dt className="text-muted">{t('admin-marketing.banner.col.time')}</dt>
                <dd className="m-0 text-right">
                  {x.from} → {x.to}
                </dd>
                <dt className="text-muted">{t('admin-marketing.banner.col.views')}</dt>
                <dd className="m-0 text-right">
                  {x.views} ({x.rate})
                </dd>
              </dl>
              <Actions b={b} {...act} />
            </li>
          );
        })}
      </ul>
    );

  return (
    <div className="relative overflow-x-auto">
      <table className="w-full min-w-[860px] border-collapse tabular-nums">
        <thead>
          <tr>
            <th className={th}>{t('admin-marketing.banner.col.banner')}</th>
            <th className={th}>{t('admin-marketing.banner.col.position')}</th>
            <th className={th}>{t('admin-marketing.banner.col.time')}</th>
            <th className={cn(th, 'text-right !whitespace-normal')}>
              {t('admin-marketing.banner.col.views')}
            </th>
            <th className={cn(th, 'text-right !whitespace-normal')}>
              {t('admin-marketing.banner.col.ctr')}
            </th>
            <th className={th}>{t('admin-marketing.banner.col.status')}</th>
            <th className={cn(th, 'text-right')}>{t('admin-marketing.banner.col.action')}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((b) => {
            const x = text(b);
            return (
              <tr
                key={b.id}
                className="border-0 border-t border-solid border-line-subtle text-[13px] text-body"
              >
                <td className={td}>
                  <div className="flex items-center gap-3">
                    <img
                      src={b.imageUrl}
                      alt=""
                      width={68}
                      height={36}
                      className="w-[68px] h-9 rounded-sm object-cover flex-none"
                    />
                    <div className="max-w-[160px] 2xl:max-w-[260px] min-w-0">
                      <div className="font-semibold text-strong truncate" title={b.title}>
                        {b.title}
                      </div>
                      <div className="text-xs text-muted truncate">{x.target}</div>
                    </div>
                  </div>
                </td>
                <td className="px-3 py-[11px] min-w-[150px]">
                  {x.position}
                  {b.category && <span className="text-muted"> · {b.category.name}</span>}
                  <div className="text-xs text-muted line-clamp-2" title={x.where}>
                    {x.where}
                  </div>
                </td>
                <td className={cn(td, 'text-muted text-xs')}>
                  {x.from}
                  <br />→ {x.to}
                </td>
                <td className={cn(td, 'text-right')}>{x.views}</td>
                <td className={cn(td, 'text-right font-semibold')}>{x.rate}</td>
                <td className={td}>
                  <State b={b} />
                </td>
                <td className={cn(td, 'pl-1')}>
                  <Actions b={b} {...act} />
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
