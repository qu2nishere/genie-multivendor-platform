# PLAN NGHIỆM THU

| | |
|---|---|
| Ngày lập | 2026-12-24 |
| Mã task | `NTxx.yy` |
| Theo dõi | [progress_nghiem_thu.md](./progress_nghiem_thu.md) |
| Mục lục bộ plan | [README.md](./README.md) |
| Kịch bản | [Kiểm thử toàn diện](../../../docs/kiem-thu/toan-dien/README.md): 839 ca, đủ 87 use case |
| Mục tiêu | 40 use case còn thiếu cột **Chạy** được người trong nhóm tự thao tác và ghi kết quả |
| Trạng thái | Chưa làm |

## 1. Quy tắc

- Cột **Chạy** chỉ tick khi người thật đã thao tác trên giao diện với backend thật. Test tự động không thay được.
- Người chạy không phải người viết phần đó.
- Ca hỏng: ghi mã ca, bước, kết quả thật, ảnh màn hình, thời điểm; tạo việc sửa; sửa xong chạy lại ca đó và các ca Chính của cùng use case.
- Dịch vụ giả lập phải ghi "giả lập" trong kết quả.

**Điều kiện một use case đạt:** mọi ca Chính, Quyền, Đồng thời đạt; ca Biên, Sai dữ liệu, Hết hạn, Sự cố không còn lỗi Nghiêm trọng hoặc Cao; lỗi còn lại có việc theo dõi.

## 2. Công việc

### NT00. Chuẩn bị

- **NT00.01** Dựng môi trường theo README kịch bản, nạp dữ liệu mẫu, đăng nhập đủ các vai.
- **NT00.02** Chạy thử các câu SQL tua thời gian trên CSDL tạm. **Các câu này mới được đối chiếu tên cột, chưa chạy lần nào.**
- **NT00.03** Chạy `npm run verify`, `npm run test:e2e`, `./mvnw clean verify`; đỏ thì dừng, sửa trước.
- **NT00.04** Chia người: mỗi người một vai chính và một phân hệ không phải mình viết.

### NT01. Chạy nhanh trước khi sửa

- **NT01.01** Chạy 10 luồng E2E trong [08-xuyen-suot.md](../../../docs/kiem-thu/toan-dien/08-xuyen-suot.md) để có mốc so sánh.
- **NT01.02** Ghi lỗi mới tìm được vào README bộ plan, xếp mức độ, đưa vào đúng plan.

### NT02. Tài khoản

- **NT02.01** UC-AUTH-03 (Google bằng tài khoản cá nhân; Zalo chờ tên miền), 06, 08, 10, 11.

### NT03. Sản phẩm và danh mục

- **NT03.01** UC-CAT-08, 09, 10, 11.
- **NT03.02** UC-CAT-12, 13, 17.

### NT04. Đơn hàng, thanh toán, vận chuyển

- **NT04.01** UC-ORD-09, 10, 11, 12.
- **NT04.02** UC-PAY-01, 03.
- **NT04.03** UC-LOG-01, 02, 03, 15, 16.
- **NT04.04** UC-VND-20.

### NT05. Khuyến mãi, đánh giá, trả hàng

- **NT05.01** UC-PRO-04, 05, 06, 08, 09, 10.
- **NT05.02** UC-SOC-06, UC-NOT-03.
- **NT05.03** UC-SUP-01, 02, 03, 04.

### NT06. Quản trị

- **NT06.01** UC-ADM-04, 05, 07, 12.

### NT07. Dịch vụ thật

| Task | Việc | Cần có |
|---|---|---|
| **NT07.01** | VNPay gọi IPN về máy chủ | Địa chỉ công khai, khai ở cổng thử nghiệm |
| **NT07.02** | Hoàn tiền VNPay; lần trước trả mã 99 | Tài khoản thử nghiệm được bật hoàn tiền |
| **NT07.03** | SePay với chuyển khoản thật số tiền nhỏ | Tài khoản ngân hàng đã nối SePay |
| **NT07.04** | Tạo vận đơn GHN và nhận webhook | Khóa GHN, địa chỉ công khai |

Không có điều kiện thì ghi `[-]` kèm lý do. ViettelPost, J&T và tra tên chủ tài khoản ngân hàng luôn giả lập, không nghiệm thu như dịch vụ thật.

### NT08. Các use case đã tick trước đây

- **NT08.01** 47 use case đã có cột Chạy: chạy lại ca Chính và mọi ca có ghi mã plan, vì code vừa đổi.
- **NT08.02** Chạy 9 giao diện màu và hai ngôn ngữ trên các trang đã sửa chữ.

### NT09. Tổng kết

- **NT09.01** Chạy lại 10 luồng E2E, so với NT01.
- **NT09.02** Cập nhật checklist, Usecase.md, Excel, `docs/kiem-thu/README.md`.
- **NT09.03** Viết một trang tổng kết: số ca đạt, hỏng, bỏ qua; giới hạn còn lại; phần nào giả lập.

**Xong khi:** 87 use case có kết quả; không còn lỗi Nghiêm trọng hoặc Cao đang mở.

## 3. Rủi ro

| Rủi ro | Cách xử lý |
|---|---|
| Dữ liệu ca trước làm hỏng ca sau | Mỗi use case dùng tài khoản và đơn riêng; nạp lại dữ liệu mẫu giữa các buổi |
| Tua thời gian bằng SQL làm sai ví | Chỉ sửa cột thời gian; không động vào `vendor_wallets`, sổ cái |
| Không đủ thời gian chạy 839 ca | Thứ tự ưu tiên: ca Chính, Đồng thời, Quyền; rồi Hết hạn, Sự cố; cuối cùng Biên, Giao diện |
