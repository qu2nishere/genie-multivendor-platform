# PLAN CHẠY THẬT

| | |
|---|---|
| **Ngày lập** | 2026-12-23 |
| **Nguồn chuẩn** | Các kịch bản ở [docs/kiem-thu](../../../docs/kiem-thu/README.md), [Policy_Voucher_Commission_Escrow_Refund.md](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) |
| **Theo dõi** | [progress_chay_that.md](./progress_chay_that.md) |
| **Mục lục bộ plan** | [README.md](./README.md) |
| **Phạm vi** | Chạy hệ thống với dịch vụ thật ở chế độ thử nghiệm; sửa lỗi tìm được; tick lớp **Chạy** của 40 use case |
| **Ngoài phạm vi** | Giao dịch bằng tiền thật với người lạ, đo tải lớn, hãng vận chuyển ngoài GHN |
| **Tổng** | 47 task, 10 giai đoạn |
| **Trạng thái** | Đã chạy 2026-12-24, 38 / 47 task; phần còn lại cần khóa, tài khoản cá nhân hoặc chủ dự án thao tác ([kết quả](../../../docs/kiem-thu/ket-qua-chay-that.md)) |

## 1. Tóm tắt

Checklist có 87 use case: 47 xong, **40 còn thiếu**, phần lớn chỉ thiếu bước chạy thật.

| Phần | Đã chạy tới đâu | Còn thiếu | Giai đoạn |
|---|---|---|---|
| VNPay | Trang giả lập | Cổng sandbox, IPN thật, hoàn tiền | K01 |
| SePay, VietQR | Webhook giả lập; đơn VietQR đi hết vòng tới lúc shop nhận tiền | Webhook thật, chuyển sai số tiền | K02 |
| GHN, GHTK | Vận đơn nội bộ | Tạo vận đơn, in phiếu, webhook trên GHN thử nghiệm | K03 |
| AI | KYC đã chạy thật ngày 2026-11-25 | Gemini, cảm xúc đánh giá, chạy lại KYC sau các lần sửa | K04 |
| Trả hàng, tranh chấp | Test tự động | Ảnh bằng chứng, đủ ba kiểu phán quyết | K05 |
| Rút tiền | Test tự động | Mã OTP qua email, chuyển khoản, đối chiếu | K06 |
| Chat, thông báo, email | Chat đã được tick Chạy trước đây, lần quét này chưa thử lại; email mới có test tự động | Hai người dùng hai trình duyệt, đọc thư trên Gmail | K07 |
| Tài khoản, khuyến mãi | Một phần | Zalo, đổi mật khẩu, thiết bị, xóa tài khoản, voucher, Điểm | K08 |
| 9 theme, bản production | Đã xem 1 theme | 8 theme còn lại, dựng bản production | K09 |

## 2. Việc cần chủ dự án chuẩn bị

Các mục này gắn với tài khoản cá nhân nên chủ dự án tự tạo và tự điền vào `.env`. Không gửi khóa qua chat, không commit.

| Cần có | Dùng cho | Nếu chưa có |
|---|---|---|
| Mã website và khóa của VNPay sandbox | K01 | Giữ chế độ giả lập, K01 để dở |
| Tài khoản SePay và khóa webhook | K02 | Chạy webhook mẫu ở `scripts/webhooks` |
| Token và mã shop GHN môi trường thử nghiệm | K03 | Giữ vận đơn nội bộ |
| Khóa Gemini | K04 | Giữ kiểm duyệt theo từ khóa |
| Ứng dụng Zalo và tên miền công khai | K08 | Bỏ qua Zalo, ghi rõ lý do trong checklist |
| Địa chỉ công khai tạm (ngrok hoặc tương đương) | K01, K02, K03 | Không nhận được webhook thật |
| Hai trình duyệt, một điện thoại | K07, K09 | |

## 3. Cách làm

1. **CSDL riêng.** Tạo CSDL `genie_e2e`, không dùng CSDL máy dev đang làm việc và không trỏ vào RDS.
2. **Một luồng một lần.** Chỉ chuyển dịch vụ đang thử sang chế độ thật, phần còn lại giữ giả lập để biết lỗi từ đâu.
3. **Mỗi ca ghi bằng chứng:** giờ chạy, mã đơn, ảnh màn hình, dòng log. Che thông tin cá nhân và khóa.
4. **Sau mỗi ca có tiền,** chạy `scripts/sql/ledger-reconciliation.sql`; phải 0 dòng lệch mới đi tiếp.
5. **Gặp lỗi:** viết test đỏ, sửa ở nhánh `bugfix/…` riêng, chạy lại ca đó. Không sửa lẫn vào nhánh kiểm thử.
6. **Tick lớp Chạy** chỉ sau khi chủ dự án tự thao tác và xác nhận. Claude chạy trước bằng trình duyệt tự động để tìm lỗi, nhưng không tự tick.

