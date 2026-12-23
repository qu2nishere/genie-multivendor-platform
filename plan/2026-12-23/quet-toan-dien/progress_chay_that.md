# PROGRESS CHẠY THẬT

| | |
|---|---|
| **Plan** | [plan_chay_that.md](./plan_chay_that.md) |
| **Cập nhật gần nhất** | 2026-12-23: lập plan, chốt quyết định, chưa sửa code |
| **Trạng thái** | 0 / 47 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; làm dở ghi `[~]`; bỏ qua thì ghi `[-]` kèm lý do ở Ghi chú. Sau mỗi buổi cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và Nhật ký.

## Tổng quan

| Giai đoạn | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---:|---:|---|---|---|
| K00 Chuẩn bị | 4 | 0 | | `docs/real-run-results` | Chưa làm |
| K01 VNPay | 5 | 0 | | `docs/real-run-results` | Chưa làm |
| K02 SePay và VietQR | 4 | 0 | | `docs/real-run-results` | Chưa làm |
| K03 GHN và phí GHTK | 6 | 0 | | `docs/real-run-results` | Chưa làm |
| K04 AI | 5 | 0 | | `docs/real-run-results` | Chưa làm |
| K05 Trả hàng và tranh chấp | 5 | 0 | | `docs/real-run-results` | Chưa làm |
| K06 Rút tiền | 4 | 0 | | `docs/real-run-results` | Chưa làm |
| K07 Chat, thông báo, email | 4 | 0 | | `docs/real-run-results` | Chưa làm |
| K08 Tài khoản, khuyến mãi, quản trị | 5 | 0 | | `docs/real-run-results` | Chưa làm |
| K09 Theme và bản production | 5 | 0 | | `docs/real-run-results` | Chưa làm |
| **Tổng** | **47** | **0** | | | |

## Quyết định

| # | Câu hỏi | Kết quả chốt | Ngày |
|---|---|---|---|
| QK1 | Chạy trên CSDL nào? | Theo đề xuất: CSDL riêng `genie_e2e` | 2026-12-23 |
| QK2 | Hãng ngoài GHN? | Theo đề xuất: Giữ giả lập; ghi rõ trong tài liệu | 2026-12-23 |
| QK3 | Trước khi có khóa thì sao? | Theo đề xuất: Chạy trước K05, K06, K07 và phần không cần khóa | 2026-12-23 |
| QK4 | Ảnh CCCD để thử | Theo đề xuất: Thẻ giả sinh bằng `build_card.py` | 2026-12-23 |
| QK5 | Hoàn tiền VNPay trên sandbox bị từ chối | Theo đề xuất: Ghi lại phản hồi, giữ cách hoàn tay đã có, không đổi trạng thái đơn | 2026-12-23 |

## Công việc

### K00. Chuẩn bị

- [ ] K00.01 Viết `scripts/dev/e2e-stack.md`: dựng CSDL `genie_e2e`, nạp dữ liệu mẫu, bật tắt từng dịch vụ.
- [ ] K00.02 Kiểm khóa đã có trong `.env` theo mục 2, chỉ báo có hay không, không in giá trị.
- [ ] K00.03 Đối chiếu mọi ca `TC-…` đang có với 40 use case; ca nào thiếu thì bổ sung.
- [ ] K00.04 Lập bảng ghi kết quả ở `docs/kiem-thu/ket-qua-chay-that.md`.

### K01. VNPay

- [ ] K01.01 Thanh toán thành công; đóng trình duyệt trước khi quay về, đơn vẫn phải thành đã trả nhờ IPN.
- [ ] K01.02 Hủy, sai thẻ, để hết hạn, thanh toán lại.
- [ ] K01.03 Gọi IPN hai lần, sai chữ ký, sai số tiền.
- [ ] K01.04 Đơn 5.000đ và 4.999đ: dưới mức tối thiểu phải khóa VNPay.
- [ ] K01.05 Hủy đơn đã trả rồi hoàn tiền; so sổ cái.

### K02. SePay và VietQR

