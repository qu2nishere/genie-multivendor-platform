// Khung chat nổi góc phải mọi trang storefront (prototype ChatWidget.jsx) — plan G10.63, client:only:
// nút mở (số tin chưa đọc), hộp thư nhiều shop → luồng tin theo shop. Khách bấm thì nhắc đăng nhập.
// Trên trang /chat (bản toàn trang) không hiện.
import { useStore } from '@nanostores/react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { requireLogin } from '@/features/auth';
import { listProductsByIds } from '@/features/product';
import { errorMessage } from '@/shared/api/errors';
import { $session, isInternalUser } from '@/shared/auth/session';
import { useT } from '@/shared/hooks/useT';
import { Providers } from '@/shared/providers/Providers';
import { Icon, Seal, Spinner, toast } from '@/shared/ui';
import {
  $chatOpenRequest,
  CHAT_OPEN_EVENT,
  clearChatOpenRequest,
  type ChatOpenRequest,
  type ChatProductAttachment,
} from '../application/chatWidget.store';
import { useConversations, useOpenConversation } from '../application/useChat';
import { sortConversations } from '../domain/chat.rules';
import type { Conversation } from '../domain/chat.types';
import { ConversationList, presenceText, Thread } from './ChatParts';

const hdrBtn =
  'w-[30px] h-[30px] rounded-md border-0 bg-transparent text-inverse cursor-pointer grid place-items-center flex-none hover:bg-white/10';

const attachmentKey = (p: Pick<ChatProductAttachment, 'id' | 'variantId'>) =>
  `${p.id}|${p.variantId ?? ''}`;

function dedupeProducts(list: ChatProductAttachment[]): ChatProductAttachment[] {
  const seen = new Set<string>();
  const out: ChatProductAttachment[] = [];
  for (const p of list) {
    const k = attachmentKey(p);
    if (seen.has(k)) continue;
    seen.add(k);
    out.push(p);
  }
  return out;
}

