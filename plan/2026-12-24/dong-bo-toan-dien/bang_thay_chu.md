# BẢNG THAY CHỮ

Dùng cho [plan_chu_giao_dien.md](./plan_chu_giao_dien.md), giai đoạn CU03 đến CU06. Tổng 172 khóa. Cột tiếng Anh ghi "giữ nguyên" khi chữ trong `en.json` không cần đổi. Phần trong `{…}` là biến, không được sửa.

## CU03. Người mua (11 khóa)

| Khóa | Đang ghi | Thay bằng (vi) | Thay bằng (en) |
|---|---|---|---|
| `layout.footer.legal` | © 2026 Genie (tên tạm). Bản mẫu đồ án, dữ liệu minh họa. Giá hiển thị bằng VND (₫). | © {year} Genie. Dự án học tập. Giá hiển thị bằng đồng Việt Nam (₫). | © {year} Genie. Student project. Prices are in Vietnamese dong (₫). |
| `auth.menu.admin_switch` | Chuyển sang Admin Console | Chuyển sang trang quản trị | Switch to admin |
| `promotions.picker.expiry` | HSD: {date} | Hạn dùng: {date} | giữ nguyên |
| `promotions.campaign.gone_text` | Đường dẫn "/{slug}" không khớp chiến dịch nào đang chạy. | Chiến dịch này không tồn tại hoặc đã kết thúc. | This campaign doesn't exist or has ended. |
| `payment.qr.content` | Nội dung CK | Nội dung chuyển khoản | giữ nguyên |
| `payment.qr.note` | Chuyển đúng số tiền và nội dung để hệ thống tự xác nhận qua SePay. Sai nội dung sẽ cần đối soát thủ công. | Chuyển đúng số tiền và đúng nội dung để đơn được xác nhận tự động. Sai nội dung thì Genie phải kiểm tra tay, mất thêm thời gian. | Transfer the exact amount with the exact note so your order is confirmed automatically. A wrong note needs a manual check and takes longer. |
| `payment.qr.waiting` | Đang chờ SePay xác nhận đã nhận tiền… | Đang chờ nhận tiền. Trang tự cập nhật, bạn không cần tải lại. | Waiting for your transfer. This page updates by itself. |
| `checkout.pay.VNPAY.meta` | Thẻ ATM / QR Code | Thẻ ATM hoặc quét mã QR | ATM card or QR code |
| `checkout.pay.VIETQR.meta` | Tự xác nhận qua SePay | Quét mã bằng ứng dụng ngân hàng | Scan with your banking app |
| `shop.state.online` | Online | Đang hoạt động | Active now |
| `shop.head.meta` | Online · Tham gia từ {year} · Phản hồi {time} | Tham gia từ {year} · Phản hồi {time} | Joined {year} · Replies {time} |

## CU04. Kênh Người bán (67 khóa)