- [ ] K02.01 Quét mã, chuyển đúng số tiền và nội dung.
- [ ] K02.02 Chuyển thiếu, thừa, sai nội dung, chuyển sau khi đơn hết hạn.
- [ ] K02.03 Chuyển trùng: lệnh hoàn `TRDP` được tạo.
- [ ] K02.04 Khớp lại giao dịch ở màn Giao dịch ngân hàng của Admin.

### K03. GHN và phí GHTK

- [ ] K03.01 Bật đủ bốn công tắc `GHN_MODE`, `GHTK_MODE`, `GHN_PICKUP_MODE`, `CARRIER_MODE`; kho của shop có mã GHN thật vì mã trong dữ liệu mẫu là số giả.
- [ ] K03.02 Báo phí thật cho cùng tỉnh, khác tỉnh, nhiều shop; so với phí trên đơn.
- [ ] K03.03 Shop nhận đơn, từ chối đơn, tạo vận đơn, in phiếu và quét thử mã vạch.
- [ ] K03.04 Webhook hành trình thật: lấy hàng, đang giao, giao xong, giao thất bại, hoàn về.
- [ ] K03.05 GHN chậm hoặc lỗi: không tạo trùng vận đơn, đơn không kẹt.
- [ ] K03.06 COD: khách nhận hàng, đánh giá (N06), đối soát, tiền về ví shop.

### K04. AI

- [ ] K04.01 Đăng sản phẩm sạch, sản phẩm cấm, sản phẩm mập mờ với Gemini thật.
- [ ] K04.02 Gemini hết lượt hoặc quá tải: chuyển sang mô hình dự phòng rồi hàng chờ duyệt tay.
- [ ] K04.03 Nhân viên duyệt, từ chối, đưa lại; shop sửa và gửi lại.
- [ ] K04.04 KYC: tự duyệt, chờ duyệt tay, từ chối, bổ sung hồ sơ.
- [ ] K04.05 Đánh giá 5 sao lời chê: nhãn tiêu cực hiện ở tab "Cần chú ý".

### K05. Trả hàng và tranh chấp

- [ ] K05.01 Khách gửi yêu cầu kèm ảnh, video; tệp sai loại hoặc quá lớn bị từ chối.
- [ ] K05.02 Shop đồng ý, từ chối, xin thêm bằng chứng, để quá 48 giờ.
- [ ] K05.03 Nhân viên phân xử: hoàn đủ, hoàn một phần, bác; phong tỏa và gỡ phong tỏa.
- [ ] K05.04 Trả một phần đơn có voucher và Điểm; so từng con số với policy.
- [ ] K05.05 Mất kiện khi giao: shop nhận email (N08), khoản đòi hãng mở đúng số tiền.

### K06. Rút tiền

- [ ] K06.01 Rút với mã OTP đúng, sai, hết hạn; dưới 100.000đ; quá số dư.
- [ ] K06.02 Nhân viên duyệt, từ chối; người thiếu quyền không vào được.
- [ ] K06.03 Giao dịch chuyển ra khớp lệnh `TRWD…`; số dư chỉ trừ lúc hoàn tất.
- [ ] K06.04 Bấm gửi hai lần liên tiếp chỉ tạo một lệnh.

### K07. Chat, thông báo, email

- [ ] K07.01 Khách và shop nhắn qua lại trên hai trình duyệt, gửi ảnh, thẻ đơn hàng.
- [ ] K07.02 Mất mạng rồi có lại: không mất, không lặp tin.
- [ ] K07.03 Chuông thông báo; theo dõi và bỏ theo dõi shop.
- [ ] K07.04 Đọc từng mẫu thư trên Gmail và điện thoại, bản tiếng Việt và tiếng Anh.

### K08. Tài khoản, khuyến mãi, quản trị

