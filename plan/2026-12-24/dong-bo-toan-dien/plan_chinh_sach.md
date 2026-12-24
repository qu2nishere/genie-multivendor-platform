# PLAN SỬA CÁC TRANG CHÍNH SÁCH

| | |
|---|---|
| Ngày lập | 2026-12-24 |
| Mã task | `CSxx.yy` |
| Theo dõi | [progress_chinh_sach.md](./progress_chinh_sach.md) |
| Mục lục bộ plan | [README.md](./README.md) |
| File cần sửa | [policies.data.ts](../../../web/src/features/policies/infrastructure/policies.data.ts); số dòng dưới đây tính theo bản ngày 2026-12-24 |
| Nguồn chuẩn | [Policy tiền](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md), [Policy thanh toán tối thiểu](../../../docs/Document/kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md), Usecase.md |
| Trạng thái | Chưa làm |

## 1. Nguyên tắc

1. Trang chính sách chỉ hứa điều hệ thống **đang làm**. Tính năng chưa có thì bỏ, không viết "sắp có".
2. Con số lấy từ nguồn chuẩn. Trang và nguồn khác nhau thì sửa trang.
3. Không bịa số liệu, giải thưởng, vị trí tuyển dụng, đường dây nóng.
4. Người mua đọc hiểu được mà không cần biết `3PL`, `SLA`, `soft lock`.
5. Phần pháp lý do người trong nhóm đối chiếu với văn bản gốc trước khi đăng. Plan này không thay cho tư vấn pháp lý.

## 2. Điều đã chốt

| Chỗ mâu thuẫn | Chốt | Căn cứ |
|---|---|---|
| Hàng giả: "200%", "Gấp đôi" hay 100% | Hoàn 100% phần hàng khiếu nại | UC-SUP-03 trường hợp A |
| Trả hàng vì "Đổi ý", "không cần giải thích" | Không có | UC-SUP-01; policy mục 11.4 |
| "Hoàn tiền một phần" | Trả một phần **món hoặc số lượng**; sàn không ra phán quyết giảm giá | Policy mục 11.3 |
| Thời gian tiền về qua VNPay: "1 đến 3 ngày" hay "3 đến 15 ngày làm việc" | 3 đến 15 ngày làm việc, tùy ngân hàng | Trang `returns`, `vnpay-vietqr` đang ghi vậy |
| Sàn khấu trừ thuế thay người bán | Chưa làm | Trang `tax-policy` đang ghi đúng |
| "Điểm uy tín", trừ điểm, phạt SLA theo % | Không có trong hệ thống, bỏ. Thay bằng việc hệ thống làm thật: gỡ sản phẩm, đình chỉ tài khoản, hiện tỷ lệ hủy đơn | UC-ADM-03, UC-CAT-11, UC-VND-08 |
| Ứng dụng điện thoại, thông báo đẩy, SMS | Không có. Kênh thật: website, email, thông báo trên website | BAO_CAO_PHAM_VI_MVP.md |
| Quảng cáo trả phí, đấu thầu từ khóa, nạp tiền quảng cáo | Không có | Không có use case nào |
| Hỗ trợ 24/7, 1900 xxxx, 1800 xxxx | Bỏ số điện thoại. Kênh hỗ trợ là email; việc của đơn thì chat với shop hoặc gửi yêu cầu trả hàng | Không có số thật |
| Nút "Đã nhận được hàng" | Ghi đúng tên nút trên màn | `orders` trong `vi.json` |

## 3. Công việc

### CS01. Trang người mua

**Nhánh** `docs/policy-pages-buyer` · **PR** `fix(web): align buyer policy pages with real behaviour`

