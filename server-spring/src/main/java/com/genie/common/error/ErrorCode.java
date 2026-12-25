package com.genie.common.error;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi {@code GNE-<MIỀN>-<HTTP><STT>} — danh mục đầy đủ ở Document_Vi 3.7.1 / API_SPEC 15; thêm mã mới thì thêm vào
 * danh mục, vào {@code web/src/shared/api/error-codes.ts} và khóa {@code errors.GNE-*} ở vi.json / en.json.
 * Thông điệp mặc định tiếng Việt — client hiển thị theo khóa i18n của mã.
 */
public enum ErrorCode {

    // ===== Chung =====
    VALIDATION_FAILED("GNE-VAL-4220", HttpStatus.UNPROCESSABLE_ENTITY, "Dữ liệu yêu cầu không hợp lệ."),
    RATE_LIMITED("GNE-RAT-4290", HttpStatus.TOO_MANY_REQUESTS, "Bạn thao tác quá nhanh, vui lòng thử lại sau."),
    NOT_FOUND("GNE-SYS-4040", HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên."),
    METHOD_NOT_ALLOWED("GNE-SYS-4050", HttpStatus.METHOD_NOT_ALLOWED, "Phương thức không được hỗ trợ."),
    INTERNAL_ERROR("GNE-SYS-5000", HttpStatus.INTERNAL_SERVER_ERROR, "Hệ thống gặp lỗi, vui lòng thử lại sau."),
    SERVICE_UNAVAILABLE("GNE-SYS-5030", HttpStatus.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại."),
    DB_CONFLICT_RETRY("GNE-DB-5002", HttpStatus.INTERNAL_SERVER_ERROR, "Dữ liệu vừa được thay đổi, vui lòng thử lại."),
    UPLOAD_URL_EXPIRED("GNE-MINIO-5003", HttpStatus.INTERNAL_SERVER_ERROR, "Liên kết tải tệp đã hết hạn."),

    // ===== Bảo mật (LLD 12, API_SPEC 15) =====
    UNAUTHORIZED("GNE-SEC-4010", HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn hoặc không hợp lệ."),
    FORBIDDEN("GNE-SEC-4030", HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này."),
    INVALID_PERMISSION_GRANT("GNE-SEC-4031", HttpStatus.FORBIDDEN, "Thao tác phân quyền không hợp lệ."),

    // ===== AUTH (API_SPEC 2, 3, 15) =====
    OAUTH_INVALID("GNE-AUTH-4001", HttpStatus.BAD_REQUEST, "Phiên đăng nhập mạng xã hội không hợp lệ, vui lòng thử lại."),
    BAD_CREDENTIALS("GNE-AUTH-4011", HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không chính xác."),
    PASSWORD_NOT_SET("GNE-AUTH-4012", HttpStatus.UNAUTHORIZED,
            "Tài khoản đăng nhập bằng Google — dùng Google, đăng nhập bằng mã email hoặc thiết lập mật khẩu."),
    ACCOUNT_SUSPENDED("GNE-AUTH-4031", HttpStatus.FORBIDDEN, "Tài khoản đang bị đình chỉ."),
    OAUTH_EMAIL_UNVERIFIED("GNE-AUTH-4032", HttpStatus.FORBIDDEN, "Email của tài khoản mạng xã hội chưa được xác minh."),
    /**
     * Tài khoản nội bộ STAFF / ADMIN (kể cả nhân viên chờ kích hoạt) không đăng nhập / liên kết bằng Google, Zalo —
     * {@code details.provider} = tên nhà cung cấp. Câu chữ cố ý chung chung để không lộ email đó là tài khoản nội bộ.
     */
    OAUTH_ACCOUNT_UNAVAILABLE("GNE-AUTH-4033", HttpStatus.FORBIDDEN,
            "Tài khoản này hiện không thể tiếp tục với Google, "
                    + "vui lòng chọn tài khoản khác hoặc thử đăng nhập bằng mật khẩu."),
    EMAIL_ALREADY_REGISTERED("GNE-AUTH-4091", HttpStatus.CONFLICT, "Email đã được đăng ký."),
    IDENTITY_ALREADY_LINKED("GNE-AUTH-4092", HttpStatus.CONFLICT, "Tài khoản mạng xã hội này đã gắn với người dùng khác."),
    LAST_LOGIN_METHOD("GNE-AUTH-4093", HttpStatus.CONFLICT, "Không thể gỡ cách đăng nhập duy nhất."),
    NEW_EMAIL_TAKEN("GNE-AUTH-4094", HttpStatus.CONFLICT, "Email mới đã thuộc tài khoản khác."),
    PASSWORD_SETUP_REQUIRED("GNE-AUTH-4095", HttpStatus.CONFLICT, "Cần thiết lập mật khẩu trước khi đổi email."),
    ACCOUNT_NOT_LOCKED("GNE-AUTH-4096", HttpStatus.CONFLICT, "Tài khoản không ở trạng thái khóa tạm."),
    CURRENT_SESSION_NOT_REVOCABLE("GNE-AUTH-4097", HttpStatus.CONFLICT, "Dùng đăng xuất để thoát phiên hiện tại."),
    IDENTITY_EMAIL_MISMATCH("GNE-AUTH-4098", HttpStatus.CONFLICT,
            "Vui lòng chọn tài khoản Google có email trùng với email tài khoản Genie."),
    OTP_EXPIRED("GNE-AUTH-4101", HttpStatus.GONE, "Mã OTP đã hết hiệu lực."),
    RESET_TOKEN_EXPIRED("GNE-AUTH-4102", HttpStatus.GONE, "Phiên đặt lại mật khẩu đã hết hạn."),
    INVITATION_EXPIRED("GNE-AUTH-4103", HttpStatus.GONE, "Lời mời đã hết hạn."),
    OTP_TOO_MANY_ATTEMPTS("GNE-AUTH-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Nhập sai mã quá 5 lần."),
    OTP_INVALID("GNE-AUTH-4222", HttpStatus.UNPROCESSABLE_ENTITY, "Mã OTP không đúng."),
    PASSWORD_REUSED("GNE-AUTH-4223", HttpStatus.UNPROCESSABLE_ENTITY, "Mật khẩu mới phải khác mật khẩu hiện tại."),
    EMAIL_UNCHANGED("GNE-AUTH-4224", HttpStatus.UNPROCESSABLE_ENTITY, "Email mới trùng email hiện tại."),
    ACCOUNT_LOCKED("GNE-AUTH-4230", HttpStatus.LOCKED, "Tài khoản đang bị khóa tạm thời."),

    // ===== Người dùng (API_SPEC 3.5, 3.8) =====
    ACTIVE_ORDERS_BLOCK_DELETION("GNE-USR-4091", HttpStatus.CONFLICT, "Còn đơn hàng đang xử lý hoặc tiền chưa rút, chưa thể xóa tài khoản."),
    DEFAULT_ADDRESS_NOT_DELETABLE("GNE-USR-4092", HttpStatus.CONFLICT, "Không thể xóa địa chỉ mặc định."),
    DUPLICATE_ADDRESS("GNE-USR-4093", HttpStatus.CONFLICT, "Địa chỉ này đã có trong sổ địa chỉ."),

    // ===== Quản trị — nhân viên & phân quyền (API_SPEC 11.18, 15 — UC-ADM-01/02/03, plan B1) =====
    STAFF_EMAIL_TAKEN("GNE-ADM-4091", HttpStatus.CONFLICT, "Email đã được sử dụng."),
    STAFF_SELF_OR_LAST_ADMIN("GNE-ADM-4092", HttpStatus.CONFLICT,
            "Không thể thao tác trên chính tài khoản của bạn hoặc Quản trị viên cuối cùng."),
    STAFF_NOT_PENDING("GNE-ADM-4093", HttpStatus.CONFLICT, "Nhân viên này không còn ở trạng thái chờ kích hoạt."),
    STAFF_EMAIL_DOMAIN("GNE-ADM-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Email nhân viên không thuộc tên miền được phép."),

    // ===== Danh mục, thuộc tính & sản phẩm (API_SPEC 5.2, 11.11, 15 — UC-CAT-01, 14, 15: plan B2) =====
    CATEGORY_NOT_FOUND("GNE-CAT-4041", HttpStatus.NOT_FOUND, "Danh mục không tồn tại hoặc đã ẩn."),
    PRODUCT_UNAVAILABLE("GNE-CAT-4042", HttpStatus.NOT_FOUND, "Sản phẩm không còn bán."),
    CATEGORY_DUPLICATE("GNE-CAT-4091", HttpStatus.CONFLICT, "Tên hoặc đường dẫn danh mục đã tồn tại."),
    CATEGORY_NOT_DELETABLE("GNE-CAT-4092", HttpStatus.CONFLICT, "Danh mục còn sản phẩm hoặc danh mục con."),
    ATTRIBUTE_CODE_DUPLICATE("GNE-CAT-4095", HttpStatus.CONFLICT, "Mã thuộc tính đã có trong ngành này."),
    // ----- Đăng bán sản phẩm (API_SPEC 10.5, 10.6, 15 — UC-CAT-09…11, 17: plan C1 D16) -----
    PRODUCT_LOCKED("GNE-CAT-4093", HttpStatus.CONFLICT, "Sản phẩm đang bị Genie khóa."),
    PRODUCT_HAS_OPEN_ORDERS("GNE-CAT-4094", HttpStatus.CONFLICT, "Sản phẩm còn đơn đang xử lý."),
    PRODUCT_UNDER_REVIEW("GNE-CAT-4096", HttpStatus.CONFLICT,
            "Sản phẩm đang chờ duyệt. Bạn chỉ có thể xem thông tin cho tới khi có kết quả."),
    PRODUCT_STATE_CONFLICT("GNE-CAT-4097", HttpStatus.CONFLICT, "Trạng thái hiện tại không cho phép thao tác này."),
    CATEGORY_PROPOSAL_LIMIT("GNE-CAT-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Bạn đã có 5 đề xuất danh mục đang chờ duyệt."),
    PRODUCT_DOCUMENTS_REQUIRED("GNE-CAT-4222", HttpStatus.UNPROCESSABLE_ENTITY, "Ngành hàng này bắt buộc giấy tờ chứng thực."),
    PRODUCT_SPECS_MISSING("GNE-CAT-4223", HttpStatus.UNPROCESSABLE_ENTITY, "Còn thiếu thông số bắt buộc của ngành hàng."),
    PICKUP_ADDRESS_REQUIRED("GNE-CAT-4224", HttpStatus.UNPROCESSABLE_ENTITY,
            "Shop chưa cấu hình kho lấy hàng — vào Cài đặt › Kho lấy hàng trước khi gửi duyệt sản phẩm."),

    // ===== Tương tác — theo dõi shop (API_SPEC 3.11, 15 — UC-SOC-06) =====
    CANNOT_FOLLOW_OWN_SHOP("GNE-SOC-4095", HttpStatus.CONFLICT, "Không thể theo dõi shop của chính mình."),
    // ===== Tương tác — chat (API_SPEC 8, 15 — UC-SOC-01, UC-SOC-02; plan 2026-11-26 chat M02.01) =====
    CHAT_CARD_FORBIDDEN("GNE-SOC-4031", HttpStatus.FORBIDDEN, "Đơn hàng / sản phẩm không thuộc cuộc trò chuyện này."),
    CHAT_OWN_SHOP("GNE-SOC-4096", HttpStatus.CONFLICT, "Không thể nhắn tin với shop của chính mình."),
    // ===== Tương tác — đánh giá (API_SPEC 7.9, 7.10, 10.8, 15 — UC-SOC-03/04/05; plan 2026-11-28 C7 R02.03) =====
    REVIEW_ALREADY_EXISTS("GNE-SOC-4091", HttpStatus.CONFLICT, "Bạn đã đánh giá sản phẩm này trong đơn hàng."),
    REVIEW_ORDER_NOT_COMPLETED("GNE-SOC-4092", HttpStatus.CONFLICT,
            "Bấm “Đã nhận hàng” trước khi đánh giá. Đơn đang trả hàng hoặc đã hủy thì không đánh giá được."),
    REVIEW_ALREADY_REPORTED("GNE-SOC-4093", HttpStatus.CONFLICT, "Bạn đã báo cáo đánh giá này."),
    REVIEW_ALREADY_REPLIED("GNE-SOC-4094", HttpStatus.CONFLICT, "Shop đã phản hồi đánh giá này."),
    REVIEW_REPLY_HAS_PHONE("GNE-SOC-4221", HttpStatus.UNPROCESSABLE_ENTITY,
            "Phản hồi không được chứa số điện thoại."),

    // ===== Mở shop & KYC người bán (API_SPEC 0.9, 9, 10.11, 10.12, 15 — UC-VND-01/02/05/07/21) =====
    SHOP_NOT_VERIFIED("GNE-VND-4031", HttpStatus.FORBIDDEN, "Shop chưa được xác minh danh tính."),
    SHOP_RENAME_TOO_SOON("GNE-VND-4091", HttpStatus.CONFLICT, "Chỉ được đổi tên shop 1 lần trong 30 ngày."),
    VACATION_ORDERS_PENDING("GNE-VND-4092", HttpStatus.CONFLICT, "Còn đơn chưa bàn giao, chưa bật chế độ nghỉ được."),
    SHOP_ALREADY_EXISTS("GNE-VND-4093", HttpStatus.CONFLICT, "Tài khoản đã có shop."),
    SHOP_NAME_TAKEN("GNE-VND-4094", HttpStatus.CONFLICT, "Tên shop đã được dùng."),
    KYC_NOT_EDITABLE("GNE-VND-4095", HttpStatus.CONFLICT, "Hồ sơ xác minh đang được xử lý hoặc đã được duyệt."),
    KYC_REVIEW_ALREADY_REQUESTED("GNE-VND-4096", HttpStatus.CONFLICT, "Bạn đã gửi yêu cầu xem xét hồ sơ."),
    CARRIER_REQUIRED("GNE-VND-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Phải bật ít nhất 1 đơn vị vận chuyển."),
    AUTO_REPLY_EMPTY("GNE-VND-4222", HttpStatus.UNPROCESSABLE_ENTITY, "Bật tự trả lời thì cần có nội dung."),
    KYC_DOCUMENTS_MISSING("GNE-VND-4223", HttpStatus.UNPROCESSABLE_ENTITY, "Hồ sơ xác minh còn thiếu giấy tờ."),
    VACATION_RANGE_INVALID("GNE-VND-4224", HttpStatus.UNPROCESSABLE_ENTITY, "Ngày mở lại của chế độ nghỉ phải trong 30 ngày tới."),
    PAYOUT_PENDING_WITHDRAWAL("GNE-WAL-4091", HttpStatus.CONFLICT, "Còn lệnh rút đang chờ, chưa thể xóa tài khoản nhận tiền."),
    PAYOUT_HOLDER_MISMATCH("GNE-WAL-4222", HttpStatus.UNPROCESSABLE_ENTITY, "Tên chủ tài khoản không khớp với CCCD."),
    SELLER_ORDER_NOT_FOUND("GNE-ORD-4041", HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."),
    SHIPMENT_EXISTS("GNE-LOG-4091", HttpStatus.CONFLICT, "Đơn hàng đã có vận đơn."),
    NO_CARRIER("GNE-LOG-4092", HttpStatus.CONFLICT, "Không có đơn vị vận chuyển phù hợp."),
    CARRIER_CLAIM_INVALID_STEP("GNE-LOG-4093", HttpStatus.CONFLICT,
            "Khoản đòi hãng không ở bước cho phép thao tác này."),
    COD_UNBALANCED("GNE-LOG-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Bảng kê COD chưa cân."),
    CARRIER_FAILED("GNE-LOG-5021", HttpStatus.BAD_GATEWAY, "Hãng vận chuyển chưa phản hồi thành công."),
    GHN_SYNC_FAILED("GNE-LOG-5022", HttpStatus.BAD_GATEWAY, "GHN đang lỗi khi đồng bộ kho lấy hàng. Vui lòng thử lại."),

    // ===== Banner trang chủ (API_SPEC 11.16, 15 — UC-ADM-12) =====
    BANNER_NOT_DELETABLE("GNE-BNR-4091", HttpStatus.CONFLICT, "Không thể xóa banner đang hiển thị hoặc đã lên lịch — hãy tắt trước."),
    BANNER_SLOT_FULL("GNE-BNR-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Vị trí này đã đủ 8 banner đang hiển thị."),
    BANNER_TARGET_FORBIDDEN("GNE-BNR-4222", HttpStatus.UNPROCESSABLE_ENTITY, "Liên kết banner phải là đường dẫn trong sàn."),

    // ===== Thông báo sàn (API_SPEC 11.17, 15 — UC-NOT-05; plan 2026-11-26 thông báo N02.05) =====
    PLATFORM_NOTIFICATION_DISPATCHED("GNE-NOT-4091", HttpStatus.CONFLICT, "Thông báo đã phát, không sửa được."),
    /** {@code details.unknown_emails} khi có email không tồn tại. */
    PLATFORM_NOTIFICATION_RECIPIENTS("GNE-NOT-4221", HttpStatus.UNPROCESSABLE_ENTITY,
            "Danh sách người nhận rỗng hoặc có email không tồn tại."),

    // ===== Điểm Genie (API_SPEC 3.13, 15 — UC-PRO-08, UC-PRO-09) =====
    ALREADY_CHECKED_IN("GNE-PRO-4091", HttpStatus.CONFLICT, "Hôm nay bạn đã điểm danh rồi."),
    REWARD_ALREADY_HELD("GNE-PRO-4092", HttpStatus.CONFLICT, "Bạn đang có voucher này trong Kho Voucher."),
    INSUFFICIENT_COINS("GNE-PRO-4222", HttpStatus.UNPROCESSABLE_ENTITY, "Bạn không đủ Điểm để thực hiện."),
    /** Số dư Điểm lệch băm — tạm khóa dùng Điểm, đã báo đội vận hành (UC-PRO-10; plan C6 D9). */
    COINS_LOCKED("GNE-PRO-4225", HttpStatus.UNPROCESSABLE_ENTITY,
            "Điểm của bạn đang được kiểm tra, tạm thời chưa dùng được. Vui lòng bỏ chọn Điểm để đặt hàng."),

    // ===== Flash Sale (API_SPEC 5.16, 10.7, 11.15, 15 — UC-PRO-05, UC-PRO-06; plan C6 D12–D17) =====
    /** Giá Flash không thấp hơn ≥ 15% giá bán / số suất ngoài 1..tồn khả dụng. */
    FLASH_SALE_PRICE_INVALID("GNE-PRO-4221", HttpStatus.UNPROCESSABLE_ENTITY,
            "Giá Flash phải thấp hơn ít nhất 15% giá bán và số suất từ 1 tới tồn kho."),
    FLASH_SALE_REGISTRATION_CLOSED("GNE-PRO-4223", HttpStatus.UNPROCESSABLE_ENTITY,
            "Đã hết hạn đăng ký hoặc vượt số sản phẩm tối đa của chiến dịch."),
    FLASH_SALE_NO_APPROVED_ITEMS("GNE-PRO-4224", HttpStatus.UNPROCESSABLE_ENTITY,
            "Chiến dịch chưa có sản phẩm nào được duyệt."),
    /** Người mua đã giữ / mua suất của sản phẩm này trong chiến dịch (1 suất / người). */
    FLASH_SALE_ALREADY_CLAIMED("GNE-PRO-4093", HttpStatus.CONFLICT,
            "Bạn đã mua suất Flash Sale của sản phẩm này rồi."),
    /** Khung giờ chiến dịch sàn chồng với chiến dịch khác chưa kết thúc. */
    FLASH_SALE_OVERLAP("GNE-PRO-4094", HttpStatus.CONFLICT, "Khung giờ trùng với chiến dịch Flash Sale khác."),
    /** Thao tác chỉ làm được ở trạng thái khác ({@code details.status}). */
    FLASH_SALE_STATE("GNE-PRO-4095", HttpStatus.CONFLICT, "Chiến dịch Flash Sale không ở trạng thái cho phép thao tác này."),

    // ===== Trang chiến dịch (API_SPEC 5.18, 15 — UC-ADM-12) =====
    CAMPAIGN_NOT_FOUND("GNE-CMP-4041", HttpStatus.NOT_FOUND, "Chiến dịch không tồn tại hoặc đã kết thúc."),

    // ===== Voucher (API_SPEC 3.14, 5.13, 10.7, 11.14, 15 — UC-PRO-01/02/03; plan 2026-11-26 voucher V02.01) =====
    VOUCHER_NOT_FOUND("GNE-VCH-4041", HttpStatus.NOT_FOUND, "Mã voucher không tồn tại hoặc đã hết hạn."),
    VOUCHER_ALREADY_SAVED("GNE-VCH-4091", HttpStatus.CONFLICT, "Voucher đã được lưu trước đó."),
    VOUCHER_CODE_TAKEN("GNE-VCH-4092", HttpStatus.CONFLICT, "Mã voucher đã tồn tại."),
    VOUCHER_HAS_USAGES("GNE-VCH-4093", HttpStatus.CONFLICT, "Voucher đã có lượt dùng, không thể xóa."),
    VOUCHER_LOCKED("GNE-VCH-4094", HttpStatus.CONFLICT, "Không thể sửa hoặc xóa voucher ở trạng thái hiện tại."),
    VOUCHER_NOT_APPLICABLE("GNE-VCH-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Voucher không áp dụng được cho đơn này."),

    // ===== Gian hàng — trang shop công khai (API_SPEC 5.11, 15 — UC-CAT-16) =====
    SHOP_UNAVAILABLE("GNE-VND-4041", HttpStatus.NOT_FOUND, "Gian hàng không tồn tại hoặc đã ngừng hoạt động."),

    // ===== Thanh toán & ký quỹ (API_SPEC 6.10–6.12, 12.1, 15 — UC-PAY-01/03/05/07; plan C3 E02.03) =====
    PAYMENT_GATEWAY_REJECTED("GNE-PAY-4021", HttpStatus.PAYMENT_REQUIRED, "Cổng thanh toán từ chối giao dịch."),
    PAYMENT_SESSION_NOT_FOUND("GNE-PAY-4041", HttpStatus.NOT_FOUND, "Không tìm thấy phiên thanh toán."),
    PAYMENT_ALREADY_PROCESSED("GNE-PAY-4092", HttpStatus.CONFLICT, "Giao dịch đã được xử lý trước đó."),
    ESCROW_CLOSED("GNE-PAY-4093", HttpStatus.CONFLICT, "Tiền của đơn đã chuyển cho shop hoặc đã hoàn cho khách, không thao tác được nữa."),
    PAYMENT_SESSION_NOT_PENDING("GNE-PAY-4094", HttpStatus.CONFLICT, "Phiên không còn chờ thanh toán."),
    ESCROW_REFUND_IN_PROGRESS("GNE-PAY-4095", HttpStatus.CONFLICT,
            "Đơn đang hoàn tiền nên chưa phong tỏa được khoản đang giữ."),
    BANK_TRANSACTION_ALREADY_SETTLED("GNE-PAY-4096", HttpStatus.CONFLICT,
            "Giao dịch ngân hàng đã dùng cho phiếu tất toán khác."),
    SETTLEMENT_INVALID_STEP("GNE-PAY-4097", HttpStatus.CONFLICT,
            "Phiếu tất toán không ở bước cho phép thao tác này."),
    SETTLEMENT_EXCEEDS_BALANCE("GNE-PAY-4222", HttpStatus.UNPROCESSABLE_ENTITY,
            "Số tất toán vượt số dư của tài khoản."),
    /** {@code details {method, amount, min_amount}} — policy thanh toán tối thiểu mục 7. */
    PAYMENT_AMOUNT_BELOW_MIN("GNE-PAY-4221", HttpStatus.UNPROCESSABLE_ENTITY,
            "Số tiền thanh toán thấp hơn mức tối thiểu của phương thức này."),

    // ===== Ví & rút tiền (API_SPEC 10.10, 11.6, 15 — UC-VND-20, UC-ADM-04, UC-ADM-05; plan C9 D3, D4, D9) =====
    WALLET_INSUFFICIENT_BALANCE("GNE-WAL-4001", HttpStatus.BAD_REQUEST, "Số dư khả dụng không đủ."),
    PAYOUT_ACCOUNT_NOT_VERIFIED("GNE-WAL-4032", HttpStatus.FORBIDDEN, "Chưa có tài khoản nhận tiền đã xác minh chính chủ."),
    WITHDRAWAL_NOT_FOUND("GNE-WAL-4041", HttpStatus.NOT_FOUND, "Không tìm thấy lệnh rút tiền."),
    WITHDRAWAL_SHOP_NOT_VERIFIED("GNE-WAL-4092", HttpStatus.CONFLICT, "Shop chưa được xác minh — chưa thể duyệt chi."),
    WITHDRAWAL_ALREADY_OPEN("GNE-WAL-4093", HttpStatus.CONFLICT, "Shop đang có lệnh rút chờ xử lý."),
    WITHDRAWAL_INVALID_STEP("GNE-WAL-4094", HttpStatus.CONFLICT, "Lệnh rút không ở bước cho phép thao tác này."),
    WALLET_UNDER_REVIEW("GNE-WAL-4095", HttpStatus.CONFLICT, "Ví đang được khóa để kiểm tra, vui lòng liên hệ hỗ trợ."),
    WITHDRAWAL_BELOW_MINIMUM("GNE-WAL-4221", HttpStatus.UNPROCESSABLE_ENTITY, "Số tiền rút tối thiểu là 100.000₫."),

    // ===== Trả hàng & hoàn tiền (API_SPEC 7.5–7.8, 10.4, 11.4, 15 — UC-SUP-01…04; plan C8 U02.03) =====
    REFUND_NOT_FOUND("GNE-SUP-4041", HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu trả hàng."),
    REFUND_EVIDENCE_ALREADY_REQUESTED("GNE-SUP-4091", HttpStatus.CONFLICT,
            "Shop đã yêu cầu bổ sung bằng chứng một lần cho yêu cầu này."),
    REFUND_NOT_ALLOWED("GNE-SUP-4092", HttpStatus.CONFLICT,
            "Đơn đã quá hạn trả hàng 7 ngày hoặc đang có yêu cầu trả hàng khác."),
    REFUND_INVALID_STEP("GNE-SUP-4093", HttpStatus.CONFLICT, "Yêu cầu trả hàng không ở bước cho phép thao tác này."),
    REFUND_GATEWAY_UNVERIFIED("GNE-SUP-4094", HttpStatus.CONFLICT,
            "Chưa hỏi được VNPay là tiền đã hoàn hay chưa. Tự kiểm trên cổng VNPay rồi ghi lại kết quả."),
    REFUND_EVIDENCE_MISSING("GNE-SUP-4221", HttpStatus.UNPROCESSABLE_ENTITY,
            "Cần ít nhất 1 ảnh và 1 video bằng chứng."),
    REFUND_QUANTITY_EXCEEDED("GNE-SUP-4222", HttpStatus.UNPROCESSABLE_ENTITY,
            "Số lượng hoặc số tiền trả vượt phần đã mua / đã hoàn."),

    // ===== Đơn hàng / tồn kho (giữ từ khung ban đầu) =====
    OUT_OF_STOCK("GNE-INV-4090", HttpStatus.CONFLICT, "Sản phẩm đã hết hàng."),
    FLASH_SALE_SOLD_OUT("GNE-INV-4091", HttpStatus.CONFLICT, "Suất Flash Sale đã hết."),
    /** Thanh toán lại sau khi giữ chỗ 15 phút đã hết (API 6.12) — plan C2 O01.04. */
    RESERVATION_EXPIRED("GNE-INV-4093", HttpStatus.CONFLICT, "Thời gian giữ hàng 15 phút đã hết."),
    /** Số lượng trong giỏ vượt tồn khả dụng — {@code details.stock} (API 6.3, 6.4) — plan C2 O01.04. */
    CART_QUANTITY_EXCEEDS_STOCK("GNE-INV-4094", HttpStatus.CONFLICT, "Số lượng vượt quá tồn kho hiện có."),
    ORDER_CANNOT_CANCEL("GNE-ORD-4092", HttpStatus.CONFLICT, "Đơn hàng không thể hủy ở trạng thái hiện tại."),
    /** Đơn không tồn tại hoặc không thuộc người gọi (người mua / shop bán) — API 7.2, 10.3; plan C5 Q3. */
    ORDER_NOT_FOUND("GNE-ORD-4041", HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."),
    /** Xác nhận đã nhận hàng khi đơn chưa giao / đang có yêu cầu trả hàng ({@code details.hint}) — API 7.4; plan C5 Q12. */
    ORDER_NOT_DELIVERED("GNE-ORD-4095", HttpStatus.CONFLICT, "Đơn hàng chưa giao, chưa xác nhận nhận hàng được."),
    /** Shop đang tạm nghỉ — giỏ: không chi tiết; đặt hàng: {@code details.shop_ids} (API 6.3, 6.10) — plan C2 O01.04. */
    SHOP_ON_VACATION("GNE-ORD-4093", HttpStatus.CONFLICT, "Shop đang tạm nghỉ, chưa nhận đơn."),
    /** Người mua là chủ shop của sản phẩm (API 6.3) — plan C2 O01.04. */
    OWN_SHOP_PRODUCT("GNE-ORD-4094", HttpStatus.CONFLICT, "Bạn không thể mua sản phẩm của chính shop mình."),
    /** Tài khoản nội bộ (STAFF / ADMIN) gọi giỏ hàng / đặt hàng — plan B1 D16 (hướng B). */
    INTERNAL_ACCOUNT_CANNOT_BUY("GNE-ORD-4031", HttpStatus.FORBIDDEN,
            "Tài khoản nhân viên / quản trị không thể mua hàng — vui lòng dùng tài khoản khách hàng cá nhân.");

    private final String code;
    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(String code, HttpStatus status, String defaultMessage) {
        this.code = code;
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public String code() {
        return code;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
