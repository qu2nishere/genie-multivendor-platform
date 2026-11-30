package com.genie.payment.sepay.domain;

/** MATCHED = đã khớp nghiệp vụ; UNMATCHED = chờ Staff xử lý tay; IGNORED = trùng / không liên quan (ENTITY 6.9). */
public enum BankTransactionStatus { MATCHED, UNMATCHED, IGNORED }