function Widget() {
  const { t, locale } = useT();
  const session = useStore($session);
  const authed = session.status === 'authenticated';
  // tài khoản nội bộ chỉ xem storefront — không có chat (plan 2026-11-26 chat D5)
  const internal = authed && isInternalUser(session.user);
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState<Conversation | null>(null);
  const [opening, setOpening] = useState(false);
  const [responseLine, setResponseLine] = useState<string | null>(null);
  const [attachments, setAttachments] = useState<ChatProductAttachment[]>([]);
  const { items: loaded, first, more } = useConversations(authed && !internal);
  const openConv = useOpenConversation();
  const items = sortConversations(loaded ?? []);
  const itemsRef = useRef(items);
  itemsRef.current = items;
  const unread = first?.unreadTotal ?? 0;
  const lastSeq = useRef(0);

  const closeWidget = useCallback(() => {
    setOpen(false);
    setActive(null);
    setOpening(false);
    setResponseLine(null);
    setAttachments([]);
  }, []);

  const handleOpenRequest = useCallback(
    (req: ChatOpenRequest) => {
      if (req.seq === lastSeq.current) return;
      lastSeq.current = req.seq;
      clearChatOpenRequest();
      const s = $session.get();
      if (s.status === 'authenticated' && isInternalUser(s.user)) return;
      if (s.status !== 'authenticated') {
        requireLogin();
        return;
      }
      setOpen(true);
      setResponseLine(null);
      const existing = itemsRef.current.find((c) => c.shop.id === req.shopId) ?? null;
      if (existing) {
        setActive(existing);
        setOpening(false);
      } else {
        setActive(null);
        setOpening(true);
      }
      if (req.products && req.products.length > 0) {
        setAttachments(dedupeProducts(req.products));
      } else if (req.productId) {
        setAttachments([]);
        const pid = req.productId;
        void listProductsByIds([pid])
          .then(([p]) => {
            if (p)
              setAttachments([
                { id: p.id, slug: p.slug, name: p.title, image: p.image, price: p.price },
              ]);
          })
          .catch(() => {});
      } else {
        setAttachments([]);
      }
      openConv.mutate(req.shopId, {
        onSuccess: (r) => {
          setActive(r.conversation);
          setOpening(false);
          if (r.responseRate != null) {
            setResponseLine(
              r.avgResponseMinutes != null
                ? t('chat.response', { rate: r.responseRate, minutes: r.avgResponseMinutes })
                : t('chat.response_rate', { rate: r.responseRate }),
            );
          }
        },
        onError: (e) => {
          setOpening(false);
          toast.error(errorMessage(e, t));
        },
      });
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps -- openConv.mutate & t ổn định
    [t],
  );

  // Lắng nghe cả CustomEvent trên window (chống tách bundle giữa các island Astro) lẫn atom ban đầu
  useEffect(() => {
    const pending = $chatOpenRequest.get();
    if (pending) handleOpenRequest(pending);
    const onEvent = (e: Event) => {
      const detail = (e as CustomEvent<ChatOpenRequest>).detail;
      if (detail) handleOpenRequest(detail);
    };
    window.addEventListener(CHAT_OPEN_EVENT, onEvent);
    return () => window.removeEventListener(CHAT_OPEN_EVENT, onEvent);
  }, [handleOpenRequest]);

  const cur = active ? (items.find((c) => c.id === active.id) ?? active) : null;

  if (internal) return null;
  return (
    <div className="tr-chatdock fixed right-5 bottom-5 z-[850] font-sans">
      {open && authed && (
        <div
          role="dialog"
          aria-label={t('chat.title')}
          className="absolute right-0 bottom-[76px] w-[348px] max-w-[calc(100vw-24px)] h-[496px] max-h-[calc(100vh-120px)] bg-surface-page rounded-lg shadow-xl flex flex-col overflow-hidden border border-solid border-line-subtle"
        >
          {cur ? (
            <>
              <div className="flex items-center gap-[9px] px-3 py-2.5 bg-brand-900 text-inverse flex-none">
                <button
                  type="button"
                  className={hdrBtn}
                  aria-label={t('common.action.back')}
                  onClick={() => {
                    setActive(null);
                    setResponseLine(null);
                    setAttachments([]);
                  }}
                >
                  <Icon name="arrow-left" size={19} />
                </button>
                <Seal id={cur.shop.id} name={cur.shop.name} size={36} />
                <div className="flex-1 min-w-0">
                  <div className="font-bold text-sm truncate">{cur.shop.name}</div>
                  <div className="text-[11px] opacity-85">
                    {presenceText(t, locale, cur.shop.online, cur.shop.lastActiveAt)}
                  </div>
                </div>
                <a
                  href={`/chat?shop=${cur.shop.id}`}
                  className={hdrBtn}
                  aria-label={t('chat.open_full')}
                >
                  <Icon name="external-link" size={16} />
                </a>
                <button
                  type="button"
                  className={hdrBtn}
                  aria-label={t('common.action.close')}
                  onClick={closeWidget}
                >
                  <Icon name="x" size={18} />
                </button>
              </div>
              <Thread
                key={cur.id}
                conversation={cur}
                responseLine={responseLine}
                compact
                attachments={attachments}
                onDismissAttachment={(k) =>
                  setAttachments((prev) => prev.filter((p) => attachmentKey(p) !== k))
                }
                onClearAttachments={() => setAttachments([])}
              />
            </>
          ) : (
            <>
              <div className="flex items-center gap-2.5 px-3.5 py-[13px] bg-brand-900 text-inverse flex-none">
                <Icon name="message-circle" size={20} />
                <span className="font-bold text-[15px] flex-1">{t('chat.title')}</span>
                <button
                  type="button"
                  className={hdrBtn}
                  aria-label={t('common.action.close')}
                  onClick={closeWidget}
                >
                  <Icon name="x" size={18} />
                </button>
              </div>
              <div className="flex-1 overflow-y-auto bg-surface-card">
                {opening ? (
                  <div className="h-full grid place-items-center">
                    <Spinner />
                  </div>
                ) : (
                  <ConversationList
                    more={more}
                    items={items}
                    onOpen={(c) => {
                      setActive(c);
                      setResponseLine(null);
                      setAttachments([]);
                    }}
                  />
                )}
              </div>
            </>
          )}
        </div>
      )}
      <button
        type="button"
        onClick={() => {
          if (!authed) return requireLogin();
          if (open) closeWidget();
          else setOpen(true);
        }}
        aria-expanded={open}
        aria-label={
          !open && unread > 0 ? t('chat.launcher_unread', { count: unread }) : t('chat.launcher')
        }
        className="relative w-[50px] h-[50px] rounded-full border-0 bg-brand-900 text-inverse cursor-pointer grid place-items-center shadow-[0_0_0_3px_var(--surface-card),var(--shadow-lg)] transition-transform hover:-translate-y-0.5 hover:bg-brand-800"
      >
        <Icon name={open ? 'chevron-down' : 'message-circle'} size={26} />
        {!open && unread > 0 && (
          <span className="absolute -top-0.5 -right-0.5 min-w-5 h-5 rounded-[10px] bg-accent text-accent-on font-bold text-[11px] grid place-items-center px-[5px] border-2 border-solid border-surface-card">
            {unread}
          </span>
        )}
      </button>
    </div>
  );
}

export default function ChatWidget() {
  return (
    <Providers>
      <Widget />
    </Providers>
  );
}
