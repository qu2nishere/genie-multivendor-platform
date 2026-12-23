# PROGRESS SỬA CODE THEO POLICY 2.2

| | |
|---|---|
| **Plan** | [plan_sua_code_policy.md](./plan_sua_code_policy.md) |
| **Cập nhật gần nhất** | 2026-12-22: Cập nhật tài liệu, checklist, Excel, CLAUDE.md theo policy 2.2. Còn P10.03: cần khóa VNPay sandbox và IPN ra Internet |
| **Trạng thái** | 68 / 69 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; làm dở ghi `[~]`; bỏ qua có lý do thì `[-]` và ghi vào Ghi chú. Sau mỗi buổi: cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và một dòng Nhật ký có mã commit hoặc số PR.

## Tổng quan

| Giai đoạn | Lớp | Task | Xong | Phụ trách | PR | Trạng thái |
|---|---|---:|---:|---|---|---|
| P01 Khôi phục shop tự miễn ship | API, UI, test | 8 | 8 | | | ✅ Xong |
| P02 Luật tạo voucher | DB, API, UI, test | 7 | 7 | | | ✅ Xong |
| P03 Bộ máy tính giảm giá | API, UI, test | 7 | 7 | | | ✅ Xong |
| P04 Mức tối thiểu VNPay | API, UI, test | 7 | 7 | | | ✅ Xong |
| P05 Freeship Voucher theo shop | DB, API, UI, test | 8 | 8 | | | ✅ Xong |
| P06 Ghi sổ phí ship | API, test | 7 | 7 | | | ✅ Xong |
| P07 Trả hàng và nợ shop | DB, API, UI, test | 10 | 10 | | | ✅ Xong |
| P08 Giao diện, nội dung | UI | 5 | 5 | | | ✅ Xong |
| P09 Seed | Seed | 5 | 5 | | | ✅ Xong |
| P10 Nghiệm thu | Test | 5 | 4 | | | Đang làm |
| **Tổng** | | **69** | **68** | | | |

## Quyết định

| # | Vấn đề | Đề xuất | Kết quả chốt / ngày |
|---|---|---|---|
| Q1 | Kiện trộn món Seller-paid và món thường | Khách chỉ trả phần món thường | Theo đề xuất, 2026-12-22 |
| Q2 | Shop miễn ship, khách chọn hãng đắt hơn | Shop chịu trọn | Theo đề xuất, 2026-12-22 |
| Q3 | Nơi lưu nợ shop | Bảng `vendor_debts` | Theo đề xuất, 2026-12-22 |
| Q4 | Lỗi hãng mà shop tự đồng ý hoặc quá 48 giờ | Nhân viên sàn xác nhận | Theo đề xuất, 2026-12-22 |
| Q5 | Mức tối thiểu VietQR | Thử 1.000đ rồi chốt | Theo đề xuất, 2026-12-22 |
| Q6 | Freeship Voucher cũ thiếu Max Discount | Tắt, Admin sửa lại | Theo đề xuất, 2026-12-22 |

## Kiểm tra ban đầu

- [x] Rà PR #154: voucher freeship của shop vẫn còn; Freeship Threshold và Seller-paid Shipping bị tắt (plan mục 2).
- [x] Xác nhận hai đường làm mất dữ liệu: lưu cài đặt shop, sửa sản phẩm.
- [x] Xác nhận `shipment_trackings.shipping_fee_actual` đã có, không cần cột phí mới.
- [ ] Trao đổi với tác giả PR #154 trước khi mở P01.
- [ ] Đếm số shop và sản phẩm đã bị đổi trên môi trường dùng chung.

## P01. Khôi phục shop tự miễn ship

- [x] P01.01 Chốt Q1, Q2
- [x] P01.02 `ShippingFeeQuoter` xét lại ngưỡng và Seller-paid
- [x] P01.03 Lưu cài đặt không mất ngưỡng
- [x] P01.04 Sửa sản phẩm không mất `SELLER`
- [x] P01.05 Nhãn và bộ lọc Freeship theo ba nguồn
- [x] P01.06 Giao diện shop: cài đặt, sản phẩm
- [x] P01.07 Giao diện Admin, giỏ, thanh toán
- [x] P01.08 Test

## P02. Luật tạo voucher