## 4. Quyết định đã chốt

| # | Câu hỏi | Chốt | Đã cân nhắc |
|---|---|---|---|
| QK1 | Chạy trên CSDL nào? | CSDL riêng `genie_e2e` | CSDL máy dev: dữ liệu thử lẫn với dữ liệu đang dùng |
| QK2 | Hãng ngoài GHN? | Giữ giả lập; ghi rõ trong tài liệu | Nối thêm: mỗi hãng cần hợp đồng riêng |
| QK3 | Trước khi có khóa thì sao? | Chạy trước K05, K06, K07 và phần không cần khóa | Đợi đủ khóa: chặn việc không liên quan |
| QK4 | Ảnh CCCD để thử | Thẻ giả sinh bằng `build_card.py` | Giấy tờ thật: không được lưu hay commit |
| QK5 | Hoàn tiền VNPay trên sandbox bị từ chối | Ghi lại phản hồi, giữ cách hoàn tay đã có, không đổi trạng thái đơn | Coi như thành công: sổ cái sẽ sai |

## 5. Công việc

### K00. Chuẩn bị

- **K00.01** Viết `scripts/dev/e2e-stack.md`: dựng CSDL `genie_e2e`, nạp dữ liệu mẫu, bật tắt từng dịch vụ.
- **K00.02** Kiểm khóa đã có trong `.env` theo mục 2, chỉ báo có hay không, không in giá trị.
- **K00.03** Đối chiếu mọi ca `TC-…` đang có với 40 use case; ca nào thiếu thì bổ sung.
- **K00.04** Lập bảng ghi kết quả ở `docs/kiem-thu/ket-qua-chay-that.md`.

### K01. VNPay (UC-PAY-01, 03)

Kịch bản: [kich-ban-2026-11-28-c3.md](../../../docs/kiem-thu/kich-ban-2026-11-28-c3.md).

- **K01.01** Thanh toán thành công; đóng trình duyệt trước khi quay về, đơn vẫn phải thành đã trả nhờ IPN.
- **K01.02** Hủy, sai thẻ, để hết hạn, thanh toán lại.
- **K01.03** Gọi IPN hai lần, sai chữ ký, sai số tiền.
- **K01.04** Đơn 5.000đ và 4.999đ: dưới mức tối thiểu phải khóa VNPay.
- **K01.05** Hủy đơn đã trả rồi hoàn tiền; so sổ cái.

### K02. SePay và VietQR (UC-PAY-01, 03)

- **K02.01** Quét mã, chuyển đúng số tiền và nội dung.
- **K02.02** Chuyển thiếu, thừa, sai nội dung, chuyển sau khi đơn hết hạn.
- **K02.03** Chuyển trùng: lệnh hoàn `TRDP` được tạo.
- **K02.04** Khớp lại giao dịch ở màn Giao dịch ngân hàng của Admin.

### K03. GHN và phí GHTK (UC-LOG-01, 02, 03, 15, 16; UC-ORD-09)

Kịch bản: [kich-ban-2026-11-28-c4.md](../../../docs/kiem-thu/kich-ban-2026-11-28-c4.md).

- **K03.01** Bật đủ bốn công tắc `GHN_MODE`, `GHTK_MODE`, `GHN_PICKUP_MODE`, `CARRIER_MODE`; kho của shop có mã GHN thật vì mã trong dữ liệu mẫu là số giả.
- **K03.02** Báo phí thật cho cùng tỉnh, khác tỉnh, nhiều shop; so với phí trên đơn.
- **K03.03** Shop nhận đơn, từ chối đơn, tạo vận đơn, in phiếu và quét thử mã vạch.
- **K03.04** Webhook hành trình thật: lấy hàng, đang giao, giao xong, giao thất bại, hoàn về.
- **K03.05** GHN chậm hoặc lỗi: không tạo trùng vận đơn, đơn không kẹt.
- **K03.06** COD: khách nhận hàng, đánh giá (N06), đối soát, tiền về ví shop.

### K04. AI (UC-CAT-09, 10, 11, 12, 13, 17)

- **K04.01** Đăng sản phẩm sạch, sản phẩm cấm, sản phẩm mập mờ với Gemini thật.
- **K04.02** Gemini hết lượt hoặc quá tải: chuyển sang mô hình dự phòng rồi hàng chờ duyệt tay.
- **K04.03** Nhân viên duyệt, từ chối, đưa lại; shop sửa và gửi lại.
- **K04.04** KYC: tự duyệt, chờ duyệt tay, từ chối, bổ sung hồ sơ.
- **K04.05** Đánh giá 5 sao lời chê: nhãn tiêu cực hiện ở tab "Cần chú ý".

