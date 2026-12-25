# TIẾN ĐỘ: NGHIỆM THU

| | |
|---|---|
| Plan | [plan_nghiem_thu.md](./plan_nghiem_thu.md) |
| Cập nhật | 2026-12-25 |
| Trạng thái | Đang làm (6/26) |

`[ ]` chưa làm · `[~]` đang làm · `[x]` xong · `[-]` bỏ, kèm lý do

## Tổng quan

| Giai đoạn | Nội dung | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---|---|---|---|---|---|
| NT00 | Chuẩn bị | 4 | 3 | | — | Đang làm |
| NT01 | Chạy nhanh trước khi sửa | 2 | 2 | | — | Xong |
| NT02 | Tài khoản | 1 | 0 | | — | Chưa làm |
| NT03 | Sản phẩm và danh mục | 2 | 0 | | — | Chưa làm |
| NT04 | Đơn hàng, thanh toán, vận chuyển | 4 | 0 | | — | Chưa làm |
| NT05 | Khuyến mãi, đánh giá, trả hàng | 3 | 0 | | — | Chưa làm |
| NT06 | Quản trị | 1 | 0 | | — | Chưa làm |
| NT07 | Dịch vụ thật | 4 | 0 | | — | Chưa làm |
| NT08 | Các use case đã tick trước đây | 2 | 1 | | — | Đang làm |
| NT09 | Tổng kết | 3 | 0 | | — | Đang làm |
| **Tổng** | | **26** | **6** | | | |

## Công việc

### NT00. Chuẩn bị

- [x] **NT00.01** Dựng môi trường theo README kịch bản, nạp dữ liệu mẫu, đăng nhập đủ các vai
- [x] **NT00.02** Chạy thử các câu SQL tua thời gian trên CSDL tạm. **Các câu này mới được đối chiếu tên cột, chưa chạy lần nào.**
- [x] **NT00.03** Chạy `npm run verify`, `npm run test:e2e`, `./mvnw clean verify`; đỏ thì dừng, sửa trước
- [ ] **NT00.04** Chia người: mỗi người một vai chính và một phân hệ không phải mình viết

### NT01. Chạy nhanh trước khi sửa

- [-] **NT01.01** Chạy 10 luồng E2E trong 08-xuyen-suot.md để có mốc so sánh *(đã sửa xong trước khi chạy, lấy lần chạy 2026-12-24 làm mốc)*
- [x] **NT01.02** Ghi lỗi mới tìm được vào README bộ plan, xếp mức độ, đưa vào đúng plan

### NT02. Tài khoản

- [ ] **NT02.01** UC-AUTH-03 (Google bằng tài khoản cá nhân; Zalo chờ tên miền), 06, 08, 10, 11

### NT03. Sản phẩm và danh mục

- [ ] **NT03.01** UC-CAT-08, 09, 10, 11
- [ ] **NT03.02** UC-CAT-12, 13, 17

### NT04. Đơn hàng, thanh toán, vận chuyển

- [ ] **NT04.01** UC-ORD-09, 10, 11, 12
- [ ] **NT04.02** UC-PAY-01, 03
- [ ] **NT04.03** UC-LOG-01, 02, 03, 15, 16
- [ ] **NT04.04** UC-VND-20

### NT05. Khuyến mãi, đánh giá, trả hàng

- [ ] **NT05.01** UC-PRO-04, 05, 06, 08, 09, 10
- [ ] **NT05.02** UC-SOC-06, UC-NOT-03
- [ ] **NT05.03** UC-SUP-01, 02, 03, 04

### NT06. Quản trị

- [ ] **NT06.01** UC-ADM-04, 05, 07, 12

### NT07. Dịch vụ thật

- [ ] **NT07.01** VNPay gọi IPN về máy chủ
- [ ] **NT07.02** Hoàn tiền VNPay; lần trước trả mã 99
- [ ] **NT07.03** SePay với chuyển khoản thật số tiền nhỏ
- [ ] **NT07.04** Tạo vận đơn GHN và nhận webhook

### NT08. Các use case đã tick trước đây

- [ ] **NT08.01** 47 use case đã có cột Chạy: chạy lại ca Chính và mọi ca có ghi mã plan, vì code vừa đổi
- [x] **NT08.02** Chạy 9 giao diện màu và hai ngôn ngữ trên các trang đã sửa chữ

### NT09. Tổng kết

- [~] **NT09.01** Chạy lại 10 luồng E2E, so với NT01 *(phần tự động đạt, chờ chạy tay 10 luồng)*
- [~] **NT09.02** Cập nhật checklist, Usecase.md, Excel, `docs/kiem-thu/README.md` *(chờ kết quả chạy tay)*
- [~] **NT09.03** Viết một trang tổng kết: số ca đạt, hỏng, bỏ qua; giới hạn còn lại; phần nào giả lập *(có bản tự động ở ket-qua-chay-that.md mục 6)*

## Ca hỏng

| Mã ca | Kết quả thật | Mức độ | Việc sửa | Chạy lại |
|---|---|---|---|---|
| | | | | |

## Nhật ký

| Ngày | Việc | PR |
|---|---|---|
| 2026-12-24 | Lập plan, chưa sửa code | |
| 2026-12-25 | NT00.01–03, NT08.02 làm bằng script: hai luồng mới `HANDOVER`, `SUSPENDED_SHOP`; tìm thêm 4 nhóm lỗi và đã sửa ([kết quả](../../../docs/kiem-thu/ket-qua-chay-that.md)). NT02–NT07, NT08.01, NT09 chờ người thao tác và khóa dịch vụ thật | |