- [x] P02.01 Validator chặn freeship của shop, đồng tài trợ, thiếu trần
- [x] P02.02 Factory trong `Voucher`
- [x] P02.03 `StackingEngine`, `CandidateLoader` bỏ freeship của shop
- [x] P02.04 API và các view voucher
- [x] P02.05 Migration `V38` (dự kiến)
- [x] P02.06 Form voucher shop và sàn
- [x] P02.07 Test

## P03. Bộ máy tính giảm giá

- [x] P03.01 Trần 85% cho cả Shop Voucher
- [x] P03.02 Price Floor 1.000đ
- [x] P03.03 Min Order Value bỏ qua shop đã miễn ship
- [x] P03.04 `best()` tính gộp cả ship
- [x] P03.05 Danh sách gợi ý khớp kết quả tính
- [x] P03.06 Web: pricing, mock, picker
- [x] P03.07 Test

## P04. Mức tối thiểu VNPay

- [x] P04.01 Cấu hình mức tối thiểu (Q5)
- [x] P04.02 Mã lỗi `GNE-PAY-4221`
- [x] P04.03 Cổng `order` hỏi `payment`
- [x] P04.04 Chặn khi đặt hàng và đổi phương thức
- [x] P04.05 API 6.8 `payment_methods`
- [x] P04.06 Web: khóa VNPay, bớt Điểm
- [x] P04.07 Test

## P05. Freeship Voucher theo shop

- [x] P05.01 Migration `V39` (dự kiến)
- [x] P05.02 Quan hệ và nạp dữ liệu
- [x] P05.03 Validator phạm vi shop
- [x] P05.04 `VoucherEligibility.inScope`
- [x] P05.05 Nhãn Freeship, kho voucher, cache
- [x] P05.06 API 11.14
- [x] P05.07 Form Admin chọn shop
- [x] P05.08 Test

## P06. Ghi sổ phí ship

- [x] P06.01 Hủy trước khi giao xóa Shipping Payable
- [x] P06.02 Truyền rõ loại hoàn
- [x] P06.03 Giao thất bại, đơn trả trước
- [x] P06.04 COD giao thất bại dùng phí thật
- [x] P06.05 Ghi phần ship vượt mức shop chịu
- [x] P06.06 Câu SQL liệt kê đơn cũ ghi thiếu
- [x] P06.07 Test

## P07. Trả hàng và nợ shop

- [x] P07.01 Migration `V40` (dự kiến)
- [x] P07.02 Xác định bên có lỗi
- [x] P07.03 Lỗi hãng không qua tranh chấp (Q4)
- [x] P07.04 Phí từ vận đơn thật
- [x] P07.05 Thu ship: Escrow, ví, nợ
- [x] P07.06 Trừ nợ khi Release
- [x] P07.07 Refund chỉ gồm Điểm, VNPay từ chối
- [x] P07.08 API
- [x] P07.09 Giao diện khách, shop, Admin
- [x] P07.10 Test

## P08. Giao diện, nội dung

- [x] P08.01 Trang thanh toán, chi tiết đơn
- [x] P08.02 Ví shop, đơn của shop
- [x] P08.03 Admin tài chính
- [x] P08.04 Trang chính sách (có bài COD sai)
- [x] P08.05 i18n, tương phản, trợ năng

## P09. Seed

- [x] P09.01 Bỏ `TECHSHIP25`, sửa `GENIESOON`
- [x] P09.02 Freeship Voucher theo phạm vi shop
- [x] P09.03 Shop có ngưỡng, sản phẩm Seller-paid
- [x] P09.04 Hàng giá nhỏ
- [x] P09.05 `SeedDataIT`, nạp lại hai lần

## P10. Nghiệm thu

- [x] P10.01 `PolicyScenariosIT` D1 đến K8
- [x] P10.02 Playwright
- [ ] P10.03 Chạy tay với VNPay sandbox
- [x] P10.04 Đối chiếu sổ
- [x] P10.05 Cập nhật policy, tài liệu, checklist

## Kết quả bài mẫu

Điền khi chạy `PolicyScenariosIT` và khi chạy tay.

| Bài | Test tự động | Chạy tay | Ghi chú |
|---|---|---|---|
| D1 | | | |
| D2 | | | |
| D3 | | | |
| D4 | | | |
| K1 | | | |
| K2 | | | |
| K3 | | | |
| K4 | | | |
| K5 | | | |
| K6 | | | |
| K7 | | | |
| K8 | | | |

