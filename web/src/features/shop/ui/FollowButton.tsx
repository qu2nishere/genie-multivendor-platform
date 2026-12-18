// Nút Theo dõi / Đang theo dõi (prototype ProductDetail.jsx, Shop.jsx) — bỏ theo dõi cần xác nhận,
// khách → nhắc đăng nhập. Cần nằm trong <Providers> (TanStack Query).
import { useStore } from '@nanostores/react';
import { useState } from 'react';
import { requireLogin } from '@/features/auth';
import { openChatWidget } from '@/features/chat';
import { errorMessage, isApiError } from '@/shared/api/errors';
import { $session } from '@/shared/auth/session';
import { useT } from '@/shared/hooks/useT';
import { Button, ConfirmDialog, toast, type ButtonVariant } from '@/shared/ui';
import { useFollowedShopIds, useSetFollow } from '../application/useFollow';

export interface FollowButtonProps {
  shopId: number;
  shopName: string;
  /** Kiểu nút khi đang theo dõi (trang sản phẩm: subtle; trang shop: outline). */
  followingVariant?: ButtonVariant;
}

export function FollowButton({ shopId, shopName, followingVariant = 'subtle' }: FollowButtonProps) {
  const { t } = useT();
  const session = useStore($session);
  const authed = session.status === 'authenticated';
  const followed = useFollowedShopIds(authed);
  const mutate = useSetFollow();
  const [confirm, setConfirm] = useState(false);
  const following = authed && !!followed.data?.includes(shopId);

  const set = (on: boolean) =>
    mutate.mutate(
      { shopId, on },
      {
        onSuccess: () => {
          setConfirm(false);
          toast.info(
            on
              ? t('shop.follow.done', { shop: shopName })
              : t('shop.follow.undone', { shop: shopName }),
          );
        },
        onError: (e) =>
          toast.error(
            // 404: shop vừa bị khóa / ngừng hoạt động
            isApiError(e) && e.status === 404 ? t('shop.follow.gone') : errorMessage(e, t),
          ),
      },
    );

  return (
    <>
      <Button
        variant={following ? followingVariant : 'secondary'}
        iconLeft={following ? 'check' : 'plus'}
        loading={mutate.isPending && !confirm}
        aria-pressed={following}
        onClick={() => {
          if (!authed) requireLogin();
          else if (following) setConfirm(true);
          else set(true);
        }}
      >
        {following ? t('common.action.following') : t('common.action.follow')}
      </Button>
      <ConfirmDialog
        open={confirm}
        tone="danger"
        title={t('shop.follow.confirm_title')}
        message={t('shop.follow.confirm_text', { shop: shopName })}
        confirmLabel={t('shop.follow.confirm')}
        cancelLabel={t('shop.follow.cancel')}
        loading={mutate.isPending}
        onConfirm={() => set(false)}
        onCancel={() => setConfirm(false)}
      />
    </>
  );
}

/** Nút "Chat ngay" — mở trực tiếp khung chat nổi góc phải đúng shop (kèm sản phẩm nếu có); khách bị nhắc đăng nhập. */
export function ChatButton({
  shopId,
  productId,
  variant = 'ghost',
}: {
  shopId: number;
  productId?: number;
  variant?: ButtonVariant;
}) {
  const { t } = useT();
  const session = useStore($session);
  return (
    <Button
      type="button"
      variant={variant}
      iconLeft="message-circle"
      onClick={() => {
        if (session.status !== 'authenticated') {
          requireLogin();
          return;
        }
        openChatWidget({ shopId, productId });
      }}
    >
      {t('shop.strip.chat')}
    </Button>
  );
}
