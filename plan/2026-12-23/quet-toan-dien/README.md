# BỘ PLAN SAU LẦN QUÉT TOÀN DIỆN 2026-12-23

Lần quét chạy hệ thống thật trên CSDL tạm: khoảng 70 trang ở khổ 1280 và 360 px, luồng đặt hàng qua API, kèm đọc code. Bộ này gồm 4 plan, mỗi plan có file tiến độ riêng.

| Plan | Nội dung | Mã task | Tiến độ |
|---|---|---|---|
| [Backend và dữ liệu](./plan_backend.md) | Giới hạn tần suất, đổi email, chỉ mục CSDL, tên biến thể, bộ đếm, đánh giá đơn COD | `Nxx.yy` | [progress_backend.md](./progress_backend.md) |
| [Giao diện](./plan_giao_dien.md) | Danh sách thả xuống, hộp thoại, ô ngày, phân trang, bộ lọc, CSS, chữ sai | `Uxx.yy` | [progress_giao_dien.md](./progress_giao_dien.md) |
| [Chạy thật](./plan_chay_that.md) | VNPay, SePay, GHN, KYC, Gemini, trả hàng, rút tiền, chat, 9 theme | `Kxx.yy` | [progress_chay_that.md](./progress_chay_that.md) |
| [Tài liệu](./plan_tai_lieu.md) | Sửa chỗ đã lệch trong `docs/`, thêm phép kiểm để không lệch lại | `Txx.yy` | [progress_tai_lieu.md](./progress_tai_lieu.md) |

## Thứ tự làm chung

| Đợt | Giai đoạn | Vì sao đặt ở đây |
|---|---|---|
| 1 | N00, U00, T00, T01 | Sửa tài liệu cho các quyết định và có phép kiểm lệch trước khi đụng code |
| 2 | N01, U01, U02 | Ba lỗi người dùng gặp nhiều nhất: trang trả lỗi 500, danh sách bị cắt, mất dữ liệu đang nhập |
| 3 | N02, N03, U03, U04 | Đổi email, chỉ mục CSDL, ô ngày, phân trang |
| 4 | N04 đến N08, U05 | Dữ liệu sai hoặc thiếu; bộ lọc cần API của N08 |
| 5 | U06, U07, U08, N09 | CSS, chữ, test chống lỗi quay lại, dọn code |
| 6 | T02 đến T08 | Đồng bộ phần tài liệu lệch từ trước |
| 7 | N10, K00 đến K09 | Chạy hết test rồi chạy thật với dịch vụ ngoài |
| 8 | T09 | Kiểm tài liệu lần cuối, cập nhật trạng thái use case |

N và U có thể chia hai người làm song song. Trong cùng một plan, các nhánh xếp chồng theo thứ tự trên.

## Lỗi nào sửa ở đâu

| # | Lỗi | Mức độ | Giai đoạn |
|---|---|---|---|
| 1 | Mọi khách dùng chung một hạn mức 60 lượt/phút nên trang danh mục, tìm kiếm trả lỗi 500 | Nghiêm trọng | N01 |
| 2 | Đổi email đăng nhập chưa có backend | Cao | N02 |
| 3 | Khoảng 55 khóa ngoại không có chỉ mục | Cao | N03 |
| 4 | Hộp thoại đóng khi bấm Esc, mất dữ liệu đang nhập | Cao | U02 |
| 5 | Danh sách thả xuống bị cắt trong hộp thoại và khung bảng | Cao | U01 |
| 6 | Các bảng chỉ tải 50 đến 100 dòng đầu, không có phân trang | Cao | U04 |
| 7 | Shop thấy mã SKU thay cho tên biến thể | Trung bình | N04 |
| 8 | Cột Số đơn, Cảnh báo và bộ đếm ở `GET /me` luôn bằng 0 | Trung bình | N05 |
| 9 | Khách COD đã nhận hàng chưa đánh giá được | Trung bình | N06 |
| 10 | Gõ `%` ở ô tìm của Admin ra cả danh sách | Trung bình | N07 |
| 11 | Banner nhận ngày đã qua; tên danh mục của banner để trống | Trung bình | N05, N07 |
| 12 | Trang sản phẩm hiện `size`, `material` thay cho tên thuộc tính | Trung bình | N07 |
| 13 | Shop không nhận email khi kiện hàng bị thất lạc | Thấp | N08 |
| 14 | Thiếu bộ lọc ngày, loại, hãng, trạng thái | Trung bình | N08, U05 |
| 15 | Ô chọn ngày cho chọn ngày đã qua, mỗi màn một kiểu | Trung bình | U03 |
| 16 | Nhãn shop che chữ, bảng banner bị cắt, ô ngày Flash Sale tràn, đầu trang Seller chiếm nửa màn hình | Trung bình | U06 |
| 17 | Backend lỗi thì trang danh mục, shop, chiến dịch báo "không tìm thấy", trang khác trả trang trắng | Trung bình | N01 |
| 18 | Chữ và số sai: "2,8tr+ người bán", "5% trên GMV", nhãn vai trò shop, tỷ lệ chuyển đổi trên 100% | Thấp | U07 |
| 19 | Dịch vụ ngoài và nhiều luồng chưa chạy thật | Cao | Plan chạy thật |
| 20 | `docs/`, `CLAUDE.md` lệch với code | Trung bình | Plan tài liệu |