## Migration

| Dự kiến | Số thật | Nội dung | Merge |
|---|---|---|---|
| V38 | | Luật tài trợ voucher | |
| V39 | | Phạm vi shop của voucher | |
| V40 | | Trả hàng, nợ shop | |

## Ghi chú

| Ngày | Task | Ghi chú |
|---|---|---|

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-22 | Khảo sát code, rà PR #154, lập plan và progress | PR `docs/policy-terms-and-alignment-plan` |
| 2026-12-22 | P01 xong: khôi phục shop tự miễn ship, nhãn Freeship ba nguồn, giao diện shop và thanh toán | nhánh `bugfix/restore-shop-funded-shipping` |
| 2026-12-22 | P02 xong: cấm voucher freeship của shop, bỏ đồng tài trợ, bắt buộc trần; migration V38, form và seed | `1c949ee0` đến `3d37fdd4`, nhánh `feature/voucher-funding-rules` |
| 2026-12-22 | P03 xong: trần 85% cho mọi voucher, tiền hàng còn ít nhất 1.000đ, freeship bỏ qua shop tự miễn ship, chọn bộ mã tốt nhất tính cả ship; bài D3, D4, K1, K2, K3 khớp | nhánh `feature/stacking-caps-and-best-combo` |
| 2026-12-22 | P04 xong: VNPay từ 5.000đ, VietQR từ 1.000đ, lỗi GNE-PAY-4221, nút dùng bớt Điểm; bài D4 khớp. Bỏ nhánh đơn 0đ riêng vì tổng luôn lớn hơn 0 | nhánh `feature/payment-min-amount` |
| 2026-12-22 | P05: voucher freeship sàn chọn / loại trừ shop (V39), form Admin có ô tìm shop; kiểm trên trình duyệt làm ở P10 | feature/freeship-vendor-scope |
| 2026-12-22 | P06: sổ phí ship khớp phí vận đơn (hủy, giao thất bại, giao lại 1-2 lần, K4c, K6, K7); không cần thêm cột nên V40 vẫn để cho P07 | bugfix/shipping-ledger-entries |
| 2026-12-22 | P07: ai có lỗi người đó chịu ship (V40), nợ shop trừ dần, lỗi hãng chờ sàn xác nhận, hoàn chỉ gồm Điểm, VNPay từ chối thì chuyển khoản tay (V41); K1b, K2b có voucher, K4a, K4b, K4d kiểm bằng số ở P10 | feature/return-shipping-at-fault |
| 2026-12-22 | P08 xong: tách dòng tiền ở trang thanh toán, đơn khách, đơn shop, ví; sửa báo cáo lãi lỗ admin (đảo khi hoàn tiền, không trừ hoàn hai lần); viết lại 7 trang chính sách. Tương phản và trình đọc màn hình kiểm trên trình duyệt ở P10 | feature/policy-copy-alignment |
| 2026-12-22 | P09 xong: 2 mã freeship có phạm vi shop, 2 món giá nhỏ, SeedDataIT thêm ca kiểm dữ liệu demo và nạp hai lần không trùng | feature/policy-demo-seed |
| 2026-12-22 | PolicyScenariosIT 16/16 (`17c6d15a`); Playwright thật policy-real 3 ca × 2 khổ xanh (`3167a5bc`); mở trình duyệt thấy và sửa: trang thanh toán tự bỏ chọn VNPay khi chưa tải xong (`3df27b57`), câu bộ mã tốt nhất hiện khi chưa có mã (`424885ff`), cột trạng thái voucher sàn bị che (`8620a92c`), ví cộng nhầm đơn đã hoàn; e2e mock cập nhật theo giỏ mới | feature/policy-acceptance |
| 2026-12-22 | Chạy tay 16 ca trên trình duyệt với backend thật, ghi ở `docs/kiem-thu/kich-ban-policy-2-2.md`; sổ khớp (Nợ = Có, Escrow về 0, ví = Vendor Payable, script phí ship 0 dòng). P10.03 chưa tick: còn VNPay sandbox thật (TC-POL-17) | feature/policy-acceptance |
| 2026-12-22 | Cập nhật tài liệu, checklist, Excel, CLAUDE.md theo policy 2.2. Còn P10.03: cần khóa VNPay sandbox và IPN ra Internet | docs/policy-spec-alignment |