- **CS01.01** `help-center` (dòng 16): bỏ 24/7, hotline, Live Chat góc phải, liên kết Facebook `href="#"`, thông báo đẩy qua ứng dụng, "Reconciliation", "PAID". Mục bị trừ tiền mà đơn báo lỗi: nói đúng là trang tự cập nhật khi ngân hàng báo tiền; tiền về sau khi đơn hết hạn thì Genie hoàn lại.
- **CS01.02** `buying-guide` (dòng 23): bỏ "Cart Splitting", "Voucher Stacking", "soft lock", "Grand Total", "Search Bar", "SePay". Viết lại Bước 5 vì câu cũ lặp ý. Giữ bảng ba loại mã: đang đúng luật.
- **CS01.03** `shipping` (dòng 30): bỏ "3PL", "SLA", "SHIPPED", "ShipsFrom", "Hub". Thêm: shop bàn giao trễ thì bạn hủy được, trễ đủ 7 ngày đơn tự hủy và hoàn 100% (chỉ đăng khi SL07 đã chạy). Công thức quy đổi kích thước: đối chiếu với code tính phí, sai thì bỏ công thức.
- **CS01.04** `returns` (dòng 37): bỏ "3PL", "DOA", "FMCG", "SePay", "Arbitration". Thêm ba mốc tự đóng: 48 giờ không bổ sung bằng chứng, 48 giờ không khiếu nại, 7 ngày không gửi hàng. Nhóm hàng không nhận trả (nội y, mỹ phẩm đã mở…): hệ thống không chặn theo ngành nên viết lại thành điều nhân viên cân nhắc khi phân xử.
- **CS01.05** `warranty` (dòng 44): ghi rõ bảo hành do shop hoặc hãng thực hiện, Genie không có chức năng theo dõi bảo hành.
- **CS01.06** `consumer-protection` (dòng 51): "200%" thành 100%; bỏ "xóa hàng nghìn sản phẩm nhái mỗi ngày", "kho bạc Genie", hotline, 24/7. Mô tả đúng: AI đọc trước, người duyệt quyết định đăng bán.
- **CS01.07** `dispute-resolution` (dòng 58): thay "Hoàn tiền một phần" bằng "Hoàn tiền phần hàng bị trả"; shop im lặng 48 giờ thì tự đồng ý, **trừ** lý do lỗi vận chuyển phải chờ nhân viên xác nhận.
- **CS01.08** `cod` (dòng 126 trở đi), `vnpay-vietqr` (dòng 133): bỏ "SePay", "ký quỹ"; "huỷ" thành "hủy". Số liệu giữ nguyên.

**Xong khi:** từng con số trong tám trang có dòng tương ứng ở nguồn chuẩn, ghi vào bảng đối chiếu của progress.

### CS02. Trang giới thiệu và pháp lý

**Nhánh** `docs/policy-pages-company` · **PR** `fix(web): remove unverifiable claims from company pages`

- **CS02.01** `about` (dòng 71): bỏ "hàng đầu Việt Nam", "hàng triệu người mua", "hàng trăm nghìn người bán", "1–3 ngày", "không cần giải thích", "Gấp đôi", ứng dụng điện thoại. Viết ngắn: Genie là sàn nhiều người bán, dự án học tập, ba điểm khác biệt có thật.
- **CS02.02** `careers` (dòng 78): dự án học tập không tuyển dụng, đăng tin tuyển là sai sự thật. Bỏ trang, bỏ liên kết ở chân trang, đường dẫn cũ chuyển về `about`. Kiểm `seo.spec.ts` và sơ đồ trang.
- **CS02.03** `terms` (dòng 85): tài khoản đăng ký bằng email, Google hoặc Zalo, không phải số điện thoại; bỏ "ứng dụng", "SePay".
- **CS02.04** `privacy` (dòng 92): kiểm từng loại dữ liệu có thu thật không. Genie không giữ tên chủ thẻ; tài khoản ngân hàng chỉ hỏi khi hoàn tiền hoặc khi là người bán. Thêm: ảnh khuôn mặt chỉ xử lý khi người bán đồng ý; xóa tài khoản sau 30 ngày; đơn hàng giữ lại đã ẩn danh.
- **CS02.05** `cookie-policy` (dòng 99): hệ thống chỉ dùng cookie phiên đăng nhập, dấu đã đăng nhập, ngôn ngữ, cùng bộ nhớ trình duyệt cho giỏ, giao diện. Bỏ nhóm phân tích, quảng cáo, chia sẻ Facebook và Google, "Bảng thông báo Cookie", "PCI-DSS".
- **CS02.06** `intellectual-property` (dòng 106): chỉ nêu kênh khiếu nại có thật (email); mốc 24 giờ chỉ giữ nếu nhóm cam kết xử lý.
- **CS02.07** `shop-chinh-hang` (dòng 113): bỏ lặp "Shop Chính Hãng (Shop Chính Hãng)", "Đổi ý", shipper tận nhà, thẻ "Priority", "VAT đầy đủ". Nhãn Chính hãng do nhân viên gắn khi duyệt hồ sơ.

**Xong khi:** E2E-10 đạt và đọc chéo bởi một người chưa viết trang đó.

### CS03. Quy chế và Kênh Người bán

**Nhánh** `docs/policy-pages-seller` · **PR** `fix(web): align marketplace and seller policy pages`

