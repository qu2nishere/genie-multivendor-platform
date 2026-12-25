package com.genie.payment.sepay.domain;

/**
 * Loại đối tượng một giao dịch ngân hàng đã khớp: thanh toán VietQR (C3), đối soát COD (C4), hoàn tiền (C8), rút tiền (C9),
 * hoàn khoản trả trùng / trả trễ {@code TRDP} (V44), phiếu tất toán (V45).
 */
public enum BankTransferMatchType { PAYMENT, COD_REMITTANCE, REFUND, WITHDRAWAL, CUSTOMER_REFUND, SETTLEMENT }