### K05. Trả hàng và tranh chấp (UC-SUP-01 đến 04; UC-ORD-10, 11, 12)

Kịch bản: [kich-ban-2026-12-04-c8.md](../../../docs/kiem-thu/kich-ban-2026-12-04-c8.md).

- **K05.01** Khách gửi yêu cầu kèm ảnh, video; tệp sai loại hoặc quá lớn bị từ chối.
- **K05.02** Shop đồng ý, từ chối, xin thêm bằng chứng, để quá 48 giờ.
- **K05.03** Nhân viên phân xử: hoàn đủ, hoàn một phần, bác; phong tỏa và gỡ phong tỏa.
- **K05.04** Trả một phần đơn có voucher và Điểm; so từng con số với policy.
- **K05.05** Mất kiện khi giao: shop nhận email (N08), khoản đòi hãng mở đúng số tiền.

### K06. Rút tiền (UC-VND-20, UC-ADM-04, 05)

Kịch bản: [kich-ban-2026-11-28-c9.md](../../../docs/kiem-thu/kich-ban-2026-11-28-c9.md).

- **K06.01** Rút với mã OTP đúng, sai, hết hạn; dưới 100.000đ; quá số dư.
- **K06.02** Nhân viên duyệt, từ chối; người thiếu quyền không vào được.
- **K06.03** Giao dịch chuyển ra khớp lệnh `TRWD…`; số dư chỉ trừ lúc hoàn tất.
- **K06.04** Bấm gửi hai lần liên tiếp chỉ tạo một lệnh.

### K07. Chat, thông báo, email (UC-SOC-06, UC-NOT-03)

- **K07.01** Khách và shop nhắn qua lại trên hai trình duyệt, gửi ảnh, thẻ đơn hàng.
- **K07.02** Mất mạng rồi có lại: không mất, không lặp tin.
- **K07.03** Chuông thông báo; theo dõi và bỏ theo dõi shop.
- **K07.04** Đọc từng mẫu thư trên Gmail và điện thoại, bản tiếng Việt và tiếng Anh.

### K08. Tài khoản, khuyến mãi, quản trị (UC-AUTH-03, 06, 08, 10, 11; UC-CAT-08; UC-PRO-04, 05, 06, 08, 09, 10; UC-ADM-07, 12)

- **K08.01** Google, Zalo; liên kết và gỡ liên kết.
- **K08.02** Đổi mật khẩu, đổi email (N02), đăng xuất từng thiết bị, xóa tài khoản.
- **K08.03** Voucher ba tầng, Điểm, điểm danh, Flash Sale hết suất với hai người mua cùng lúc.
- **K08.04** Banner, nhật ký, yêu thích.
- **K08.05** 16 ca ở `kich-ban-ra-soat.md` và 14 ca sổ cái còn ghi "Chưa chạy".

### K09. Theme và bản production

- **K09.01** Chụp trang chủ, danh mục, sản phẩm, giỏ, thanh toán, tài khoản ở 9 theme, khổ 360 và 1280.
- **K09.02** Kiểm độ tương phản chữ và lỗi đọc được bằng bàn phím.
- **K09.03** Dựng bản production bằng Docker trên máy: cờ API đủ, không còn dữ liệu giả, địa chỉ khách đi qua nginx đúng (N01).
- **K09.04** Chạy migration V46 đến V48 trên bản sao dữ liệu máy chủ; xem trước `SELECT DISTINCT action_type FROM system_logs`.
- **K09.05** Chủ dự án xác nhận từng use case; cập nhật checklist, Excel, `Usecase.md` cùng một PR.

**Nhánh** `docs/real-run-results` · **PR** `docs(release): record real environment test results`

## 6. Điều kiện hoàn thành

- 40 use case có kết quả rõ: đạt, hoặc chưa đạt kèm lý do và người chờ.
- Không còn lỗi mức nghiêm trọng hoặc cao đang mở.
- Sổ cái không lệch sau toàn bộ các ca.
- Phần vẫn giả lập được ghi ở `docs/cau-hinh-moi-truong.md` và phần giới hạn của báo cáo.

## 7. Rủi ro

| Rủi ro | Cách giảm |
|---|---|
| Khóa bị lộ qua ảnh chụp hoặc log | Che trước khi lưu; rà `git diff` trước khi commit |
| Sandbox của VNPay, GHN ngừng hoặc trả lỗi ngẫu nhiên | Ghi giờ và phản hồi, thử lại hôm khác; không sửa code để chiều lỗi của sandbox |
| Zalo cần tên miền thật | Để cuối; không chặn các use case khác |
