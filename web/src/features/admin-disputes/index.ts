// API công khai của feature "admin-disputes" — phân xử trả hàng / hoàn tiền (/admin/refunds).
export type { Dispute, DisputeStatus, DisputeOutcome } from './domain/dispute.types';
export { default as RefundsPage } from './ui/RefundsPage';
export { default as CarrierClaimsPage } from './ui/CarrierClaimsPage';
export type { CarrierClaim, ClaimStatus } from './domain/claim.types';
export { useOpenCarrierClaims } from './application/useCarrierClaims';
