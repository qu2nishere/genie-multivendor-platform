# Kết quả chạy thật

Lần chạy đầy đủ, gồm dịch vụ thật: 2026-12-24 (mục 1 đến 5). Lần chạy lại sau khi sửa theo plan đồng bộ: 2026-12-25 (mục 6).

Backend, web và CSDL chạy thật trên máy dev, tách khỏi dữ liệu đang dùng. Mọi luồng tiền, trả hàng, rút tiền, đăng bán và quản trị đều đạt;
lần chạy này tìm ra 16 nhóm lỗi (mục 3), đã sửa hết. VNPay, GHN, GHTK, Gemini và AI Worker được gọi thật ở mức tài khoản cho phép.

**Chưa ai thao tác tay.** Các bước dưới đây do script và trình duyệt tự động làm, nên cột **Chạy** trong
[CHECKLIST_TIEN_DO_UC.md](../Document/CHECKLIST_TIEN_DO_UC.md) giữ nguyên. Việc người kiểm cần làm nằm ở mục 5.

## 1. Môi trường

| Phần | Giá trị |
|---|---|
| Dựng theo | [e2e-stack.md](../../scripts/dev/e2e-stack.md); CSDL mới tạo, dữ liệu mẫu, migration tới `V48` |
| Luồng qua API | `scripts/dev/real-run.mjs` |
| Trên trình duyệt | `web/tests/e2e/screens-real.spec.ts` (Chromium, khổ 360 và 1280) |
| Đối chiếu sổ | `scripts/sql/ledger-reconciliation.sql` và phép đối soát hằng đêm, chạy sau các luồng tiền |

## 2. Kết quả từng luồng

Ý nghĩa từng luồng ở [kich-ban-quet-toan-dien.md mục 5](kich-ban-quet-toan-dien.md). Mã phép kiểm (`COD-1`, `SUP-3`…) in ra khi chạy script.

| Nhóm | Luồng | Dịch vụ ngoài | Kết quả |
|---|---|---|---|
| Đơn và tiền | `COD` `VIETQR` `VNPAY` `SWITCH` | Giả lập | Đạt |
| Sau giao hàng | `RETURN` `SUPPORT` `LOST` `AUTO_COMPLETE` | Giả lập | Đạt |
| Tiền ra và sổ | `WITHDRAW` `WITHDRAW_LIMITS` `SETTLE` `LEDGER` | Giả lập | Đạt; mọi khối đối soát 0 dòng lệch |
| Tài khoản, bán hàng, quản trị | `ACCOUNT` `PROMO` `PRODUCT` `CHAT` `ADMIN` | Không | Đạt |
| Kiểm duyệt sản phẩm | `AI` | Gemini thật | Đạt: hàng cấm, hàng nhái và mô tả ra lệnh cho AI đều bị từ chối; khi mô hình chính quá tải thì dùng mô hình dự phòng |
| Xác minh người bán | `KYC` | AI Worker thật, thẻ giả | Đạt: không hồ sơ nào được tự duyệt sai |
| Cảm xúc đánh giá | `SENTIMENT` | AI Worker thật | Đạt: 5 sao kèm lời chê vẫn vào tab Cần chú ý |
| Phí ship | `FEES` | GHN, GHTK thật | Đạt: cùng tỉnh 21.001đ, khác tỉnh 29.001đ. Chỉ hỏi giá, không tạo vận đơn |
| VNPay | `VNPAY_SANDBOX` | Trang thử của VNPay | Đạt phần trả tiền. API hoàn tiền của VNPay luôn trả mã 99, lệnh hoàn chuyển sang lỗi đúng thiết kế |
| SePay | `SEPAY_WEBHOOK` | Tin mẫu đúng dạng SePay | Đạt; chưa có tin từ ngân hàng thật |

| Kiểm khác | Kết quả |
|---|---|
| 62 trang của khách, người mua, shop, Admin × 2 khổ | Không tràn ngang, không ảnh hỏng, không lỗi JavaScript hay API |
| Tải lại thật nhanh, mở nhiều tab | Vẫn đăng nhập |
| Hai trình duyệt nhắn tin, một bên mất mạng rồi có lại | Không mất, không lặp tin |
| 9 giao diện × 6 trang × 2 khổ | Không tràn; tương phản đủ sau khi sửa chân trang Sleeve |
| Đi bằng phím Tab trên 12 màn | Luôn thấy ô đang chọn, sau khi sửa ô số lượng |
| 25 mẫu thư, tiếng Việt và tiếng Anh | Đủ nội dung, không sót biến. Mới đọc bản chữ, chưa xem trên Gmail |
| Phiếu gửi hàng PDF | Quét mã vạch ra đúng mã vận đơn |
| Bản production bằng Docker: nginx, web, backend, Redis | Chạy được sau khi sửa; địa chỉ khách đi qua nginx đúng, không giả mạo được |
| Migration `V46` đến `V48` trên bản sao phóng to | 0,3 giây, 0,6 giây, 3,1 giây. Chưa chạy trên bản sao dữ liệu máy chủ |