- **CS03.01** `marketplace-regulations` (dòng 146): bỏ cam kết 99,5%, 1800 xxxx, "điểm uy tín", "ứng dụng Genie". Câu khấu trừ thuế sửa theo `tax-policy`.
- **CS03.02** `prohibited-items` (dòng 153): bỏ trừ điểm; xử lý thật là từ chối, khóa sản phẩm, đình chỉ tài khoản. Giữ danh mục cấm.
- **CS03.03** `anti-fraud` (dòng 160): bỏ hệ thống nhiều lớp 24/7, phân tích hành vi, chargeback. Nêu việc có thật: chỉ người đã mua mới đánh giá, báo cáo đánh giá, giới hạn lượt, nhân viên xem xét.
- **CS03.04** `advertising-policy` (dòng 166, 167): bỏ "(LazAds)" và toàn bộ phần quảng cáo trả phí. Trang còn lại nói về Flash Sale, voucher, banner. Điều kiện Flash Sale theo code: giảm ít nhất 15% so với giá đang bán, suất không vượt tồn. Bỏ "giá thấp nhất 30 ngày", "điểm shop ≥ 4.2", "tồn ≥ 50". Đường dẫn trang giữ nguyên để không gãy liên kết.
- **CS03.05** `product-safety` (dòng 174): bỏ Push, SMS; thu hồi sản phẩm: nhân viên khóa sản phẩm và gửi thông báo sàn.
- **CS03.06** `seller-terms` (dòng 187): bỏ SLA 97%, 95%, 2%, 4.0, điểm uy tín, phạt hủy quá 3 lần. Ghi mốc thật: 24 giờ xác nhận đơn, hạn bàn giao và tự hủy sau 7 ngày trễ (khi SL07 đã chạy), 48 giờ trả lời yêu cầu trả hàng, 7 ngày giữ tiền. Hộ chiếu: màn KYC chỉ nhận CCCD nên bỏ.
- **CS03.07** `commission-rates` (dòng 194): "Gross Amount", "Net Amount" thành "Tiền hàng", "Shop thực nhận". Bảng tỷ lệ giữ nguyên, thêm câu "tỷ lệ áp dụng là tỷ lệ hiện ở Ví của shop cho từng đơn".
- **CS03.08** `thanh-toan-dam-bao-vendor-policy` (dòng 201), `tax-policy` (dòng 208): sửa tên nút, "Seller Center", số 1900 xxxx. Luật tiền đang đúng.

**Xong khi:** không trang nào còn từ trong danh sách cấm của CU07; E2E-10 đạt.

### CS04. Phép kiểm trang chính sách

**Nhánh** `feature/policy-content-check` · **PR** `test(web): guard policy pages against stale numbers`

- **CS04.01** Test đọc mọi trang: không có `xxxx`, `href="#"`, `24/7`, `200%`, `LazAds`, `SePay`, `3PL`, `Push`, và các từ cấm của CU07.
- **CS04.02** Test so các con số với nguồn: 5.000₫, 1.000₫, 100.000₫, 85%, 50%, 48 giờ, 7 ngày, 15 phút, 3,5% đến 8%. Hằng số lấy ở code, không chép lại trong test.
- **CS04.03** Mỗi trang có đúng một tiêu đề chính, bảng cuộn được ở 360 px, liên kết nội bộ mở được.

### CS05. Đối chiếu phần pháp lý

**Người trong nhóm làm, không phải việc code.** Các trang đang dẫn văn bản cũ có thể đã được thay:

- **CS05.01** Dữ liệu cá nhân: trang ghi Nghị định 13/2023/NĐ-CP. Kiểm Luật Bảo vệ dữ liệu cá nhân 2025 đã thay phần nào.
- **CS05.02** Thuế: trang ghi Thông tư 40/2021/TT-BTC. Kiểm quy định về sàn nộp thuế thay người bán có hiệu lực từ giữa năm 2025, và ngưỡng doanh thu chịu thuế hiện hành.
- **CS05.03** Thương mại điện tử: trang dẫn "Luật Thương mại điện tử 2025 (hiệu lực từ 01/07/2026)" cùng Nghị định 52/2013. Kiểm tên, số hiệu, ngày hiệu lực.
- **CS05.04** Kết quả ghi vào [BAO_CAO_HE_THONG_CHINH_SACH_HOP_DONG_PHAP_LY_v1.0.md](../../../docs/Document/kien-thuc/BAO_CAO_HE_THONG_CHINH_SACH_HOP_DONG_PHAP_LY_v1.0.md) kèm liên kết văn bản. Chưa kiểm xong thì trang ghi "Nội dung tham khảo cho dự án học tập".

## 4. Rủi ro

| Rủi ro | Cách xử lý |
|---|---|
| Sửa trong chuỗi HTML dài một dòng dễ hỏng thẻ | Tách mỗi trang ra một file nội dung ở commit đầu, chưa đổi chữ; so kết quả dựng trang trước và sau |
| Bỏ trang tuyển dụng làm gãy liên kết | Chuyển hướng 301, chạy phép kiểm liên kết |
| Sửa chữ làm trang ngắn hẳn | Chấp nhận: ngắn và đúng tốt hơn dài và sai |
