import { useId, type ComponentPropsWithRef, type ReactNode } from 'react';
import { cn } from '@/shared/lib/cn';
import { Field, inputClass } from './Field';
import { Icon } from './icon/Icon';

// Ô ngày dùng chung (plan 2026-12-23 U03.01): vẫn là ô của trình duyệt bên trong, thống nhất khung nhãn / lỗi / `min` /
// `max`. Trình duyệt chỉ GỢI Ý theo `min`, `max` (vẫn gõ tay được) nên form phải kiểm lại bằng zod. Giá trị là chuỗi
// không múi giờ — đổi sang ISO bằng `shared/lib/vnDate`.

type Native = Omit<ComponentPropsWithRef<'input'>, 'type'>;

export interface DateFieldProps extends Native {
  label?: ReactNode;
  hint?: ReactNode;
  error?: ReactNode;
  wrapperClassName?: string;
}

const box = 'px-3 min-w-0';

function Base({
  type,
  label,
  hint,
  error,
  id,
  required,
  className,
  wrapperClassName,
  ...rest
}: DateFieldProps & { type: 'date' | 'datetime-local' }) {
  return (
    <Field
      label={label}
      hint={hint}
      error={error}
      id={id}
      required={required}
      className={cn('min-w-0', wrapperClassName)}
    >
      {({ id: fid, describedBy, invalid }) => (
        <input
          {...rest}
          id={fid}
          type={type}
          required={required}
          aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
          className={inputClass(invalid, cn(box, className))}
        />
      )}
    </Field>
  );
}

/** Ô chọn ngày — giá trị "YYYY-MM-DD". */
export const DateField = (p: DateFieldProps) => <Base {...p} type="date" />;

/** Ô chọn ngày giờ — giá trị "YYYY-MM-DDTHH:mm" (giờ Việt Nam). */
export const DateTimeField = (p: DateFieldProps) => <Base {...p} type="datetime-local" />;

export interface DateRangeEnd extends Native {
  label: string;
  /** Đầu này đang sai → viền đỏ (câu lỗi chung ở `error`). */
  invalid?: boolean;
}

export interface DateRangeFieldProps {
  label?: ReactNode;
  start: DateRangeEnd;
  end: DateRangeEnd;
  /** Chọn cả giờ. */
  time?: boolean;
  hint?: ReactNode;
  error?: ReactNode;
  /** Thanh công cụ: từ 640 px trở lên nhãn từng đầu chỉ dành cho trình đọc màn hình. */
  compact?: boolean;
  className?: string;
}

/** Khoảng ngày "từ → đến": hai ô cạnh nhau, xếp dọc ở khổ hẹp; một câu lỗi chung. */
export function DateRangeField({
  label,
  start,
  end,
  time = false,
  hint,
  error,
  compact = false,
  className,
}: DateRangeFieldProps) {
  const uid = useId().replace(/:/g, '');
  const msgId = `dr${uid}-msg`;
  const one = (
    key: 'start' | 'end',
    { label: name, invalid, className: cls, ...p }: DateRangeEnd,
  ) => {
    const id = p.id ?? `dr${uid}-${key}`;
    const bad = invalid ?? Boolean(error);
    return (
      <div className="flex-1 min-w-0 flex flex-col gap-1">
        <label
          htmlFor={id}
          className={cn('text-xs font-medium leading-snug text-muted', compact && 'sm:sr-only')}
        >
          {name}
        </label>
        <input
          {...p}
          id={id}
          type={time ? 'datetime-local' : 'date'}
          aria-invalid={bad || undefined}
          aria-describedby={error || hint ? msgId : undefined}
          className={inputClass(bad, cn(box, cls))}
        />
      </div>
    );
  };
  return (
    <fieldset className={cn('border-0 p-0 m-0 min-w-0', className)}>
      {label && <legend className="p-0 mb-1.5 font-semibold text-sm text-strong">{label}</legend>}
      <div className="flex items-end gap-2.5 max-sm:flex-col max-sm:items-stretch">
        {one('start', start)}
        <span className="flex-none mb-[14px] text-subtle max-sm:hidden">
          <Icon name="arrow-right" size={16} />
        </span>
        {one('end', end)}
      </div>
      {error ? (
        <p
          id={msgId}
          role="alert"
          className="m-0 mt-1.5 flex items-center gap-1 text-xs leading-snug text-red-600"
        >
          <Icon name="circle-alert" size={13} />
          {error}
        </p>
      ) : (
        hint && (
          <p id={msgId} className="m-0 mt-1.5 text-xs leading-snug text-muted">
            {hint}
          </p>
        )
      )}
    </fieldset>
  );
}
