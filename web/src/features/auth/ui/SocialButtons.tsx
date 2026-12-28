// Đăng nhập Google / Zalo (prototype auth SocialButton, SsoDialog) — plan G09.10, A14.10.
// Thật: đánh dấu nhà cung cấp (sessionStorage) rồi chuyển sang GET /auth/oauth/{provider}/authorize → trang
// /auth/oauth-callback hoàn tất. Mock: hộp "Tiếp tục với …" (mô phỏng) rồi đăng nhập luôn (Zalo: sang bước nhập email).
import { useId, useState } from 'react';
import { errorMessage } from '@/shared/api/errors';
import { markOAuthIntent } from '@/shared/auth/oauth-intent';
import { isMocked } from '@/shared/config/env';
import { env } from '@/shared/config/env';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { Button, Modal, ModalCancel, SocialLogo, toast } from '@/shared/ui';
import { completeLogin } from './completeLogin';
import type { SocialProvider } from '../domain/auth.types';
import { finishOAuth, oauthStartUrl } from '../application/useAuth';

const USE_MOCK = isMocked('auth');

export const SOCIAL_LABEL: Record<SocialProvider, string> = { google: 'Google', zalo: 'Zalo' };
const PROVIDERS: SocialProvider[] = ['google', 'zalo'];
/** Chưa mở cho người dùng: nút mờ, không bấm được. Mở lại thì bỏ khỏi danh sách này. */
const COMING_SOON: SocialProvider[] = ['zalo'];

export function SocialButtons({ next }: { next: string | null }) {
  const { t } = useT();
  const tipId = useId();
  const [sso, setSso] = useState<SocialProvider | null>(null);
  const [busy, setBusy] = useState(false);

  const pick = (p: SocialProvider) => {
    if (USE_MOCK) {
      setSso(p);
      return;
    }
    // state / nonce / PKCE do backend sinh; `next` backend giữ trong state; callback cố định → nhớ nhà cung cấp
    markOAuthIntent(p);
    window.location.assign(oauthStartUrl(p, env.PUBLIC_API_URL, next));
  };

  const continueMock = async () => {
    if (!sso) return;
    setBusy(true);
    try {
      const r = await finishOAuth(sso, 'mock-code', 'mock-state');
      if (r.result === 'SIGNUP_REQUIRED') {
        // mô phỏng: trang callback hỏi email
        markOAuthIntent(sso);
        window.location.assign('/auth/oauth-callback?code=mock-code&state=mock-state');
        return;
      }
      await completeLogin(r.session, next);
    } catch (e) {
      toast.error(errorMessage(e, t));
      setBusy(false);
    }
  };

  return (
    <>
      <div className="flex gap-2.5">
        {PROVIDERS.map((p) => {
          const soon = COMING_SOON.includes(p);
          return (
            <div key={p} className="group relative flex flex-1">
              {/* aria-disabled thay cho disabled: vẫn nhận Tab / chạm để đọc được lý do */}
              <button
                type="button"
                aria-disabled={soon || undefined}
                aria-describedby={soon ? `${tipId}-${p}` : undefined}
                onClick={soon ? undefined : () => pick(p)}
                className={cn(
                  'inline-flex h-[46px] flex-1 items-center justify-center gap-[9px] rounded-md border-[1.5px] border-solid border-line bg-surface-card text-sm font-semibold text-strong focus-visible:outline-none focus-visible:shadow-focus',
                  soon
                    ? 'cursor-not-allowed opacity-[.45]'
                    : 'cursor-pointer hover:border-line-strong',
                )}
              >
                <SocialLogo provider={p} size={24} />
                {SOCIAL_LABEL[p]}
              </button>
              {soon && (
                <span
                  id={`${tipId}-${p}`}
                  role="tooltip"
                  className="pointer-events-none invisible absolute bottom-full right-0 z-popover mb-2 whitespace-nowrap rounded-md border border-solid border-line-subtle bg-surface-card px-3 py-2 text-xs text-body shadow-lg group-focus-within:visible group-hover:visible"
                >
                  {t('auth.social.coming_soon')}
                </span>
              )}
            </div>
          );
        })}
      </div>
      <Modal
        open={sso !== null}
        onClose={() => setSso(null)}
        width={400}
        title={sso ? t('auth.social.title', { provider: SOCIAL_LABEL[sso] }) : ''}
        footer={
          <>
            <ModalCancel />
            <Button loading={busy} onClick={() => void continueMock()}>
              {t('auth.social.continue')}
            </Button>
          </>
        }
      >
        <p className="m-0 text-base leading-normal text-body">
          {sso &&
            (sso === 'zalo'
              ? t('auth.social.text_zalo')
              : t('auth.social.text', {
                  provider: SOCIAL_LABEL[sso],
                  email: 'mai.tran@gmail.com',
                }))}
        </p>
      </Modal>
    </>
  );
}
