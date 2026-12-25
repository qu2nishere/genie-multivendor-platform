# BỘ PLAN ĐỒNG BỘ TOÀN DIỆN 2026-12-24

Bộ này xử lý kết quả lần quét ngày 2026-12-24: lỗi nghiệp vụ, chữ khó hiểu, trang chính sách hứa sai, tài liệu lệch. Đi kèm [bộ kịch bản kiểm thử 87 use case](../../../docs/kiem-thu/toan-dien/README.md). **Mới có kế hoạch, chưa sửa dòng code nào.**

| Plan | Nội dung | Mã task | Tiến độ |
|---|---|---|---|
| [Lỗi nghiệp vụ](./plan_logic.md) | Shop bị khóa vẫn bán được, trạng thái trả hàng, trạng thái shop, xác minh danh tính, số liệu sai | `SLxx.yy` | [progress_logic.md](./progress_logic.md) |
| [Chữ giao diện](./plan_chu_giao_dien.md) | Từ kỹ thuật, mã thô, chính tả; [bảng thay 172 khóa](./bang_thay_chu.md) | `CUxx.yy` | [progress_chu_giao_dien.md](./progress_chu_giao_dien.md) |
| [Trang chính sách](./plan_chinh_sach.md) | Lời hứa và con số trái với hệ thống | `CSxx.yy` | [progress_chinh_sach.md](./progress_chinh_sach.md) |
| [Tài liệu](./plan_tai_lieu.md) | Google và Zalo thay Apple, API sai, ghi chú cũ, phép kiểm chống lệch | `TLxx.yy` | [progress_tai_lieu.md](./progress_tai_lieu.md) |
| [Nghiệm thu](./plan_nghiem_thu.md) | Chạy tay 40 use case còn thiếu, dịch vụ thật, tổng kết | `NTxx.yy` | [progress_nghiem_thu.md](./progress_nghiem_thu.md) |

## Quyết định đã chốt

Chốt để bắt tay làm ngay. Nhóm muốn đổi điều nào thì sửa ở đây trước, rồi sửa plan liên quan.

| # | Quyết định | Vì sao |
|---|---|---|
| 1 | Shop có chủ bị khóa hoặc chưa xác minh thì không mua được ở mọi lối | Trang tìm kiếm đã làm vậy, giỏ thì chưa |
| 2 | Khóa shop không hủy ngay đơn đang có; khách được báo và hủy được; trễ quá 7 ngày thì theo quyết định 12 | Shop có thể được mở lại sau vài ngày |
| 3 | Hàng giả hoàn 100%, không phải 200% | Hệ thống và đặc tả chỉ hoàn 100% |
| 4 | Không nhận trả hàng vì "đổi ý" | Không có trong đặc tả, không có trong danh sách lý do |
| 5 | Hoàn một phần nghĩa là trả một phần món hoặc số lượng | Đúng với policy tiền |
| 6 | Đăng nhập nhanh là Google và Zalo | Code làm hai cổng này |
| 7 | Bỏ các bước nháy mắt, quay đầu khi chụp ảnh | Hệ thống không kiểm được, giữ lại là nói sai |
| 8 | Hiện "Đang hoạt động" theo kết nối thật; không có thì không hiện | Backend đã có sẵn dữ liệu |
| 9 | Người bán thấy "xác minh danh tính"; Admin giữ chữ "KYC" | Hai nhóm người đọc khác nhau |
| 10 | Flash Sale giảm ít nhất 15% so với giá đang bán | Chưa có lịch sử giá 30 ngày |
| 11 | Sàn chưa khấu trừ thuế thay người bán | Chưa làm chức năng này |
| 12 | Đơn trễ hạn bàn giao: nhắc shop, báo khách; **trễ đủ 7 ngày thì tự hủy** và hoàn 100% | Shop trễ vài giờ không bị phạt oan, tiền của khách không bị treo |
| 13 | Đơn tự hủy vì trễ tính là lỗi của shop | Tỷ lệ hủy đơn phản ánh đúng |
| 14 | Bỏ trang tuyển dụng, đường dây nóng, "điểm uy tín", quảng cáo trả phí | Không có thật |

## Thứ tự làm chung

