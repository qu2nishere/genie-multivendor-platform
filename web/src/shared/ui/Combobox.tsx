import { useCallback, useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { useFloating } from '@/shared/hooks/useFloating';
import { cn } from '@/shared/lib/cn';
import { Icon, type IconName } from './icon/Icon';

export interface ComboOption {
  key: string | number;
  label: ReactNode;
  selected?: boolean;
  onPick: () => void;
  /** Dòng thao tác ở cuối danh sách ("Tạo thương hiệu…"), không phải một giá trị có sẵn. */
  action?: IconName;
  disabled?: boolean;
  /** Chờ `onPick` làm xong rồi nơi gọi tự đóng (vd. đang tạo mới trên máy chủ). */
  keepOpen?: boolean;
}

export interface ComboboxProps {
  value: string;
  onChange: (text: string) => void;
  options: ComboOption[];
  open: boolean;
  onOpenChange: (open: boolean) => void;
  id?: string;
  'aria-label'?: string;
  placeholder?: string;
  disabled?: boolean;
  inputClassName?: string;
}

/**
 * Ô gõ kèm danh sách gợi ý: vẫn gõ tự do được. ↑ ↓ di chuyển, Enter chọn, Esc đóng (plan 2026-12-23 U01.05).
 * Con trỏ luôn ở ô nhập; danh sách vẽ vào <body> như `Select`.
 */
export function Combobox({
  value,
  onChange,
  options,
  open,
  onOpenChange,
  id,
  'aria-label': ariaLabel,
  placeholder,
  disabled,
  inputClassName,
}: ComboboxProps) {
  const input = useRef<HTMLInputElement>(null);
  const listId = useId();
  const [active, setActive] = useState(-1);
  const shown = open && !disabled && options.length > 0;
  const close = useCallback(() => onOpenChange(false), [onOpenChange]);
  const { panel, style } = useFloating<HTMLUListElement>({
    open: shown,
    onClose: close,
    anchor: input,
    matchWidth: true,
    maxHeight: 240,
  });
  useEffect(() => setActive(-1), [value, open]);

  const pick = (o: ComboOption | undefined) => {
    if (!o || o.disabled) return;
    o.onPick();
    if (!o.keepOpen) close();
  };
  const move = (dir: 1 | -1) => {
    const n = (active < 0 && dir < 0 ? options.length : active) + dir;
    const i = (n + options.length) % options.length;
    setActive(i);
    (panel.current?.children[i] as HTMLElement | undefined)?.scrollIntoView({ block: 'nearest' });
  };

  return (
    <>
      <input
        ref={input}
        id={id}
        value={value}
        disabled={disabled}
        role="combobox"
        aria-label={ariaLabel}
        aria-expanded={shown}
        aria-controls={shown ? listId : undefined}
        aria-autocomplete="list"
        aria-activedescendant={shown && active >= 0 ? `${listId}-${active}` : undefined}
        autoComplete="off"
        placeholder={placeholder}
        onChange={(e) => {
          onChange(e.target.value);
          onOpenChange(true);
        }}
        onFocus={() => onOpenChange(true)}
        onClick={() => onOpenChange(true)}
        onKeyDown={(e) => {
          if (e.key === 'Tab') close();
          if ((e.key === 'ArrowDown' || e.key === 'ArrowUp') && options.length > 0) {
            e.preventDefault();
            if (shown) move(e.key === 'ArrowDown' ? 1 : -1);
            else onOpenChange(true);
          }
          if (e.key === 'Enter' && shown && active >= 0) {
            e.preventDefault(); // không gửi form khi đang chọn gợi ý
            pick(options[active]);
          }
        }}
        className={inputClassName}
      />
      {shown &&
        createPortal(
          <ul
            ref={panel}
            id={listId}
            role="listbox"
            aria-label={ariaLabel ?? placeholder}
            style={style}
            className="z-popover overflow-y-auto m-0 p-0 list-none bg-surface-card border border-solid border-line rounded-md shadow-lg"
          >
            {options.map((o, i) => (
              <li
                key={o.key}
                id={`${listId}-${i}`}
                role="option"
                aria-selected={!!o.selected}
                aria-disabled={o.disabled || undefined}
                onMouseEnter={() => setActive(i)}
                onMouseDown={(e) => e.preventDefault()} // giữ con trỏ ở ô nhập
                onClick={() => pick(o)}
                className={cn(
                  'flex items-center gap-[7px] px-3.5 py-[9px] cursor-pointer text-left text-sm',
                  o.action
                    ? 'border-0 border-t border-solid border-line-subtle font-semibold text-brand-600'
                    : 'text-body',
                  i === active && 'bg-gray-50',
                  o.disabled && 'opacity-[.45] cursor-not-allowed',
                )}
              >
                {o.action && <Icon name={o.action} size={14} />}
                <span className="flex-1 min-w-0">{o.label}</span>
                {o.selected && <Icon name="check" size={14} className="text-brand-600" />}
              </li>
            ))}
          </ul>,
          document.body,
        )}
    </>
  );
}