- [ ] K08.01 Google, Zalo; liên kết và gỡ liên kết.
- [ ] K08.02 Đổi mật khẩu, đổi email (N02), đăng xuất từng thiết bị, xóa tài khoản.
- [ ] K08.03 Voucher ba tầng, Điểm, điểm danh, Flash Sale hết suất với hai người mua cùng lúc.
- [ ] K08.04 Banner, nhật ký, yêu thích.
- [ ] K08.05 16 ca ở `kich-ban-ra-soat.md` và 14 ca sổ cái còn ghi "Chưa chạy".

### K09. Theme và bản production

- [ ] K09.01 Chụp trang chủ, danh mục, sản phẩm, giỏ, thanh toán, tài khoản ở 9 theme, khổ 360 và 1280.
- [ ] K09.02 Kiểm độ tương phản chữ và lỗi đọc được bằng bàn phím.
- [ ] K09.03 Dựng bản production bằng Docker trên máy: cờ API đủ, không còn dữ liệu giả, địa chỉ khách đi qua nginx đúng (N01).
- [ ] K09.04 Chạy migration V46 đến V48 trên bản sao dữ liệu máy chủ; xem trước `SELECT DISTINCT action_type FROM system_logs`.
- [ ] K09.05 Chủ dự án xác nhận từng use case; cập nhật checklist, Excel, `Usecase.md` cùng một PR.

## Kết quả theo use case

| Use case | Giai đoạn | Kết quả | Ngày, người xác nhận |
|---|---|---|---|
| UC-PAY-01 | K01 | Chưa chạy | |
| UC-PAY-03 | K01 | Chưa chạy | |
| UC-PAY-01 | K02 | Chưa chạy | |
| UC-PAY-03 | K02 | Chưa chạy | |
| UC-LOG-01 | K03 | Chưa chạy | |
| UC-LOG-02 | K03 | Chưa chạy | |
| UC-LOG-03 | K03 | Chưa chạy | |
| UC-LOG-15 | K03 | Chưa chạy | |
| UC-LOG-16 | K03 | Chưa chạy | |
| UC-ORD-09 | K03 | Chưa chạy | |
| UC-CAT-09 | K04 | Chưa chạy | |
| UC-CAT-10 | K04 | Chưa chạy | |
| UC-CAT-11 | K04 | Chưa chạy | |
| UC-CAT-12 | K04 | Chưa chạy | |
| UC-CAT-13 | K04 | Chưa chạy | |
| UC-CAT-17 | K04 | Chưa chạy | |
| UC-SUP-01 | K05 | Chưa chạy | |
| UC-SUP-02 | K05 | Chưa chạy | |
| UC-SUP-03 | K05 | Chưa chạy | |
| UC-SUP-04 | K05 | Chưa chạy | |
| UC-ORD-10 | K05 | Chưa chạy | |
| UC-ORD-11 | K05 | Chưa chạy | |
| UC-ORD-12 | K05 | Chưa chạy | |
| UC-VND-20 | K06 | Chưa chạy | |
| UC-ADM-04 | K06 | Chưa chạy | |
| UC-ADM-05 | K06 | Chưa chạy | |
| UC-SOC-06 | K07 | Chưa chạy | |
| UC-NOT-03 | K07 | Chưa chạy | |
| UC-AUTH-03 | K08 | Chưa chạy | |
| UC-AUTH-06 | K08 | Chưa chạy | |
| UC-AUTH-08 | K08 | Chưa chạy | |
| UC-AUTH-10 | K08 | Chưa chạy | |
| UC-AUTH-11 | K08 | Chưa chạy | |
| UC-CAT-08 | K08 | Chưa chạy | |
| UC-PRO-04 | K08 | Chưa chạy | |
| UC-PRO-05 | K08 | Chưa chạy | |
| UC-PRO-06 | K08 | Chưa chạy | |
| UC-PRO-08 | K08 | Chưa chạy | |
| UC-PRO-09 | K08 | Chưa chạy | |
| UC-PRO-10 | K08 | Chưa chạy | |
| UC-ADM-07 | K08 | Chưa chạy | |
| UC-ADM-12 | K08 | Chưa chạy | |

## Ghi chú

- Chưa có.

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-23 | Lập plan từ kết quả quét toàn diện, chưa sửa code | |