| Khóa | Đang ghi | Thay bằng (vi) | Thay bằng (en) |
|---|---|---|---|
| `seller-onboarding.landing.seller_center` | Đăng nhập Seller Center | Vào Kênh Người bán | Go to Seller Center |
| `seller-onboarding.landing.done` | Đã tạo Shop. Tiếp theo: xác minh KYC. | Đã tạo shop. Tiếp theo: xác minh danh tính. | Shop created. Next: verify your identity. |
| `seller-onboarding.landing.benefits.escrow.title` | Thanh toán bảo chứng (Escrow) | Thanh toán đảm bảo | Protected payments |
| `seller-onboarding.landing.benefits.logistics.title` | Đối tác vận chuyển 3PL | Nhiều đơn vị vận chuyển | Several shipping carriers |
| `seller-onboarding.landing.steps.kyc.title` | Xác minh KYC | Xác minh danh tính | Verify your identity |
| `seller-onboarding.landing.steps.sell.desc` | Sau khi VERIFIED, đăng sản phẩm và bắt đầu bán ngay. | Hồ sơ được duyệt là bạn đăng sản phẩm và bán được ngay. | Once your documents are approved, list products and start selling. |
| `seller-onboarding.kyc.banner.NOT_SUBMITTED.title` | Chưa nộp hồ sơ KYC | Bạn chưa nộp hồ sơ xác minh | You haven't submitted your documents yet |
| `seller-onboarding.kyc.hint_individual` | Cá nhân: nhập số CCCD để đối chiếu với mã QR và MRZ trên thẻ. | Nhập số CCCD đúng như trên thẻ. Genie đối chiếu với mã QR và dãy ký tự ở mặt sau thẻ. | Enter the ID number exactly as printed. Genie compares it with the QR code and the character lines on the back. |
| `seller-onboarding.kyc.docs_long.ID_BACK` | CCCD gắn chip — mặt sau (rõ 3 dòng MRZ) | CCCD gắn chip, mặt sau (chụp rõ 3 dòng ký tự ở cuối thẻ) | Chip ID card, back (the 3 lines of characters must be readable) |
| `seller-onboarding.kyc.submit` | Gửi duyệt KYC | Gửi hồ sơ | Submit documents |
| `seller-onboarding.kyc.sent_toast` | Đã gửi hồ sơ KYC | Đã gửi hồ sơ xác minh | Documents submitted |
| `seller.shell.home` | Seller Center — Tổng quan | Kênh Người bán, trang Tổng quan | giữ nguyên |
| `seller.shell.nav_label` | Điều hướng Seller Center | Danh mục chức năng của Kênh Người bán | giữ nguyên |
| `seller.shell.nav.wallet` | Ví & Escrow | Ví của shop | Shop wallet |
| `seller.shell.nav.kyc` | Hồ sơ KYC | Hồ sơ xác minh | Verification |
| `seller.shell.kyc.WAITING` | KYC đang chờ | Đang chờ duyệt | Under review |
| `seller.shell.kyc.NOT_SUBMITTED` | Chưa nộp KYC | Chưa xác minh | Not verified |
| `seller.shell.kyc.REJECTED` | KYC bị từ chối | Hồ sơ bị từ chối | Documents rejected |
| `seller.shell.kyc.SUPPLEMENT` | KYC cần bổ sung | Hồ sơ cần bổ sung | More documents needed |
| `seller.shell.locked_toast` | Hoàn tất xác minh KYC để sử dụng tính năng này | Xác minh danh tính xong mới dùng được mục này | Verify your identity to use this section |
| `seller.shell.gate.cta` | Đi đến Xác minh KYC | Đi tới Hồ sơ xác minh | Go to Verification |
| `seller.shell.gate.locked.title` | Tính năng bị khoá — chưa xác minh KYC | Bạn cần xác minh danh tính trước | Verify your identity first |
| `seller.shell.gate.locked.desc` | Bạn cần hoàn tất xác minh danh tính (KYC) trước khi đăng bán, quản lý đơn hàng, ví Escrow và các tính năng khác của Seller Center. | Đăng bán, quản lý đơn và rút tiền chỉ mở sau khi hồ sơ xác minh được duyệt. | Selling, order management and withdrawals open once your documents are approved. |
| `seller.shell.gate.waiting.title` | Hồ sơ KYC đang được thẩm định | Hồ sơ của bạn đang được duyệt | Your documents are under review |
| `seller.shell.gate.waiting.desc` | Tính năng sẽ mở ngay khi hồ sơ được duyệt — thường trong 24 giờ làm việc. Bạn vẫn có thể xem Hồ sơ KYC và Cài đặt. | Thường xong trong 24 giờ làm việc. Trong lúc chờ, bạn vẫn xem được Hồ sơ xác minh và Cài đặt. | This usually takes 24 working hours. Meanwhile you can still open Verification and Settings. |
| `seller.shell.gate.rejected.title` | Hồ sơ KYC bị từ chối | Hồ sơ xác minh bị từ chối | Documents rejected |
| `seller.shell.gate.rejected.desc` | Hồ sơ của bạn chưa đạt yêu cầu. Vui lòng kiểm tra lý do từ chối và nộp lại hồ sơ để mở khoá đầy đủ tính năng người bán. | Hồ sơ chưa đạt yêu cầu. Xem lý do bên dưới, sửa rồi nộp lại để mở khóa mọi tính năng. | Your documents didn't meet the requirements. Check the reason below, fix it and submit again to unlock everything. |
| `seller.shell.gate.supplement.title` | Hồ sơ KYC cần bổ sung | Hồ sơ xác minh cần bổ sung | More documents needed |
| `seller.shell.gate.supplement.desc` | Sàn cần thêm giấy tờ để duyệt hồ sơ của bạn. Bổ sung theo hướng dẫn để mở khoá đầy đủ tính năng người bán. | Genie cần thêm giấy tờ để duyệt hồ sơ. Bổ sung theo hướng dẫn để mở khóa mọi tính năng. | giữ nguyên |
| `seller.shell.not_found.desc` | Đường dẫn này không có trong Seller Center. | Trang này không có trong Kênh Người bán. | giữ nguyên |
| `seller.shell.no_shop.desc` | Mở Shop miễn phí để dùng Seller Center. | Mở shop miễn phí để bắt đầu bán hàng. | Open a free shop to start selling. |
| `seller-dashboard.kyc.waiting.title` | Hồ sơ KYC đang chờ duyệt | Hồ sơ xác minh đang chờ duyệt | Your documents are under review |
| `seller-dashboard.kyc.rejected.title` | KYC bị từ chối | Hồ sơ xác minh bị từ chối | Documents rejected |
| `seller-products.editor.kyc_wait` | KYC đang chờ duyệt — chưa thể đăng bán | Hồ sơ xác minh đang chờ duyệt nên chưa đăng bán được | Your documents are under review, so you can't list products yet |
| `seller-products.editor.kyc_bad` | KYC chưa đạt — vui lòng nộp lại hồ sơ | Hồ sơ xác minh chưa đạt. Hãy nộp lại để đăng bán | Your documents weren't approved. Submit them again to list products |
| `seller-products.basic.conditions.REFURBISHED` | Tân trang (Refurbished) | Hàng tân trang | giữ nguyên |
| `seller-products.shipping.pre_order` | Đặt trước (Pre-order) | Hàng đặt trước | giữ nguyên |
| `seller-orders.card.waybill` | Mã VĐ: {code} | Mã vận đơn: {code} | Tracking code: {code} |
| `seller-orders.card.hand_over` | Sẵn sàng giao cho ĐVVC | Sẵn sàng giao cho đơn vị vận chuyển | giữ nguyên |
| `seller-orders.detail.money.gross` | Gross Amount (tiền hàng còn lại) | Tiền hàng | Item total |
| `seller-orders.detail.money.commission` | Commission (hoa hồng sàn) | Phí hoa hồng | Commission fee |
| `seller-orders.detail.money.net` | Net Amount (shop nhận) | Shop thực nhận | You receive |
| `seller-orders.route.title` | Yêu cầu lấy hàng (3PL) | Gọi đơn vị vận chuyển tới lấy hàng | Request a carrier pickup |
| `seller-orders.route.submit` | Xác nhận lấy hàng (3PL) | Xác nhận lấy hàng | Confirm pickup |
| `seller-orders.returns.act.APPROVE_WITH_RETURN.note` | Hệ thống tạo vận đơn chiều về. Quá 7 ngày khách chưa giao hàng cho ĐVVC thì yêu cầu tự đóng và tiền giải ngân cho shop. | Genie tạo vận đơn để khách gửi hàng về. Quá 7 ngày khách chưa gửi thì yêu cầu tự đóng và tiền được chuyển cho shop. | giữ nguyên |
| `seller-orders.returns.act.APPROVE_REFUND_ONLY.note` | Hoàn tiền ngay, không thu hồi hàng. Tiền được trừ từ escrow của đơn. | Hoàn tiền ngay, khách không phải gửi hàng về. Tiền lấy từ khoản Genie đang giữ của đơn này. | Refund right away without taking the item back. The money comes from what Genie is holding for this order. |
| `seller-orders.returns.act.CONFIRM_RETURN_RECEIVED.note` | Hàng đã về kho đúng tình trạng. Tiền được hoàn cho khách từ escrow của đơn. | Hàng đã về kho đúng tình trạng. Genie hoàn tiền cho khách từ khoản đang giữ của đơn này. | The item is back in the expected condition. Genie refunds the customer from what it is holding for this order. |
| `seller-orders.return_pending.redelivered` | Đơn đã chuyển về Chờ chuẩn bị — bấm "Sẵn sàng giao cho ĐVVC" để tạo vận đơn mới. | Đơn đã về mục Chờ chuẩn bị. Bấm "Sẵn sàng giao cho đơn vị vận chuyển" để tạo vận đơn mới. | giữ nguyên |
| `seller-wallet.balance.held` | Đang giữ (Escrow) | Genie đang giữ | Held by Genie |
| `seller-wallet.how.gross` | Gross Amount (tiền hàng sau voucher shop) | Tiền hàng sau voucher của shop | Item total after your vouchers |
| `seller-wallet.how.commission` | Commission (hoa hồng {rate}%) | Phí hoa hồng ({rate}%) | Commission fee ({rate}%) |
| `seller-wallet.how.net` | Net Amount (shop nhận) → Escrow | Shop thực nhận, Genie giữ tới khi đơn hoàn tất | You receive, held until the order completes |
| `seller-wallet.state.HELD` | Escrow | Đang giữ | Held |
| `seller-settings.shipping.carriers.GHTK.desc` | Đối tác 3PL | Đơn vị vận chuyển | Shipping carrier |
| `seller-settings.shipping.carriers.VIETTEL_POST.desc` | Đối tác 3PL | Đơn vị vận chuyển | Shipping carrier |
| `seller-settings.shipping.carriers.JNT_EXPRESS.desc` | Đối tác 3PL | Đơn vị vận chuyển | Shipping carrier |
| `seller-settings.pickup.save` | Lưu và Đồng bộ với GHN | Lưu địa chỉ lấy hàng | Save pickup address |
| `seller-settings.pickup.saved` | Đã lưu địa chỉ lấy hàng và đồng bộ với GHN | Đã lưu địa chỉ lấy hàng | Pickup address saved |
| `seller-settings.pickup.ghn` | GHN Shop ID: | Mã kho GHN: | GHN warehouse code: |
| `seller-settings.payout.section` | Tài khoản nhận tiền (Payout) | Tài khoản nhận tiền | giữ nguyên |
| `seller-settings.payout.holder_short` | CTK: {name} | Chủ tài khoản: {name} | giữ nguyên |
| `seller-settings.prefs.title` | Tuỳ chọn vận hành | Tùy chọn vận hành | giữ nguyên |
| `seller-settings.prefs.pre_order` | Cho phép đặt trước (Pre-order) | Cho phép đặt trước | giữ nguyên |
| `seller-settings.vacation.label` | Chế độ nghỉ (Vacation) | Tạm nghỉ bán | giữ nguyên |
| `seller-settings.security.note` | Shop dùng chung tài khoản và mật khẩu với tài khoản mua hàng cùng email. Đổi mật khẩu yêu cầu OTP gửi tới email đăng ký để bảo vệ ví Escrow. | Shop dùng chung tài khoản và mật khẩu với tài khoản mua hàng của bạn. Đổi mật khẩu cần mã gửi tới email đăng ký. | Your shop shares its account and password with your buyer account. Changing the password needs a code sent to your email. |
| `seller-products.variants.remove_group` | Xoá nhóm | Xóa nhóm | giữ nguyên |
| `seller-products.variants.remove_group_n` | Xoá nhóm {n} | Xóa nhóm {n} | giữ nguyên |

