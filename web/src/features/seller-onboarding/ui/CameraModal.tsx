// Chụp ảnh chân dung bằng camera (prototype Onboarding.jsx CameraModal) — plan G11.38, 2026-12-24 SL04: `getUserMedia`,
// ba gợi ý chụp cho rõ, xem trước rồi mới dùng. Hệ thống chỉ so mặt trên MỘT ảnh, không kiểm được người thật trước máy
// quay, nên màn này không nói như vậy. Trình duyệt chặn / không có camera → báo lỗi và gợi ý tải ảnh lên.
import { useEffect, useRef, useState } from 'react';
import { useT } from '@/shared/hooks/useT';
import { cn } from '@/shared/lib/cn';
import { Button, Icon, Modal, ModalCancel } from '@/shared/ui';

const TIPS = ['frame', 'light', 'level'] as const;

export function CameraModal({
  onClose,
  onShot,
}: {
  onClose: () => void;
  onShot: (f: File) => void;
}) {
  const { t } = useT();
  const video = useRef<HTMLVideoElement>(null);
  const [err, setErr] = useState<'denied' | 'none' | null>(null);
  const [ready, setReady] = useState(false);
  const [shot, setShot] = useState<{ file: File; url: string } | null>(null);

  useEffect(() => {
    let stream: MediaStream | null = null;
    let alive = true;
    if (!navigator.mediaDevices?.getUserMedia) {
      setErr('none');
      return undefined;
    }
    navigator.mediaDevices
      .getUserMedia({ video: { facingMode: 'user' }, audio: false })
      .then((s) => {
        if (!alive) return s.getTracks().forEach((x) => x.stop());
        stream = s;
        if (video.current) video.current.srcObject = s;
        setReady(true);
      })
      .catch((e: unknown) =>
        setErr(e instanceof DOMException && e.name === 'NotFoundError' ? 'none' : 'denied'),
      );
    return () => {
      alive = false;
      stream?.getTracks().forEach((x) => x.stop());
    };
  }, []);

  useEffect(
    () => () => {
      if (shot) URL.revokeObjectURL(shot.url);
    },
    [shot],
  );

  const capture = () => {
    const v = video.current;
    if (!v) return;
    const c = document.createElement('canvas');
    c.width = v.videoWidth;
    c.height = v.videoHeight;
    c.getContext('2d')?.drawImage(v, 0, 0);
    c.toBlob(
      (b) => {
        if (!b) return;
        const file = new File([b], 'selfie.jpg', { type: 'image/jpeg' });
        setShot({ file, url: URL.createObjectURL(b) });
      },
      'image/jpeg',
      0.92,
    );
  };

  return (
    <Modal
      open
      onClose={onClose}
      width={520}
      title={t('seller-onboarding.kyc.camera.title')}
      footer={
        <>
          <ModalCancel />
          {shot ? (
            <>
              <Button variant="secondary" iconLeft="camera" onClick={() => setShot(null)}>
                {t('seller-onboarding.kyc.camera.retake')}
              </Button>
              <Button iconLeft="check" onClick={() => onShot(shot.file)}>
                {t('seller-onboarding.kyc.camera.use')}
              </Button>
            </>
          ) : (
            <Button iconLeft="camera" disabled={!!err || !ready} onClick={capture}>
              {t('seller-onboarding.kyc.camera.shoot')}
            </Button>
          )}
        </>
      }
    >
      {err ? (
        <p className="m-0 flex gap-2 items-start text-red-600 text-sm" role="alert">
          <Icon name="circle-alert" size={16} className="flex-none mt-0.5" />
          {t(`seller-onboarding.kyc.camera.err_${err}`)}
        </p>
      ) : (
        <div>
          <video
            ref={video}
            autoPlay
            playsInline
            muted
            aria-label={t('seller-onboarding.kyc.camera.preview')}
            className={cn(
              'w-full rounded-md bg-ink-900 aspect-[4/3] object-cover -scale-x-100',
              shot && 'hidden',
            )}
          />
          {shot && (
            <img
              src={shot.url}
              alt={t('seller-onboarding.kyc.camera.shot_alt')}
              className="w-full rounded-md bg-ink-900 aspect-[4/3] object-cover"
            />
          )}
          <p className="m-0 mt-2.5 text-sm font-semibold text-strong" role="status">
            {t(shot ? 'seller-onboarding.kyc.camera.check' : 'seller-onboarding.kyc.camera.tips')}
          </p>
          <ul className="m-0 mt-1 list-disc pl-5 text-sm text-body">
            {TIPS.map((k) => (
              <li key={k}>{t(`seller-onboarding.kyc.camera.tip_${k}`)}</li>
            ))}
          </ul>
        </div>
      )}
    </Modal>
  );
}