| Đợt | Giai đoạn | Vì sao đặt ở đây |
|---|---|---|
| 1 | NT00, NT01, SL00, CU01, TL01 | Có mốc so sánh, test đỏ và từ điển trước khi sửa |
| 2 | SL01, SL02, SL07 | Liên quan tới tiền của khách |
| 3 | SL03, SL04, SL05 | Thông tin sai trên màn hình |
| 4 | CU02 đến CU06 | Sửa `vi.json` lần lượt, sau khi SL đã thêm khóa mới |
| 5 | CS01 đến CS03, CS05 | Dùng từ điển và luật đã chốt |
| 6 | TL02 đến TL05 | Tài liệu lệch từ trước; phần đi cùng thay đổi mới (TL08) làm ngay trong PR của từng giai đoạn |
| 7 | SL06, CU07, CS04, TL06 | Phép kiểm chỉ xanh khi các phần trên đã sửa |
| 8 | NT02 đến NT08 | Nghiệm thu trên bản đã sửa |
| 9 | TL07, NT09 | Chốt trạng thái và tổng kết |

Chia bốn người: một người SL phần backend, một người SL phần web và CU, một người CS, một người TL. Đợt 8 đổi chéo.

## Lỗi nào sửa ở đâu

| # | Lỗi | Mức độ | Giai đoạn |
|---|---|---|---|
| 1 | Hàng của shop bị khóa vẫn đặt mua được từ giỏ | Nghiêm trọng | SL01 |
| 2 | Yêu cầu trả hàng hiện khóa dịch thô hoặc lý do đóng sai | Cao | SL02 |
| 3 | "Kiểm tra người thật" không kiểm gì | Cao | SL04 |
| 4 | Trang chính sách hứa hoàn 200%, đổi ý, 24/7, đường dây nóng | Cao | CS01, CS02 |
| 5 | Quy chế ghi khấu trừ thuế, điểm uy tín, cam kết 99,5% | Cao | CS03 |
| 6 | Văn bản luật trích dẫn có thể đã được thay | Cao | CS05 |
| 7 | 40 use case chưa ai chạy tay | Cao | NT02 đến NT06 |
| 8 | Shop luôn hiện "Online" | Trung bình | SL03 |
| 9 | Khoảng thời gian ghi cứng, "Bị từ chối" hiện thành "Đã ẩn" | Trung bình | SL05 |
| 10 | Mã quyền, mã hành động, mã vi phạm in thẳng ra màn Admin | Trung bình | CU05 |
| 11 | Từ kỹ thuật ở trang người mua và Kênh Người bán | Trung bình | CU03, CU04 |
| 12 | Tài liệu ghi Apple, sai đường dẫn API, ghi vector khuôn mặt | Trung bình | TL02 đến TL04 |
| 13 | Khối Flash Sale hiện hàng đã khóa, đã ẩn | Cao | SL01 |
| 14 | Đơn shop không bàn giao bị treo | Cao | SL07 |
| 15 | Chính tả lẫn lộn, ghi chú code cũ | Thấp | CU06, TL05 |

## Đính chính báo cáo quét

- **"Hoàn tiền một phần" có tồn tại**, theo món hoặc số lượng. Chỉ sai ở chỗ trang chính sách viết như sàn ra phán quyết giảm giá.
- **"Giao dịch chưa khớp" có trong đặc tả** (UC-ADM-06), không phải tính năng thừa.
- **Lỗi 1, 13, 14 chưa có trong báo cáo quét.** Tìm thấy khi đọc code, chưa tái hiện trên trình duyệt; SL00 làm việc đó.

## Không sửa trong bộ này

- Kiểm người thật bằng nhiều khung hình, dò khuôn mặt trùng giữa các hồ sơ (`FACE_DUPLICATE`, AI Worker chưa làm), lưu vector khuôn mặt, đăng nhập Apple, khấu trừ thuế, lịch sử giá 30 ngày: để cho bản DATN.
- ViettelPost, J&T và tra tên chủ tài khoản ngân hàng vẫn giả lập.
- Chạy production lần đầu: làm theo tài liệu trong `deploy/`, ngoài bộ plan này.

## Quy tắc chung

- Mỗi giai đoạn một nhánh, một PR vào `develop`, tối đa khoảng 400 dòng; dài hơn thì tách.
- Đổi API, luật tiền, trạng thái hay cấu hình thì sửa tài liệu trong cùng PR, theo bảng TL08 ở [plan_tai_lieu.md](./plan_tai_lieu.md). PR thiếu tài liệu thì chưa duyệt.
- Trước khi báo xong: `npm run verify` (web), `./mvnw verify` (backend), `node scripts/check-docs.mjs`.
- Xong task thì tick ở file tiến độ, ghi một dòng nhật ký có mã PR.
