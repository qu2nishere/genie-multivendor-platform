import { useContext, useEffect, useId, useMemo, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { useEscapeLayer } from '@/shared/hooks/useEscapeLayer';
import { useFocusTrap } from '@/shared/hooks/useFocusTrap';
import { useScrollLock } from '@/shared/hooks/useScrollLock';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { Draft, watchFields } from '@/shared/lib/draft';
import { Button, type ButtonSize, type ButtonVariant } from './Button';
import { Icon, type IconName } from './icon/Icon';
import { ModalContext, type ModalContextValue } from './modalContext';

export interface ModalProps {
  open: boolean;
  /** Đóng thật. Esc, X, nền và `ModalCancel` đi qua bước hỏi lại trước khi gọi. */
  onClose: () => void;
  title?: ReactNode;
  /** Nhãn ẩn khi không có tiêu đề hiển thị. */
  'aria-label'?: string;
  children?: ReactNode;
  footer?: ReactNode;
  /** Bề rộng tối đa (px); mặc định 460 như prototype. */
  width?: number;
  /**
   * Còn dữ liệu chưa lưu → hỏi "Bỏ các thay đổi?" trước khi đóng. Hộp thoại đã tự so các ô nhập bên trong với lúc mở;
   * chỉ cần truyền thêm (vd `formState.isDirty`) khi form có phần tự vẽ mà nó không thấy được.
   */
  dirty?: boolean;
  /** `false`: đóng không hỏi, cho hộp chỉ để chọn hoặc xác nhận, không có gì để mất. */
  guard?: boolean;
  /** Đang gửi → không đóng được. Bỏ trống: coi là đang gửi khi có nút đang quay trong hộp thoại. */
  busy?: boolean;
  /** `false` chỉ dành cho bước không được thoát: ẩn nút X, bỏ qua Esc và nền. */
  dismissible?: boolean;
  className?: string;
  bodyClassName?: string;
}

/**
 * Hộp thoại giữa màn hình (prototype Modal) — plan G06.12: bẫy focus, Esc để đóng, khóa cuộn,
 * aria-modal, trả focus về nút mở. Render qua portal vào <body>. Không làm mất chữ đang gõ (plan 2026-12-23 U02).
 */
export function Modal(props: ModalProps) {
  const [mounted, setMounted] = useState(false);
  useEffect(() => setMounted(true), []);
  if (!props.open || !mounted) return null;
  return createPortal(<ModalDialog {...props} />, document.body);
}

function ModalDialog({
  onClose,
  title,
  'aria-label': ariaLabel,
  children,
  footer,
  width = 460,
  dirty = false,
  guard = true,
  busy,
  dismissible = true,
  className,
  bodyClassName,
}: ModalProps) {
  const { t } = useT();
  const box = useRef<HTMLDivElement>(null);
  const labelId = useId();
  const [asking, setAsking] = useState(false);
  const draft = useRef<Draft>(null);
  draft.current ??= new Draft();
  useFocusTrap(box, true);
  useScrollLock(true);

  const leaving = useRef(onClose);
  const leave = (action: () => void) => {
    if (busy ?? !!box.current?.querySelector('button[aria-busy="true"]')) return;
    leaving.current = action;
    if (guard && (dirty || draft.current?.dirty)) setAsking(true);
    else action();
  };
  const requestClose = () => {
    if (dismissible) leave(onClose);
  };
  useEscapeLayer(true, box, requestClose);
  const request = useRef<(action?: () => void) => void>(leave as () => void);
  request.current = (action) => leave(action ?? onClose);
  const context = useMemo<ModalContextValue>(
    () => ({
      leave: (action) => request.current(action),
      setField: (id, changed) => draft.current?.setCustom(id, changed),
      removeField: (id) => draft.current?.removeCustom(id),
    }),
    [],
  );

  useEffect(() => {
    if (!box.current || !draft.current) return undefined;
    return watchFields(box.current, draft.current);
  }, []);

  return (
    <ModalContext.Provider value={context}>
      <div
        className="fixed inset-0 z-modal grid place-items-center p-2 md:p-6 bg-surface-overlay animate-[lzFade_.18s_ease-out]"
        onMouseDown={(e) => {
          if (e.target === e.currentTarget) requestClose();
        }}
      >
        <div
          ref={box}
          role="dialog"
          aria-modal="true"
          aria-labelledby={title ? labelId : undefined}
          aria-label={title ? undefined : ariaLabel}
          tabIndex={-1}
          style={{ width }}
          className={cn(
            'max-w-[calc(100vw-16px)] md:max-w-full max-h-[88vh] overflow-auto flex flex-col bg-surface-card rounded-xl shadow-xl outline-none',
            'animate-[lzPop_.2s_var(--ease-out)]',
            className,
          )}
        >
          {title && (
            <div className="flex items-center gap-3 py-3 pr-3 pl-5 border-b border-line-subtle">
              <h2 id={labelId} className="flex-1 m-0 font-bold text-lg leading-snug text-strong">
                {title}
              </h2>
              {dismissible && (
                <button
                  type="button"
                  onClick={requestClose}
                  aria-label={t('ui.close')}
                  data-skip-autofocus
                  className="w-11 h-11 grid place-items-center rounded-md text-muted hover:bg-gray-100 focus-visible:outline-none focus-visible:shadow-focus"
                >
                  <Icon name="x" size={20} />
                </button>
              )}
            </div>
          )}
          <div className={cn('px-5 py-[18px] flex-1', bodyClassName)}>{children}</div>
          {footer && (
            <div className="flex justify-end flex-wrap gap-2.5 px-5 py-3.5 border-t border-line-subtle">
              {footer}
            </div>
          )}
        </div>
      </div>
      <ConfirmDialog
        open={asking}
        title={t('ui.discard.title')}
        message={t('ui.discard.text')}
        cancelLabel={t('ui.discard.keep')}
        confirmLabel={t('ui.discard.confirm')}
        tone="danger"
        onCancel={() => setAsking(false)}
        onConfirm={() => {
          setAsking(false);
          leaving.current();
        }}
      />
    </ModalContext.Provider>
  );
}

/** Nút Hủy của hộp thoại: đi qua cùng bước hỏi lại như Esc và X. `onLeave` khi hủy không phải là đóng cả hộp. */
export function ModalCancel({ variant = 'ghost', onLeave, children, ...rest }: ModalCancelProps) {
  const { t } = useT();
  const modal = useContext(ModalContext);
  return (
    <Button
      variant={variant}
      {...rest}
      onClick={() => (modal ? modal.leave(onLeave) : onLeave?.())}
    >
      {children ?? t('common.action.cancel')}
    </Button>
  );
}

export interface ModalCancelProps {
  onLeave?: () => void;
  variant?: ButtonVariant;
  size?: ButtonSize;
  disabled?: boolean;
  iconLeft?: IconName;
  className?: string;
  children?: ReactNode;
}

export interface ConfirmDialogProps {
  open: boolean;
  title: ReactNode;
  message?: ReactNode;
  confirmLabel?: ReactNode;
  cancelLabel?: ReactNode;
  tone?: 'primary' | 'danger';
  loading?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
  children?: ReactNode;
}

/** Hộp xác nhận (hủy đơn, xóa địa chỉ, đăng xuất thiết bị…). */
export function ConfirmDialog({
  open,
  title,
  message,
  confirmLabel,
  cancelLabel,
  tone = 'primary',
  loading,
  onConfirm,
  onCancel,
  children,
}: ConfirmDialogProps) {
  const { t } = useT();
  return (
    <Modal
      open={open}
      onClose={onCancel}
      title={title}
      width={420}
      guard={false}
      busy={loading ?? false}
      footer={
        <>
          <Button variant="outline" onClick={onCancel} disabled={loading}>
            {cancelLabel ?? t('common.action.cancel')}
          </Button>
          <Button
            variant={tone === 'danger' ? 'danger' : 'primary'}
            onClick={onConfirm}
            loading={loading}
          >
            {confirmLabel ?? t('common.action.confirm')}
          </Button>
        </>
      }
    >
      {message && <p className="text-base text-body">{message}</p>}
      {children}
    </Modal>
  );
}