## 3. Lỗi tìm được và đã sửa

Mỗi lỗi có test tự động và một dòng ở [CHANGELOG.md](../../CHANGELOG.md).

| Lỗi | Ảnh hưởng | Nhánh |
|---|---|---|
| Kết quả kiểm duyệt của AI đôi khi bị bỏ qua | Hàng cấm nằm ở hàng chờ thay vì bị từ chối ngay | `bugfix/screening-result-dropped` |
| Mặt sau CCCD sai số kiểm tra vẫn được tự duyệt | Hồ sơ giả có thể mở được shop | `bugfix/kyc-invalid-mrz` |
| GHN từ chối báo phí khi khai giá trên 500.000đ | Khách thấy phí ước tính thay vì phí thật | `bugfix/ghn-declared-value-limit` |
| Đóng trang VNPay rồi thanh toán lại bị trùng mã | Khách không trả lại được | `bugfix/vnpay-retry-new-code` |
| Lỗi hoàn tiền VNPay luôn ghi "sai chữ ký" | Nhân viên không biết lý do thật | `bugfix/vnpay-refund-error-reason` |
| Bỏ qua khoản đòi hãng, khoản tự mở lại | Đơn kẹt | `bugfix/dismissed-lost-parcel` |
| Bản production không khởi động; ảnh xem trước và phiếu gửi hàng bị chặn | Không triển khai được | `bugfix/production-image-previews` |
| Tải lại nhanh hoặc mở hai tab thì bị đăng xuất | Khách phải đăng nhập lại | `bugfix/session-refresh-race` |
| Ô số lượng không hiện viền khi dùng bàn phím; chữ chân trang Sleeve quá mờ | Khó dùng, khó đọc | `bugfix/focus-and-contrast` |
| Đối soát báo "ký quỹ kẹt" cho đơn đang chờ chuyển khoản hoàn | Nhân viên tài chính nhận cảnh báo nhầm mỗi đêm | `bugfix/reconciliation-refund-in-progress` |
| Chuyển khoản lại mã đã trả, hoặc trả vào mã cũ sau khi đổi cách thanh toán | Khách mất tiền, không có lệnh hoàn | `bugfix/repeated-transfer-refund` |
| Vận đơn GHN không khai giá trị hàng nên mất hàng chỉ được đền mức tối thiểu | Shop thiệt khi hãng làm mất hàng | `bugfix/ghn-shipment-declared-value` |
| Hồ sơ mở shop kẹt `PENDING` khi backend tắt ngay sau khi nộp | Shop chờ mãi, phải sửa tay trong CSDL | `bugfix/kyc-stuck-pending` |
| Shop không được báo khi sản phẩm bị khóa, đề xuất danh mục được xử lý | Shop không biết vì sao ngừng bán | `feature/shop-moderation-notifications` |
| Hoàn tiền VNPay thất bại, VNPay không trả lời truy vấn thì không chuyển khoản tay được | Khách không nhận được tiền hoàn | `feature/verified-manual-refund` |
| Google gỡ model Gemini đang dùng thì sản phẩm không được sàng lọc | Hàng cấm không bị chặn tự động | `bugfix/gemini-missing-model` |

## 4. Vẫn giả lập hoặc chưa kiểm được

| Phần | Lý do | Cần gì để chạy |
|---|---|---|
| IPN đi thẳng từ VNPay về máy | Máy dev không có địa chỉ công khai; script lấy tham số VNPay đã ký rồi gửi lại | Tên miền hoặc ngrok, khai ở trang quản trị VNPay |
| Hoàn tiền qua API VNPay | Tài khoản sandbox trả mã 99 cho mọi yêu cầu | VNPay bật quyền hoàn tiền |
| Chuyển khoản thật, SePay báo về | Chưa có khóa SePay | Khóa webhook, địa chỉ công khai, chuyển thử 1.000đ |
| Tạo vận đơn GHN, webhook hành trình thật | Khóa GHN trong `.env` là của môi trường thật, tạo vận đơn là gọi shipper tới | Token GHN môi trường thử |
| ViettelPost, J&T, tra tên chủ tài khoản ngân hàng | Chưa nối | Hợp đồng với từng bên |
| KYC có khuôn mặt thật | Thẻ giả không có mặt người nên luôn có tín hiệu nghi giả | Lần chạy 2026-11-25 đã kiểm phần này |
| Đăng nhập Google, Zalo | Cần tài khoản cá nhân; Zalo cần tên miền thật | Người kiểm thao tác |

## 5. Người kiểm cần làm

Mở giao diện theo từng kịch bản, đúng thì báo để tick cột **Chạy**. Các ca dưới đây đã đạt khi chạy tự động nên mục đích là xem màn hình có đúng và dễ dùng không.