## Đính chính báo cáo quét

- **Thông báo giảm giá không phải phần thiếu.** [BAO_CAO_PHAM_VI_MVP.md](../../../docs/Document/BAO_CAO_PHAM_VI_MVP.md) đã đưa nó ra ngoài phạm vi TLCN. Ứng dụng di động cũng vậy.
- Lỗi 401 xuất hiện một lần mỗi lần tải trang là do cơ chế làm mới phiên, không phải lỗi.

## Lỗi tìm thêm khi làm

Không có trong báo cáo quét. Mỗi lỗi một nhánh, có test chặn lỗi quay lại.

| Lỗi | Nhánh |
|---|---|
| Shop còn tiền vẫn xóa được tài khoản | `bugfix/deletion-with-wallet-balance` |
| Chuyển khoản lại mã đã trả, hoặc trả vào mã cũ sau khi đổi cách thanh toán: không có lệnh hoàn | `bugfix/repeated-transfer-refund` |
| Kết quả kiểm duyệt của AI bị bỏ qua khi về quá nhanh | `bugfix/screening-result-dropped` |
| Mặt sau CCCD sai số kiểm tra vẫn được tự duyệt | `bugfix/kyc-invalid-mrz` |
| GHN từ chối báo phí khi khai giá trên 500.000đ | `bugfix/ghn-declared-value-limit` |
| Thanh toán lại VNPay bị trùng mã | `bugfix/vnpay-retry-new-code` |
| Lỗi hoàn tiền VNPay luôn ghi "sai chữ ký" | `bugfix/vnpay-refund-error-reason` |
| Khoản đòi hãng đã bỏ qua tự mở lại | `bugfix/dismissed-lost-parcel` |
| Bản production không khởi động, ảnh và phiếu gửi hàng bị chặn | `bugfix/production-image-previews` |
| Tải lại nhanh hoặc mở hai tab thì bị đăng xuất | `bugfix/session-refresh-race` |
| Ô số lượng không hiện viền khi dùng bàn phím | `bugfix/focus-and-contrast` |
| Đối soát báo nhầm đơn đang chờ hoàn tiền | `bugfix/reconciliation-refund-in-progress` |
| Vận đơn GHN không khai giá trị hàng nên mất hàng chỉ được đền mức tối thiểu | `bugfix/ghn-shipment-declared-value` |
| Hồ sơ mở shop kẹt `PENDING` khi backend tắt ngay sau khi nộp | `bugfix/kyc-stuck-pending` |
| Shop không được báo khi sản phẩm bị khóa, đề xuất danh mục được xử lý | `feature/shop-moderation-notifications` |
| Hoàn tiền VNPay thất bại, VNPay không trả lời truy vấn thì không chuyển khoản tay được | `feature/verified-manual-refund` |
| Google gỡ model Gemini đang dùng thì sản phẩm không được sàng lọc | `bugfix/gemini-missing-model` |

## Không sửa trong bộ plan này

| Phần | Lý do |
|---|---|
| Sự kiện `UserRegisteredEvent`, `AccountLockedEvent`, `ShopVerifiedEvent` chưa ai nghe | Phát ra không gây hại, chưa có nghiệp vụ nào cần |
| Mã nhật ký `MFA_*` chưa dùng | Để dành cho DATN; quy ước là chỉ thêm, không bỏ enum |
| `GET /admin/permission-catalog` chưa có màn hình gọi | Web giữ danh sách 13 quyền trong code và đang đúng |
| Chiến dịch 12.12 hiện 0 sản phẩm | Dữ liệu mẫu không có sản phẩm nào giảm từ 45% và chiến dịch đã hết hạn |

## Quy tắc chung cho cả 4 plan

1. **Tài liệu đi cùng code.** PR đổi API, bảng, luật hay cấu hình phải sửa file tương ứng trong `docs/` ngay trong PR đó. Luật tiền: sửa policy trước.
2. **Test đỏ trước**, rồi mới sửa. Lỗi giao diện thì dùng test Playwright hoặc ảnh chụp trước và sau.
3. Không sửa migration đã merge. Số tiếp theo là **V47**.
4. Chỉ thêm, không đổi tên bảng, cột, enum, mã use case.
5. PR vào `develop`; commit bằng tiếng Anh; không có dòng đồng tác giả hay dấu vết AI.
6. Chỉ commit, push khi chủ dự án yêu cầu.
7. Ô **Chạy** của use case chỉ tick khi người dùng đã tự thao tác và xác nhận đúng.
