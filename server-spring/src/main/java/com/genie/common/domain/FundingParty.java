package com.genie.common.domain;

/**
 * Bên tài trợ — Voucher.sponsorType, OrderDiscount.fundedBy (ENTITY.md Phụ lục A, nhóm 4).
 * CO_SPONSOR: không dùng nữa (policy mục 3 — sàn chịu 100%), giữ để đọc dữ liệu cũ.
 */
public enum FundingParty {
    PLATFORM, VENDOR, CO_SPONSOR
}