| Use case | Kịch bản | Đã chạy tự động | Kết quả |
|---|---|---|---|
| UC-PAY-01, 03 | [C3](kich-ban-2026-11-28-c3.md), [sổ cái](kich-ban-so-cai.md) | `VIETQR` `VNPAY` `SWITCH` `VNPAY_SANDBOX` `SEPAY_WEBHOOK` | Đạt, trừ hoàn tiền qua API VNPay |
| UC-LOG-01, 02, 03, 15, 16 · UC-ORD-09 | [C4](kich-ban-2026-11-28-c4.md), [C5](kich-ban-2026-11-30-c5.md) | `COD` `LOST` `FEES` | Đạt, vận đơn giả lập |
| UC-CAT-09 đến 13, 17 | [Tài khoản và đăng bán](kich-ban-tai-khoan-va-dang-ban.md) | `PRODUCT` `AI` | Đạt |
| UC-SUP-01 đến 04 · UC-ORD-10, 11, 12 | [C8](kich-ban-2026-12-04-c8.md), [C5](kich-ban-2026-11-30-c5.md) | `RETURN` `SUPPORT` `COD` `AUTO_COMPLETE` | Đạt |
| UC-VND-20 · UC-ADM-04, 05 | [C9](kich-ban-2026-11-28-c9.md) | `WITHDRAW` `WITHDRAW_LIMITS` | Đạt |
| UC-SOC-06 · UC-NOT-03 | [Chức năng chung](kich-ban-2026-11-16-chuc-nang-chung.md), [C11](kich-ban-2026-12-06-c11.md) | `CHAT` | Đạt; thư chưa xem trên Gmail |
| UC-AUTH-03 | [Tài khoản và đăng bán](kich-ban-tai-khoan-va-dang-ban.md) | Không | Chưa chạy, cần tài khoản Google |
| UC-AUTH-06, 08, 10, 11 | [Tài khoản và đăng bán](kich-ban-tai-khoan-va-dang-ban.md) | `ACCOUNT` | Đạt |
| UC-CAT-08 · UC-ADM-07, 12 | [Chức năng chung](kich-ban-2026-11-16-chuc-nang-chung.md), [rà soát](kich-ban-ra-soat.md) | `ADMIN` | Đạt |
| UC-PRO-04, 05, 06, 08, 09, 10 | [C6](kich-ban-2026-11-28-c6.md), [chức năng chung](kich-ban-2026-11-16-chuc-nang-chung.md) | `PROMO` | Đạt |

## 6. Chạy lại ngày 2026-12-25

Chạy sau khi sửa xong [plan đồng bộ toàn diện](../../plan/2026-12-24/dong-bo-toan-dien/README.md), migration tới `V49`, mọi dịch vụ ngoài ở chế độ giả lập.
Vẫn do script và trình duyệt tự động làm, **chưa ai thao tác tay**.

| Phép kiểm | Kết quả |
|---|---|
| 18 luồng của `real-run.mjs`, thêm hai luồng mới `HANDOVER` và `SUSPENDED_SHOP` | 155 / 155 phép kiểm đạt |
| Đối chiếu sổ cái sau các luồng tiền | 8 khối, không dòng lệch |
| Mở mọi trang của khách, người mua, shop, Admin × 2 khổ với backend thật; hai trình duyệt nhắn tin | Đạt |
| 9 giao diện màu × tiếng Việt, tiếng Anh × 2 khổ trên 8 trang vừa đổi chữ | Không tràn ngang, không trang trống |
| Câu SQL tua thời gian ở [README bộ kịch bản](toan-dien/README.md) mục 4 | Câu nào cũng chạy được. Đã xem tác vụ phản ứng đúng với: phiên quá 15 phút, đơn quá 24 giờ chưa xác nhận, trễ bàn giao, hết hạn đình chỉ |
| Test tự động: backend, web, AI Worker, Playwright | Đạt |

Lần chạy này tìm thêm 4 nhóm lỗi, đã sửa:

| Lỗi | Ảnh hưởng | Nhánh |
|---|---|---|
| Trang sản phẩm và trang shop còn mở tới 10 phút sau khi khóa shop, vì lấy từ bộ nhớ đệm | Khách vẫn xem được hàng của shop đã khóa (không đặt mua được) | `bugfix/suspended-shop-cached-pages` |
| 7 cảnh báo gửi nhân viên dẫn tới trang không tồn tại | Bấm vào báo cần hoàn tiền thì gặp "Không tìm thấy trang" | `bugfix/dead-alert-links` |
| Ví shop, tệp CSV, tiêu đề cột còn "escrow", "GMV", "Gross", "Net", mã trạng thái | Người dùng không hiểu | `bugfix/leftover-wording`, `bugfix/dead-alert-links` |
| Tên cột mới dài hơn đẩy nút của bảng banner ra ngoài màn 1280 px | Phải cuộn ngang mới bấm được | `bugfix/leftover-wording` |
