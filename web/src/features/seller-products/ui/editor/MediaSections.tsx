// Khối Hình ảnh + video (G11.24: kéo thả / phím ← → sắp xếp, ảnh đầu là ảnh chính, nén WebP) và Giấy tờ chứng
// thực (G11.30: PDF/DOC/XLS ≤ 10 MB, tối đa 4, bắt buộc theo ngành) — prototype ImageUpload, LegalDocs.
import { useRef, useState, type DragEvent, type KeyboardEvent } from 'react';
import { useWatch } from 'react-hook-form';
import { UploadError, uploadFile } from '@/shared/api/upload';
import { errorMessage } from '@/shared/api/errors';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { Badge, Button, Icon, Modal, Spinner } from '@/shared/ui';
import { MAX_DOCS, MAX_IMAGES } from '../../domain/product.rules';
import type { MediaRef } from '../../domain/product.types';
import { errCls, hintCls, SectionCard, type SectionProps } from './editorKit';

export function ImageUpload({ form, readOnly, issues }: SectionProps) {
  const { t } = useT();
  const images = useWatch({ control: form.control, name: 'images' });
  const video = useWatch({ control: form.control, name: 'video' });
  const groups = useWatch({ control: form.control, name: 'groups' });
  const fileRef = useRef<HTMLInputElement>(null);
  const videoRef = useRef<HTMLInputElement>(null);
  const dragFrom = useRef<number | null>(null);
  const dragDepth = useRef(0);
  const [draggingIdx, setDraggingIdx] = useState<number | null>(null);
  const [dragOverIdx, setDragOverIdx] = useState<number | null>(null);
  const [draggingFiles, setDraggingFiles] = useState(false);
  const [pendingRemove, setPendingRemove] = useState<{ index: number; image: MediaRef } | null>(
    null,
  );
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState<string | null>(null);
  const set = (next: MediaRef[]) => form.setValue('images', next, { shouldDirty: true });

  const matchesMedia = (opt: { imageKey: string | null; imageUrl: string | null }, img: MediaRef) =>
    opt.imageKey === img.objectKey || (!!img.url && opt.imageUrl === img.url);

  const affectedVariants = pendingRemove
    ? groups.flatMap((g) =>
        g.values
          .filter((v) => matchesMedia(v, pendingRemove.image))
          .map((v) => ({
            key: `${g.name}:${v.value}`,
            label: g.name.trim() ? `${g.name.trim()}: ${v.value}` : v.value,
            imageUrl: v.imageUrl ?? pendingRemove.image.url,
          })),
      )
    : [];

  const confirmRemoveImage = () => {
    if (!pendingRemove) return;
    const { index, image } = pendingRemove;
    set(images.filter((_, k) => k !== index));
    // Đồng bộ gỡ ảnh khỏi các phân loại đang dùng chung ảnh này
    const curGroups = form.getValues('groups');
    const touched = curGroups.some((g) => g.values.some((v) => matchesMedia(v, image)));
    if (touched) {
      form.setValue(
        'groups',
        curGroups.map((g) => ({
          ...g,
          values: g.values.map((v) =>
            matchesMedia(v, image) ? { ...v, imageKey: null, imageUrl: null } : v,
          ),
        })),
        { shouldDirty: true },
      );
    }
    setPendingRemove(null);
  };

  const isExternalFiles = (e: DragEvent) =>
    dragFrom.current === null && Array.from(e.dataTransfer.types).includes('Files');

  const move = (from: number, to: number) => {
    if (to < 0 || to >= images.length || from === to) return;
    const next = images.slice();
    const [x] = next.splice(from, 1);
    next.splice(to, 0, x);
    set(next);
  };

  const pick = async (files: File[]) => {
    const room = MAX_IMAGES - images.length;
    if (!files.length || room <= 0) return;
    setBusy(true);
    setErr(null);
    try {
      const up = await Promise.all(files.slice(0, room).map((f) => uploadFile(f, 'PRODUCT_IMAGE')));
      set([...images, ...up.map((u) => ({ objectKey: u.objectKey, url: u.previewUrl ?? '' }))]);
    } catch (e) {
      setErr(e instanceof UploadError ? t('seller-products.images.err') : errorMessage(e, t));
    } finally {
      setBusy(false);
    }
  };

  const onDragEnterFiles = (e: DragEvent) => {
    if (readOnly || !isExternalFiles(e)) return;
    e.preventDefault();
    dragDepth.current += 1;
    setDraggingFiles(true);
  };

  const onDragOverFiles = (e: DragEvent) => {
    if (readOnly || !isExternalFiles(e)) return;
    e.preventDefault();
    e.dataTransfer.dropEffect = 'copy';
  };

  const onDragLeaveFiles = (e: DragEvent) => {
    if (readOnly || !isExternalFiles(e)) return;
    dragDepth.current = Math.max(0, dragDepth.current - 1);
    if (dragDepth.current === 0) setDraggingFiles(false);
  };

  const onDropFiles = (e: DragEvent) => {
    if (!isExternalFiles(e)) return;
    e.preventDefault();
    dragDepth.current = 0;
    setDraggingFiles(false);
    if (readOnly || busy) return;
    const files = Array.from(e.dataTransfer.files ?? []);
    if (files.length) void pick(files);
  };

  const pickVideo = async (f: File | undefined) => {
    if (!f) return;
    setBusy(true);
    setErr(null);
    try {
      const u = await uploadFile(f, 'PRODUCT_VIDEO');
      form.setValue('video', { objectKey: u.objectKey, name: u.name }, { shouldDirty: true });
    } catch (e) {
      setErr(e instanceof UploadError ? t('seller-products.images.video_err') : errorMessage(e, t));
    } finally {
      setBusy(false);
    }
  };

  const onKey = (e: KeyboardEvent, i: number) => {
    if (readOnly) return;
    if (e.key === 'ArrowLeft') move(i, i - 1);
    else if (e.key === 'ArrowRight') move(i, i + 1);
    else if (e.key === 'Delete' && images[i]) setPendingRemove({ index: i, image: images[i] });
  };

  return (
    <SectionCard
      id="sec-images"
      icon="image"
      title={t('seller-products.images.title')}
      required
      error={issues.includes('images')}
      right={
        <>
          {images.length === 0 && issues.includes('images') && (
            <Badge variant="danger">{t('seller-products.images.min')}</Badge>
          )}
          <Badge variant="neutral" className="ml-auto tabular-nums">
            {images.length}/{MAX_IMAGES}
          </Badge>
        </>
      }
    >
      <ul
        onDragEnter={onDragEnterFiles}
        onDragOver={onDragOverFiles}
        onDragLeave={onDragLeaveFiles}
        onDrop={onDropFiles}
        className={cn(
          'm-0 p-0 list-none flex items-start gap-3 flex-wrap rounded-md transition-colors',
          draggingFiles &&
            'bg-primary-tint/40 outline outline-2 outline-dashed outline-primary outline-offset-4',
        )}
        aria-label={t('seller-products.images.list')}
      >
        {images.map((img, i) => {
          const main = i === 0;
          const isDragging = draggingIdx === i;
          const isDropTarget = draggingIdx !== null && dragOverIdx === i && draggingIdx !== i;
          const dim = main
            ? 'w-[200px] h-[200px] max-sm:w-[140px] max-sm:h-[140px]'
            : 'w-[120px] h-[120px] max-sm:w-[96px] max-sm:h-[96px]';
          return (
            <li
              key={img.objectKey}
              tabIndex={readOnly ? -1 : 0}
              draggable={!readOnly}
              aria-label={t(
                main ? 'seller-products.images.slot_main' : 'seller-products.images.slot',
                { n: i + 1 },
              )}
              onDragStart={() => {
                dragFrom.current = i;
                setDraggingIdx(i);
              }}
              onDragEnter={() => {
                if (dragFrom.current !== null && dragFrom.current !== i) {
                  setDragOverIdx(i);
                }
              }}
              onDragOver={(e) => {
                e.preventDefault();
                if (dragFrom.current !== null && dragFrom.current !== i && dragOverIdx !== i) {
                  setDragOverIdx(i);
                }
              }}
              onDragLeave={(e) => {
                if (
                  !e.currentTarget.contains(e.relatedTarget as Node | null) &&
                  dragOverIdx === i
                ) {
                  setDragOverIdx(null);
                }
              }}
              onDragEnd={() => {
                dragFrom.current = null;
                setDraggingIdx(null);
                setDragOverIdx(null);
              }}
              onDrop={(e) => {
                if (dragFrom.current === null) return;
                e.preventDefault();
                move(dragFrom.current, i);
                dragFrom.current = null;
                setDraggingIdx(null);
                setDragOverIdx(null);
              }}
              onKeyDown={(e) => onKey(e, i)}
              className={cn(
                'relative flex-none rounded-md overflow-hidden transition-all focus-visible:outline-none focus-visible:shadow-focus',
                dim,
                !readOnly && 'cursor-grab active:cursor-grabbing',
                isDragging && 'opacity-50 scale-[0.98]',
                isDropTarget
                  ? 'border-2 border-solid border-primary ring-2 ring-primary ring-offset-2 scale-[1.03] shadow-md'
                  : main
                    ? 'border-2 border-dashed border-primary'
                    : 'border-[1.5px] border-dashed border-line-strong',
              )}
            >
              {img.url ? (
                <img src={img.url} alt="" className="w-full h-full object-cover" />
              ) : (
                <div className="w-full h-full grid place-items-center bg-gray-100">
                  <Icon name="image" size={main ? 40 : 26} className="text-black/30" />
                </div>
              )}
              {isDropTarget && (
                <span
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-0 bg-primary/15"
                />
              )}
              {main && (
                <span className="absolute top-1.5 left-1.5 text-[10px] font-bold text-white bg-primary rounded-full px-2 py-[3px] inline-flex items-center gap-[3px]">
                  <Icon name="star" size={11} />
                  {t('seller-products.images.main')}
                </span>
              )}
              {!readOnly && (
                <button
                  type="button"
                  onClick={() => setPendingRemove({ index: i, image: img })}
                  aria-label={t('seller-products.images.remove')}
                  className="absolute top-1.5 right-1.5 w-6 h-6 rounded-full border-0 bg-surface-overlay text-white cursor-pointer grid place-items-center"
                >
                  <Icon name="x" size={14} />
                </button>
              )}
            </li>
          );
        })}
        {!readOnly && images.length < MAX_IMAGES && (
          <li>
            <button
              type="button"
              onClick={() => fileRef.current?.click()}
              disabled={busy}
              className="w-[120px] h-[120px] max-sm:w-[96px] max-sm:h-[96px] flex-none rounded-md border-[1.5px] border-dashed border-line-strong bg-gray-50 hover:bg-gray-100 hover:border-primary cursor-pointer flex flex-col items-center justify-center gap-1.5 text-subtle"
            >
              {busy ? <Spinner size={22} /> : <Icon name="image-plus" size={28} />}
              <span className="text-xs">{t('seller-products.images.add')}</span>
            </button>
          </li>
        )}
      </ul>
      <input
        ref={fileRef}
        type="file"
        hidden
        multiple
        accept="image/jpeg,image/png,image/webp"
        onChange={(e) => {
          const files = Array.from(e.target.files ?? []);
          e.target.value = '';
          void pick(files);
        }}
      />
      <input
        ref={videoRef}
        type="file"
        hidden
        accept="video/mp4"
        onChange={(e) => {
          const f = e.target.files?.[0];
          e.target.value = '';
          void pickVideo(f);
        }}
      />
      <div className="flex items-center gap-2.5 mt-3.5 flex-wrap">
        {!readOnly && (
          <Button
            size="sm"
            variant="outline"
            iconLeft="upload"
            disabled={busy}
            onClick={() => videoRef.current?.click()}
          >
            {video
              ? t('seller-products.images.video_change')
              : t('seller-products.images.video_add')}
          </Button>
        )}
        <span className="text-xs text-muted">
          {video ? video.name : t('seller-products.images.video_rule')}
        </span>
        {video && !readOnly && (
          <button
            type="button"
            className="border-0 bg-transparent p-0 text-xs text-red-600 cursor-pointer"
            onClick={() => form.setValue('video', null, { shouldDirty: true })}
          >
            {t('seller-products.images.video_remove')}
          </button>
        )}
      </div>
      {err && (
        <p className={errCls} role="alert">
          <Icon name="circle-alert" size={13} />
          {err}
        </p>
      )}
      <Modal
        open={pendingRemove !== null}
        onClose={() => setPendingRemove(null)}
        width={440}
        title={t('seller-products.images.remove_title')}
        footer={
          <>
            <Button variant="ghost" onClick={() => setPendingRemove(null)}>
              {t('common.action.cancel')}
            </Button>
            <Button variant="danger" onClick={confirmRemoveImage}>
              {t('seller-products.images.remove_confirm')}
            </Button>
          </>
        }
      >
        {pendingRemove && (
          <div className="flex flex-col gap-3.5">
            <div className="flex items-center gap-3">
              {pendingRemove.image.url && (
                <img
                  src={pendingRemove.image.url}
                  alt=""
                  className="w-16 h-16 rounded-md object-cover border border-solid border-line-subtle flex-none"
                />
              )}
              <p className="m-0 text-sm text-body">{t('seller-products.images.remove_body')}</p>
            </div>
            {affectedVariants.length > 0 && (
              <div className="rounded-md border border-solid border-amber-200 bg-amber-50 p-3">
                <div className="flex items-center gap-1.5 text-xs font-semibold text-amber-800 mb-1">
                  <Icon name="triangle-alert" size={14} className="flex-none" />
                  {t('seller-products.images.affected_title')}
                </div>
                <p className="m-0 mb-2 text-xs text-amber-700">
                  {t('seller-products.images.affected_body')}
                </p>
                <ul className="m-0 p-0 list-none flex flex-wrap gap-2">
                  {affectedVariants.map((item) => (
                    <li
                      key={item.key}
                      className="inline-flex items-center gap-1.5 rounded-md bg-surface-card border border-solid border-amber-200 px-2 py-1 text-xs font-medium text-strong"
                    >
                      {item.imageUrl && (
                        <img
                          src={item.imageUrl}
                          alt=""
                          className="w-5 h-5 rounded-sm object-cover flex-none"
                        />
                      )}
                      <span>{item.label}</span>
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        )}
      </Modal>
    </SectionCard>
  );
}

export function LegalDocs({ form, readOnly, rules, issues }: SectionProps) {
  const { t } = useT();
  const docs = useWatch({ control: form.control, name: 'documents' });
  const [busy, setBusy] = useState(false);
  const [dragging, setDragging] = useState(false);
  const [err, setErr] = useState<string | null>(null);
  const required = !!rules?.requiresDocuments;
  const bad = issues.includes('documents');

  const pick = async (files: File[]) => {
    if (!files.length || docs.length >= MAX_DOCS) return;
    if (files.some((f) => f.type.startsWith('image/'))) {
      setErr(t('seller-products.docs.err_image'));
      return;
    }
    setBusy(true);
    setErr(null);
    try {
      const up = await Promise.all(
        files.slice(0, MAX_DOCS - docs.length).map((f) => uploadFile(f, 'PRODUCT_DOCUMENT')),
      );
      form.setValue(
        'documents',
        [...docs, ...up.map((u) => ({ objectKey: u.objectKey, name: u.name }))],
        {
          shouldDirty: true,
        },
      );
    } catch (e) {
      setErr(e instanceof UploadError ? t('seller-products.docs.err') : errorMessage(e, t));
    } finally {
      setBusy(false);
    }
  };

  return (
    <SectionCard
      id="sec-docs"
      icon="file-text"
      title={t('seller-products.docs.title')}
      error={bad}
      right={
        <>
          {docs.length === 0 &&
            (required ? (
              <Badge variant="danger">{t('seller-products.docs.required')}</Badge>
            ) : (
              <Badge variant="neutral">{t('seller-products.docs.optional')}</Badge>
            ))}
          <Badge variant="neutral" className="ml-auto tabular-nums">
            {docs.length}/{MAX_DOCS}
          </Badge>
        </>
      }
    >
      {docs.length > 0 && (
        <ul className="m-0 mb-3 p-0 list-none flex items-start gap-3 flex-wrap">
          {docs.map((d, i) => (
            <li
              key={d.objectKey}
              className="relative w-[120px] h-[120px] rounded-md border-[1.5px] border-solid border-line-strong bg-gray-50 flex flex-col items-center justify-center gap-2 p-2"
            >
              <Icon name="file-text" size={28} className="text-muted" />
              <span className="text-xs text-body text-center w-full truncate" title={d.name}>
                {d.name}
              </span>
              {!readOnly && (
                <button
                  type="button"
                  aria-label={t('seller-products.docs.remove', { name: d.name })}
                  onClick={() =>
                    form.setValue(
                      'documents',
                      docs.filter((_, k) => k !== i),
                      { shouldDirty: true },
                    )
                  }
                  className="absolute top-1.5 right-1.5 w-[22px] h-[22px] rounded-full border-0 bg-surface-overlay text-white cursor-pointer grid place-items-center"
                >
                  <Icon name="x" size={13} />
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
      {!readOnly && docs.length < MAX_DOCS && (
        <label
          onDragOver={(e) => {
            if (!Array.from(e.dataTransfer.types).includes('Files')) return;
            e.preventDefault();
            e.dataTransfer.dropEffect = 'copy';
            if (!dragging) setDragging(true);
          }}
          onDragLeave={(e) => {
            if (!e.currentTarget.contains(e.relatedTarget as Node | null)) setDragging(false);
          }}
          onDrop={(e) => {
            if (!Array.from(e.dataTransfer.types).includes('Files')) return;
            e.preventDefault();
            setDragging(false);
            if (busy) return;
            const files = Array.from(e.dataTransfer.files ?? []);
            if (files.length) void pick(files);
          }}
          className={cn(
            'w-full min-h-[112px] px-4 py-5 rounded-md border-[1.5px] border-dashed cursor-pointer flex flex-col items-center justify-center gap-1.5 text-subtle transition-colors focus-within:shadow-focus',
            dragging
              ? 'border-primary bg-primary-tint/40 text-brand-600'
              : 'border-line-strong bg-gray-50 hover:bg-gray-100 hover:border-primary',
          )}
        >
          <input
            type="file"
            className="sr-only"
            multiple
            accept=".pdf,.doc,.docx,.xls,.xlsx"
            disabled={busy}
            onChange={(e) => {
              const files = Array.from(e.target.files ?? []);
              e.target.value = '';
              void pick(files);
            }}
          />
          {busy ? <Spinner size={22} /> : <Icon name="upload" size={26} />}
          <span className="text-sm font-medium text-strong">{t('seller-products.docs.add')}</span>
          <span className="text-xs text-muted text-center">
            {t('seller-products.docs.formats')}
          </span>
        </label>
      )}
      {(err || bad) && (
        <p className={errCls} role="alert">
          <Icon name="circle-alert" size={13} />
          {err ?? t('errors.GNE-CAT-4222')}
        </p>
      )}
      <p className={hintCls}>{t('seller-products.docs.hint')}</p>
    </SectionCard>
  );
}
