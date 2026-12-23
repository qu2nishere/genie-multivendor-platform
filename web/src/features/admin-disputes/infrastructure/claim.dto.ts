// DTO snake_case (API_SPEC 11.19) — cùng hình kho mock dùng chung.
import type { MockCarrierClaim } from '@/shared/api/mock/admin';

export type CarrierClaimRowDto = Pick<MockCarrierClaim, 'claim' | 'order' | 'tracking_code'>;
export type CarrierClaimDetailDto = MockCarrierClaim;
