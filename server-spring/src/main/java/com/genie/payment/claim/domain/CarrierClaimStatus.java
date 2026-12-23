package com.genie.payment.claim.domain;

/** ← CarrierClaim.status (ENTITY Phụ lục A, V43): PENDING_REVIEW → OPEN → SETTLED | WRITTEN_OFF; PENDING_REVIEW → DISMISSED. */
public enum CarrierClaimStatus { PENDING_REVIEW, OPEN, SETTLED, WRITTEN_OFF, DISMISSED }
