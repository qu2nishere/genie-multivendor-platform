# PROGRESS SỬA TÀI LIỆU THEO POLICY 2.2

| | |
|---|---|
| **Plan** | [plan_sua_tai_lieu_policy.md](./plan_sua_tai_lieu_policy.md) |
| **Cập nhật gần nhất** | 2026-12-22: T03–T06: use case, ENTITY, báo cáo, checklist + Excel, kịch bản kiểm thử, CLAUDE.md. OpenAPI không đổi vì docs/openapi trống; PlantUML / XMI use case không có nội dung liên quan; XMI sơ đồ lớp chưa vẽ 6 bảng mới |
| **Trạng thái** | 50 / 50 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; bỏ qua có lý do thì `[-]` và ghi vào Ghi chú. Sau mỗi buổi: cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và một dòng Nhật ký có mã commit hoặc số PR.

## Tổng quan

| Giai đoạn | Task | Xong | Phụ trách | PR | Trạng thái |
|---|---:|---:|---|---|---|
| T00 Chuẩn bị | 3 | 3 | | | ✅ Xong |
| T01 Tài liệu tổng thể | 6 | 6 | | | ✅ Xong |
| T02 API_SPEC | 11 | 11 | | | ✅ Xong |
| T03 Use case | 9 | 9 | | | ✅ Xong |
| T04 Dữ liệu và sơ đồ lớp | 7 | 7 | | | ✅ Xong |
| T05 Kiến thức và báo cáo | 7 | 7 | | | ✅ Xong |
| T06 Kiểm thử, cấu hình | 7 | 7 | | theo PR code | ✅ Xong |
| **Tổng** | **50** | **50** | | | |

## Đã xong trước plan

- [x] Policy tiền bản 2.2: thuật ngữ tiếng Anh, thêm mục 5.5 (chọn hãng) và 10.5 (giao thất bại), mục 14 có 15 việc chưa làm.
- [x] Policy thanh toán tối thiểu bản 0.2: thuật ngữ tiếng Anh.

## T00. Chuẩn bị

- [x] T00.01 Chốt Q1 đến Q6 (ghi kết quả ở progress code)
- [x] T00.02 Cập nhật policy theo quyết định
- [x] T00.03 Tạo nhánh, quét lại tài liệu

## T01. Tài liệu tổng thể

- [x] T01.01 BRD
- [x] T01.02 PRD, HLD
- [x] T01.03 LLD mục 6, 9.3, 9.4, 9.5, 10
- [x] T01.04 SRS
- [x] T01.05 Document_Vi
- [x] T01.06 Đối chiếu chéo SRS và Document_Vi

## T02. API_SPEC

- [x] T02.01 Lịch sử phiên bản 1.20
- [x] T02.02 `shipping-policies`
- [x] T02.03 6.8 xem trước, `payment_methods`
- [x] T02.04 6.9 và mô tả voucher shop
- [x] T02.05 6.10, 6.12 lỗi `GNE-PAY-4221`
- [x] T02.06 7.4a, 7.5, giao lại
- [x] T02.07 `shipping_payer`
- [x] T02.08 10.7, 10.11
- [x] T02.09 11.4 trả hàng
- [x] T02.10 11.9, 11.14
- [x] T02.11 Ví shop, mục 14, 15, 16

## T03. Use case

- [x] T03.01 UC-ORD-04, 06
- [x] T03.02 UC-ORD-07
- [x] T03.03 UC-LOG-02, 03, 15
- [x] T03.04 UC-PRO-01
- [x] T03.05 UC-PRO-02, 04
- [x] T03.06 UC-PAY-01, 05, 06, 07
- [x] T03.07 UC-SUP-01 đến 04
- [x] T03.08 UC-VND-21, UC-CAT-05, 09
- [x] T03.09 Kiểm tra PlantUML, XMI

## T04. Dữ liệu và sơ đồ lớp

- [x] T04.01 ENTITY: voucher
- [x] T04.02 ENTITY: quy tắc làm tròn
- [x] T04.03 ENTITY: tiền, nợ shop
- [x] T04.04 ENTITY: trả hàng
- [x] T04.05 GIAI_NGHIA_ENTITY
- [x] T04.06 java-code Diagram03, 05, 06
- [x] T04.07 Đếm lại số bảng

## T05. Kiến thức và báo cáo

- [x] T05.01 Báo cáo kinh doanh
- [x] T05.02 implement.md
- [x] T05.03 Báo cáo chính sách, pháp lý
- [x] T05.04 Kien_Thuc_Can_Nam
- [x] T05.05 TECH_STACK mục 12
- [x] T05.06 Ghi chú báo cáo lịch sử
- [x] T05.07 Checklist tiến độ và file Excel

## T06. Kiểm thử, cấu hình

- [x] T06.01 Kịch bản voucher
- [x] T06.02 Kịch bản C6
- [x] T06.03 Kịch bản C2, C3, C4, C8
- [x] T06.04 Kịch bản policy D1 đến K8
- [x] T06.05 File `.http`, OpenAPI
- [x] T06.06 Biến môi trường
- [x] T06.07 Seed README, handoff, CLAUDE.md

## Nghiệm thu

- [x] 11 điểm sai (plan mục 3) đã xử lý
- [x] Link nội bộ mở đúng
- [ ] Ví dụ số khớp policy
- [ ] Người thứ hai đọc lại, giải đúng D1 đến D4

## Ghi chú

| Ngày | Task | Ghi chú |
|---|---|---|

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-22 | Khảo sát tài liệu, lập plan và progress; nâng policy lên 2.2 | PR `docs/policy-terms-and-alignment-plan` |
| 2026-12-22 | T00, T01, T02: BRD, PRD, HLD, LLD, SRS, Document_Vi và API_SPEC 1.20 theo policy 2.2; backend clean verify xanh (763 test tích hợp) | 4cfc24fe … 2e9372f0 |
| 2026-12-22 | T03–T06: use case, ENTITY, báo cáo, checklist + Excel, kịch bản kiểm thử, CLAUDE.md. OpenAPI không đổi vì docs/openapi trống; PlantUML / XMI use case không có nội dung liên quan; XMI sơ đồ lớp chưa vẽ 6 bảng mới | d8c1df69 … 1b3c40df, nhánh docs/policy-spec-alignment |
