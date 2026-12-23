package com.genie.payment.ledger.domain;

/**
 * Danh mục tài khoản kế toán của sổ cái — {@code financial_ledger.account} lưu tên giá trị (ENTITY 6.7 f; plan C3 D13).
 * Số dư lũy kế mỗi tài khoản tính theo Nợ − Có.
 */
public enum LedgerAccount {
    /** Tiền khách trả qua VNPay, cổng chưa chuyển về tài khoản sàn. */
    GATEWAY_CLEARING,
    /** Tiền đã vào tài khoản ngân hàng của sàn (VietQR qua SePay, COD hãng chuyển về). */
    BANK,
    /** Tiền thu hộ COD hãng vận chuyển đang giữ. */
    COD_RECEIVABLE,
    /** Nợ phải trả trong ký quỹ — tiền hàng của shop chưa giải ngân. */
    ESCROW_LIABILITY,
    /** Số dư ví shop (nợ phải trả shop, chờ rút). */
    VENDOR_PAYABLE,
    /** Doanh thu hoa hồng. */
    COMMISSION_REVENUE,
    /** Phí vận chuyển phải trả hãng. */
    SHIPPING_PAYABLE,
    /** Chi phí sàn tài trợ: voucher sàn, freeship, Điểm. */
    MARKETING_EXPENSE,
    /** Phí cổng thanh toán sàn chịu. */
    GATEWAY_FEE_EXPENSE,
    /** Tiền phải hoàn cho khách (C8). */
    CUSTOMER_REFUND_PAYABLE,
    /** Sàn ứng hoàn cho khách khi lỗi do hãng vận chuyển — khoản phải đòi hãng (C8 D14 {@code CARRIER_FAULT}). */
    CARRIER_CLAIM_RECEIVABLE,
    /** Shop còn nợ sàn: phí ship trả hàng mà ký quỹ và ví không đủ trả (V40 — {@code vendor_debts}). */
    VENDOR_RECEIVABLE,
    /** Phần sàn chịu khi hãng đền thiếu (Nợ); hãng đền dư ghi Có (V45 — policy 9.4). */
    CARRIER_LOSS_EXPENSE
}