## CU05. Admin (85 khóa)

| Khóa | Đang ghi | Thay bằng (vi) | Thay bằng (en) |
|---|---|---|---|
| `admin.shell.title` | Admin Console | Trang quản trị | Admin |
| `admin.shell.home` | Admin Console — trang đầu | Trang quản trị, trang đầu | Admin home |
| `admin.shell.nav_label` | Điều hướng Admin Console | Danh mục chức năng quản trị | Admin navigation |
| `admin.shell.not_found.desc` | Đường dẫn này không có trong Admin Console. | Trang này không có trong khu quản trị. | This page doesn't exist in the admin area. |
| `admin.shell.not_staff.desc` | Admin Console chỉ dành cho nhân viên và quản trị viên Genie. | Khu quản trị chỉ dành cho nhân viên Genie. | The admin area is only for Genie staff. |
| `admin.perm.title.MODERATOR` | Moderator | Kiểm duyệt viên | giữ nguyên |
| `admin.perm.title.CS_SPECIALIST` | CS Specialist | Chăm sóc khách hàng | Customer care |
| `admin.perm.title.FINANCE_OFFICER` | Finance Officer | Nhân viên tài chính | Finance staff |
| `admin-system.audit.roles.MODERATOR` | Moderator | Kiểm duyệt viên | giữ nguyên |
| `admin-system.audit.roles.CS_SPECIALIST` | CS Specialist | Chăm sóc khách hàng | Customer care |
| `admin-system.audit.roles.FINANCE_OFFICER` | Finance Officer | Nhân viên tài chính | Finance staff |
| `admin-dashboard.tiles.gmv` | GMV toàn sàn | Tổng giá trị đơn | Total order value |
| `admin-dashboard.gmv.title` | GMV toàn sàn | Tổng giá trị đơn toàn sàn | Total order value |
| `admin-dashboard.gmv.series` | GMV | Giá trị đơn | Order value |
| `admin-dashboard.split.rate` | ({rate} trên GMV) | ({rate} tổng giá trị đơn) | ({rate} of total order value) |
| `admin-dashboard.top.shops` | Shop có GMV cao nhất | Shop bán được nhiều tiền nhất | Top shops by order value |
| `admin-dashboard.orders.CANCELLED` | Đã huỷ | Đã hủy | giữ nguyên |
| `admin-dashboard.growing.empty` | Không tìm thấy shop phù hợp. Thử đổi ngành hàng hoặc từ khoá. | Không tìm thấy shop phù hợp. Thử đổi ngành hàng hoặc từ khóa. | giữ nguyên |
| `admin-kyc.ai.checks.qr_code` | QR Code | Mã QR trên thẻ | QR code on the card |
| `admin-kyc.ai.checks.mrz` | MRZ | Dãy ký tự mặt sau (MRZ) | Character lines on the back (MRZ) |
| `admin-kyc.signals.codes.QR_MRZ_MISMATCH` | Thông tin mã QR và dòng MRZ trên CCCD không khớp nhau | Thông tin ở mã QR và dãy ký tự mặt sau CCCD không khớp nhau | The QR code and the character lines on the back don't match |
| `admin-disputes.outcomes.REFUND_NOW.note` | Hoàn tiền từ escrow về người mua. Shop chịu phí ship; khoản này được ghi vào sổ cái và tính vào số khiếu nại thua của shop. | Hoàn tiền cho khách từ khoản Genie đang giữ. Shop chịu phí ship và bị tính một khiếu nại thua. | Refund the buyer from the money Genie is holding. The shop pays shipping and gets one lost dispute. |
| `admin-disputes.gateway.title` | Trạng thái hoàn tiền Gateway | Hoàn tiền qua VNPay | Refund via VNPay |
| `admin-disputes.gateway.refund_id` | Mã hoàn tiền GW | Mã hoàn tiền của VNPay | VNPay refund code |
| `admin-disputes.gateway.failed_hint` | Vui lòng kiểm tra trên dashboard gateway hoặc thử lại. | Kiểm tra trên trang quản lý của VNPay hoặc thử lại. | Check the VNPay merchant site or try again. |
| `admin-disputes.gateway.sync` | Đồng bộ trạng thái | Hỏi lại VNPay | Ask VNPay again |
| `admin-disputes.gateway.syncing` | Đang đồng bộ… | Đang hỏi VNPay… | Asking VNPay… |
| `admin-disputes.gateway.synced` | Đã đồng bộ trạng thái hoàn tiền. | Đã cập nhật kết quả từ VNPay. | Updated with VNPay's answer. |
| `admin-moderation.reviews.notice` | Ẩn đánh giá vi phạm tiêu chuẩn cộng đồng. Thao tác được ghi log và có thể hoàn tác. | Ẩn đánh giá vi phạm tiêu chuẩn cộng đồng. Hệ thống lưu lại người thao tác, và bạn có thể hiện lại đánh giá sau. | Hide reviews that break community standards. The system records who did it, and you can show them again later. |
| `admin-moderation.reviews.ai_title` | PhoBERT · độ tin cậy {score} | AI chấm cảm xúc, độ tin cậy {score}. Chỉ để tham khảo. | AI sentiment, confidence {score}. For reference only. |
| `admin-moderation.product.col.vendor` | Nhà bán (Vendor) | Người bán | giữ nguyên |
| `admin-moderation.product.ai_settings.desc` | Sản phẩm gửi duyệt được Gemini chấm trước: vi phạm rõ (rủi ro ≥ {threshold}) bị từ chối tự động, nghi ngờ được đưa lên đầu hàng chờ. AI không tự đăng bán. | AI đọc sản phẩm trước: vi phạm rõ (điểm rủi ro từ {threshold}) thì tự từ chối, nghi ngờ thì đưa lên đầu hàng chờ. AI không tự duyệt đăng bán. | AI reads each product first: clear violations (risk score {threshold} or more) are rejected, suspicious ones go to the top of the queue. AI never approves products. |
| `admin-moderation.product.ai_settings.meta` | Mô hình: {model} · Chế độ: {mode} · Ngưỡng từ chối: {threshold} | Mô hình: {model} · {mode} · Tự từ chối từ điểm {threshold} | Model: {model} · {mode} · Auto-reject from score {threshold} |
| `admin-moderation.product.ai_settings.mode.http` | Thật | Đang chấm thật | Live |
| `admin-moderation.product.ai_settings.mode.stub` | Giả lập | Đang chấm thử, không gọi AI | Test mode, AI not called |
| `admin-moderation.product.ai_settings.not_configured` | Chưa cấu hình GEMINI_API_KEY — mọi lần chấm sẽ chuyển duyệt thủ công. | Chưa bật được AI vì thiếu khóa kết nối. Mọi sản phẩm sẽ do người duyệt. Liên hệ bộ phận kỹ thuật để cài khóa. | AI can't run because the connection key is missing. All products go to manual review. Ask the technical team to set the key. |
| `admin-moderation.product.ai_settings.confirm_on` | Bật kiểm duyệt tự động? Mỗi sản phẩm gửi duyệt sẽ được gửi sang Gemini (tốn phí API). | Bật kiểm duyệt tự động? Mỗi sản phẩm gửi duyệt sẽ được gửi cho AI của Google và phát sinh phí. | Turn on automatic moderation? Each submitted product is sent to Google's AI and costs money. |
| `admin-moderation.product.skus` | Phân loại hàng (SKU) | Phân loại hàng | giữ nguyên |
| `admin-moderation.product.sku.code` | Mã SKU | Mã phân loại | Variant code |
| `admin-catalog.cat.slug` | Slug (URL) | Đường dẫn trang | Page address |
| `admin-catalog.cat.root` | — Danh mục gốc (root) | Danh mục cấp 1 (không thuộc danh mục nào) | Top level (no parent) |
| `admin-catalog.cat.err.slug` | Slug chỉ gồm chữ thường không dấu, số và dấu gạch ngang. | Đường dẫn chỉ gồm chữ thường không dấu, số và dấu gạch ngang. | The address may only contain lowercase letters, digits and hyphens. |
| `admin-catalog.attr.code` | Mã (code) | Mã nội bộ | Internal code |
| `admin-catalog.products.status.REJECTED` | Đã ẩn | Bị từ chối | Rejected |
| `admin-finance.withdrawals.qr_hint` | Quét mã bằng app ngân hàng của sàn. Hệ thống tự hoàn tất khi SePay báo tiền ra khỏi tài khoản. | Quét mã bằng ứng dụng ngân hàng của sàn. Lệnh tự hoàn tất khi ngân hàng báo tiền đã ra. | Scan with the platform's banking app. The payout completes when the bank reports the money has left. |
| `admin-finance.withdrawals.manual_link` | Sau 24 giờ chưa thấy webhook? Xác nhận tay | Đã chuyển quá 24 giờ mà lệnh chưa hoàn tất? Xác nhận tay | Transferred over 24 hours ago but still open? Confirm manually |
| `admin-finance.withdrawals.approve_desc` | Chuyển {amount} cho {shop} vào tài khoản {account}. Lệnh đã duyệt không thể huỷ, hãy kiểm tra đúng số tiền và tài khoản. | Chuyển {amount} cho {shop} vào tài khoản {account}. Lệnh đã duyệt không hủy được, hãy kiểm tra đúng số tiền và tài khoản. | giữ nguyên |
| `admin-finance.ledger.append_only` | Append-only · bất biến | Chỉ ghi thêm, không sửa được | Entries can't be edited |
| `admin-finance.ledger.desc` | Mỗi dòng là một bút toán không thể sửa/xoá. Điều chỉnh = thêm bút toán đảo. | Mọi khoản tiền vào, ra và chuyển nội bộ của sàn. Dòng đã ghi không sửa, không xóa được; ghi sai thì thêm một dòng đảo lại. | Every amount in, out and moved within the platform. Entries can't be edited or deleted; fix a mistake by adding a reversing entry. |
| `admin-finance.cod.sepay` | SePay báo tiền vào lúc {at} · Mã giao dịch | Ngân hàng báo tiền vào lúc {at} · Mã giao dịch | The bank reported the deposit at {at} · Transaction |
| `admin-finance.cod.upload` | Tải bảng kê CSV | Tải bảng kê (tệp CSV) | Upload statement (CSV file) |
| `admin-finance.bank.desc` | Giao dịch SePay báo về mà hệ thống chưa khớp được với đơn, lệnh hoàn hay lệnh rút. Lỗi tạm được tự thử lại mỗi 5 phút, tối đa 5 lần. | Tiền đã vào hoặc ra tài khoản ngân hàng của sàn nhưng chưa biết thuộc đơn, lệnh hoàn hay lệnh rút nào. Hệ thống tự thử lại mỗi 5 phút, tối đa 5 lần; sau đó cần bạn xử lý. | Money that entered or left the platform's bank account but isn't matched to an order, refund or payout. The system retries every 5 minutes, up to 5 times; after that it needs you. |
| `admin-finance.settlement.transfer_now` | Phiếu đã lập. Chuyển khoản {amount} cho hãng với nội dung {content}. SePay báo tiền ra đúng số thì phiếu tự ghi sổ. | Đã lập phiếu. Chuyển {amount} cho đơn vị vận chuyển với nội dung {content}. Phiếu tự hoàn tất khi ngân hàng báo tiền ra đúng số. | Settlement created. Transfer {amount} to the carrier with the note {content}. It completes when the bank reports the exact amount. |
| `admin-marketing.flash.no_items` | Chưa có shop nào đăng ký. Shop đăng ký ở mục Khuyến mãi của Seller Center. | Chưa có shop nào đăng ký. Shop đăng ký ở mục Khuyến mãi của Kênh Người bán. | giữ nguyên |
| `admin-marketing.banner.positions.HOME_TOP_CAROUSEL.where` | Băng chuyền dưới đường ray tiền, 6 giây một banner; chiếm hết chiều ngang khi không có banner cạnh băng chuyền | Ảnh lớn đầu trang chủ, đổi banner mỗi 6 giây; rộng hết trang khi không có banner bên cạnh | Large images at the top of the home page, changing every 6 seconds; full width when there are no side banners |
| `admin-marketing.banner.image` | Ảnh desktop (bắt buộc) | Ảnh cho máy tính (bắt buộc) | Computer image (required) |
| `admin-marketing.banner.mobile_add` | Thêm ảnh mobile (không bắt buộc) | Thêm ảnh cho điện thoại (không bắt buộc) | Add phone image (optional) |
| `admin-marketing.banner.mobile_change` | Đổi ảnh mobile | Đổi ảnh cho điện thoại | Change phone image |
| `admin-marketing.banner.err.image` | Chọn ảnh desktop | Chọn ảnh cho máy tính | Choose a computer image |
| `admin-marketing.notif.sub` | Gửi và quản lý các thông báo broadcast tới người dùng | Gửi thông báo tới nhiều người dùng cùng lúc | Send a notification to many users at once |
| `admin-marketing.notif.kpi.reach` | Lượt tiếp cận (Reach) | Số người nhận | Recipients |
| `admin-marketing.notif.targets.VENDOR` | Chỉ Vendor | Chỉ người bán | Sellers only |
| `admin-marketing.notif.targets.CUSTOMER` | Chỉ Customer | Chỉ người mua | Buyers only |
| `admin-marketing.notif.compose_title` | Tạo thông báo toàn sàn (Broadcast) | Tạo thông báo toàn sàn | New platform notification |
| `admin-marketing.notif.target` | Đối tượng nhận (Target Audience) | Người nhận | Recipients |
| `admin-marketing.notif.title` | Tiêu đề (Title) | Tiêu đề | giữ nguyên |
| `admin-marketing.vouchers.cancel` | Huỷ | Hủy | giữ nguyên |
| `admin-marketing.vouchers.cancel_title` | Huỷ voucher | Hủy voucher | giữ nguyên |
| `admin-marketing.vouchers.delete` | Xoá | Xóa | giữ nguyên |
| `admin-marketing.vouchers.delete_title` | Xoá voucher | Xóa voucher | giữ nguyên |
| `admin-marketing.vouchers.delete_desc` | Bạn có chắc chắn muốn xoá vĩnh viễn voucher {code}? Hành động này không thể hoàn tác. | Xóa vĩnh viễn voucher {code}? Bạn không khôi phục lại được. | giữ nguyên |
| `admin-marketing.vouchers.delete_confirm` | Xoá vĩnh viễn | Xóa vĩnh viễn | giữ nguyên |
| `admin-marketing.vouchers.deleted` | Đã xoá voucher. | Đã xóa voucher. | giữ nguyên |
| `admin-system.staff.segregation` | Một người giữ cả PROCESS_PAYOUT và UPDATE_COMMISSION vi phạm tách biệt nhiệm vụ. Vẫn lưu được và sẽ ghi log. | Một người vừa duyệt chi tiền vừa sửa được hoa hồng thì dễ gian lận. Bạn vẫn lưu được, và hệ thống sẽ ghi lại việc này. | Letting one person both approve payouts and change commissions makes fraud easier. You can still save, and the system records it. |
| `admin-system.staff.footnote` | Quyền MANAGE_RBAC chỉ dành cho Admin, không cấp cho nhân viên. | Quyền quản lý nhân viên chỉ dành cho Admin, không cấp cho nhân viên. | Only Admins can manage staff. This permission can't be granted. |
| `admin-system.staff.title_hint` | Chọn chức danh sẽ nạp bộ quyền mặc định — bạn có thể tuỳ chỉnh bên dưới. | Chọn chức danh để điền sẵn bộ quyền; bạn sửa lại được bên dưới. | giữ nguyên |
| `admin-system.staff.status.LOCKED` | Tạm khoá | Tạm khóa | giữ nguyên |
| `admin-system.staff.lock_account` | Tạm khoá tài khoản | Tạm khóa tài khoản | giữ nguyên |
| `admin-system.staff.locked_note` | Tài khoản đang tạm khoá. | Tài khoản đang tạm khóa. | giữ nguyên |
| `admin-system.staff.delete_desc` | Hành động này sẽ xoá hoàn toàn tài khoản và quyền của nhân viên {name}. Bạn có chắc chắn? | Xóa tài khoản và mọi quyền của nhân viên {name}? Bạn không khôi phục lại được. | giữ nguyên |
| `admin-system.audit.append_only` | Append-only · bất biến | Chỉ ghi thêm, không sửa được | Entries can't be edited |
| `admin-system.audit.search_placeholder` | User, IP, mã tham chiếu… | Email, địa chỉ IP, mã tham chiếu… | Email, IP address, reference… |
| `admin-system.audit.col.user` | User / Vai trò | Người thao tác / Vai trò | giữ nguyên |
| `admin-system.audit.fields.mobile_image_url` | Ảnh mobile | Ảnh cho điện thoại | Phone image |
| `admin-system.audit.desc` | Nhật ký ghi nhận mọi hành động nhạy cảm. Bản ghi không thể sửa hoặc xoá — phục vụ điều tra & tuân thủ. | Ghi lại mọi thao tác nhạy cảm: ai làm, lúc nào, từ đâu. Không ai sửa hay xóa được bản ghi. | Records every sensitive action: who, when and from where. Nobody can edit or delete entries. |

## CU06. Chính tả (9 khóa)

| Khóa | Đang ghi | Thay bằng (vi) | Thay bằng (en) |
|---|---|---|---|
| `auth.locked.title` | Tài khoản tạm khoá | Tài khoản tạm khóa | giữ nguyên |
| `auth.locked.text_b` | Vì lý do bảo mật, tài khoản bị khoá tạm thời. | Vì lý do bảo mật, tài khoản bị khóa tạm thời. | giữ nguyên |
| `search.filter.clear` | Xoá lọc | Xóa lọc | giữ nguyên |
| `search.filter.clear_all` | Xoá tất cả | Xóa tất cả | giữ nguyên |
| `errors.GNE-LOG-5022` | GHN đang lỗi khi đồng bộ kho lấy hàng. Vui lòng thử lại. | GHN đang gặp lỗi nên chưa lưu được địa chỉ lấy hàng. Vui lòng thử lại. | giữ nguyên |
| `errors.GNE-VND-4031` | Shop chưa được xác minh (KYC). | Shop chưa được xác minh danh tính. | giữ nguyên |
| `errors.GNE-VND-4095` | Hồ sơ KYC đang được xử lý hoặc đã được duyệt. | Hồ sơ xác minh đang được xử lý hoặc đã được duyệt. | giữ nguyên |
| `errors.GNE-VND-4096` | Bạn đã gửi yêu cầu xem xét hồ sơ KYC. | Bạn đã gửi yêu cầu xem xét hồ sơ. | giữ nguyên |
| `errors.GNE-VND-4223` | Hồ sơ KYC còn thiếu giấy tờ. | Hồ sơ xác minh còn thiếu giấy tờ. | giữ nguyên |
