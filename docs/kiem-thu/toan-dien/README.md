# Kịch bản kiểm thử toàn diện 87 use case

Bộ này là danh sách nghiệm thu: mỗi use case có một bảng ca, gồm luồng chính và các trường hợp dễ sai (biên, dữ liệu sai, quyền, bấm trùng, hết hạn, dịch vụ ngoài hỏng, giao diện). Người kiểm đi theo bảng từ trên xuống và đánh dấu cột **Kết quả**.

Các file `kich-ban-*.md` ở [thư mục cha](../README.md) vẫn dùng được khi cần các bước chi tiết của một chuỗi; mỗi use case ở đây có liên kết tới file liên quan. Hai nơi khác nhau thì kiểm lại với đặc tả ở [Usecase.md](../../Document/diagrams/UseCaseDiagram/Usecase.md) rồi sửa nơi sai.

Bộ kịch bản đi cùng [bộ plan đồng bộ toàn diện](../../../plan/2026-12-24/dong-bo-toan-dien/README.md). Ca có ghi "plan SL…", "plan CU…", "plan CS…" kiểm phần vừa sửa ngày 2026-12-25: chạy những ca này trước.

## 1. Các file

| File | Phân hệ |
|---|---|
| [01-tai-khoan.md](01-tai-khoan.md) | Đăng ký, đăng nhập, hồ sơ, địa chỉ, thiết bị |
| [02-san-pham.md](02-san-pham.md) | Danh mục, tìm kiếm, trang sản phẩm, đăng và duyệt sản phẩm |
| [03-dat-hang-thanh-toan.md](03-dat-hang-thanh-toan.md) | Giỏ, đặt hàng, thanh toán, ký quỹ, sổ cái |
| [04-nguoi-ban-van-chuyen.md](04-nguoi-ban-van-chuyen.md) | Mở shop, KYC, cài đặt shop, ví, vận chuyển |
| [05-khuyen-mai.md](05-khuyen-mai.md) | Voucher, Flash Sale, Điểm Genie |
| [06-tuong-tac-tra-hang.md](06-tuong-tac-tra-hang.md) | Chat, đánh giá, trả hàng, hoàn tiền, thông báo |
| [07-quan-tri.md](07-quan-tri.md) | Nhân viên, quyền, khóa tài khoản, rút tiền, nhật ký, banner |
| [08-xuyen-suot.md](08-xuyen-suot.md) | Mười luồng đi qua nhiều phân hệ |

## 2. Chuẩn bị

| Việc | Cách làm |
|---|---|
| Môi trường | Dựng môi trường riêng theo [e2e-stack.md](../../../scripts/dev/e2e-stack.md): web `http://localhost:4330`, backend `18080`, thư `http://localhost:58025`. Không chạy trên CSDL đang dùng để phát triển |
| Web gọi API thật | `PUBLIC_REAL_API` phải đủ mọi cờ của `web/.env.example`. Thiếu cờ thì màn đó dùng dữ liệu giả và kết quả kiểm không có giá trị |
| Mật khẩu chung | `Genie@123` cho mọi tài khoản mẫu |
| Khách | `mai.tran@gmail.com` (đồng thời là chủ shop TechZone); tạo thêm hai khách mới |
| Chủ shop | `owner.home`, `owner.boutique`, `owner.beauty`, `owner.shoe`, `owner.travel`, đuôi `@genie.example` |
| Hồ sơ chờ duyệt | `kyc.travelgear`, `kyc.nhasachmoc`, `kyc.mebehappy`, `kyc.gombattrang`, `kyc.cheapelec`, đuôi `@genie.example` |
| Nhân viên | `yen.dh` (Admin), `phat.nt` (kiểm duyệt), `linh.tm` (tài chính), `truc.ht` (chăm sóc khách hàng), đuôi `@genie.example` |
| Trình duyệt | Ba cửa sổ tách phiên: khách, shop, nhân viên. Một điện thoại hoặc chế độ 360 px |
| Tệp mẫu | JPG nhỏ, JPG trên 10 MB, PDF, MP4 ngắn, tệp `.jpg` giả. Thẻ CCCD giả tạo bằng `scripts/dev/kyc-cards.py`; không dùng giấy tờ thật |

Ca có nhãn **[khóa]** cần khóa của dịch vụ ngoài. Không có khóa thì ghi "Chưa kiểm được", không đánh dấu đạt. ViettelPost, J&T và tra tên chủ tài khoản ngân hàng luôn là giả lập.

## 3. Cách ghi kết quả

| Ký hiệu | Nghĩa |
|---|---|
| ☐ | Chưa chạy |
| ☑ | Đạt: đúng **toàn bộ** cột "Kết quả mong đợi" |
| ☒ | Sai: ghi thêm bằng chứng và mã lỗi hoặc issue |
| — | Chưa kiểm được, ghi lý do |

| Loại ca | Hỏi điều gì |
|---|---|
| Chính | Người dùng bình thường làm được việc không |
| Biên | Giá trị sát giới hạn, danh sách trống, số lẻ |
| Sai dữ liệu | Hệ thống có chặn đúng chỗ và nói dễ hiểu không |
| Quyền | Có xem hoặc sửa được của người khác không |
| Đồng thời | Bấm hai lần, hai tab, hai người cùng lúc |
| Hết hạn | Mốc thời gian và tác vụ nền |
| Sự cố | Dịch vụ ngoài hoặc hạ tầng hỏng |
| Giao diện | Chữ, bố cục, bàn phím, tiếng Anh |

Thứ tự chạy: ca **Chính** của mọi use case trước. Còn ca Chính nào sai thì sửa xong mới chạy các loại khác của use case đó.

Mỗi lỗi ghi: mã ca, tài khoản, giờ, ảnh màn hình, mã lỗi `GNE-…` nếu có, kết quả thấy được. Lỗi về tiền kèm kết quả `scripts/sql/ledger-reconciliation.sql`.

Một use case được tick **Chạy** trong [checklist](../../Document/CHECKLIST_TIEN_DO_UC.md) khi người kiểm đã tự thao tác và mọi ca Chính, Sai dữ liệu, Quyền, Đồng thời của nó đạt. Ca Biên, Hết hạn, Sự cố, Giao diện còn sai thì phải có issue đi kèm.

## 4. Tua thời gian

Chỉ dùng trên CSDL thử. Thay `:o`, `:u`, `:s`, `:r` bằng id. Sửa xong thì chờ tác vụ tương ứng ở bảng dưới. **Không** sửa thẳng số dư ví, số dư Điểm: hệ thống sẽ khóa ví vì lệch dấu kiểm.

```sql
-- Phiên thanh toán hết 15 phút (:s = checkout_sessions.id)
UPDATE checkout_sessions SET expires_at = now() - interval '1 minute' WHERE id = :s;

-- Đơn đã giao đủ 7 ngày (:o = orders.id)
UPDATE orders SET delivered_at = delivered_at - interval '8 days' WHERE id = :o;
UPDATE escrow_ledgers SET release_eligible_at = release_eligible_at - interval '8 days' WHERE order_id = :o;

-- Shop không xác nhận đơn quá 24 giờ
UPDATE orders SET created_at = created_at - interval '25 hours',
                  payment_confirmed_at = payment_confirmed_at - interval '25 hours' WHERE id = :o;

-- Shop trễ bàn giao: vừa quá hạn (nhắc shop, báo khách); trễ 6 ngày (cảnh báo sắp hủy); trễ hơn 7 ngày (tự hủy)
UPDATE orders SET shipping_expected_at = now() - interval '1 hour' WHERE id = :o;
UPDATE orders SET shipping_expected_at = now() - interval '6 days 1 hour' WHERE id = :o;
UPDATE orders SET shipping_expected_at = now() - interval '7 days 1 hour',
                  handover_final_notice_at = now() - interval '25 hours' WHERE id = :o;

-- Hàng hoàn về quá 48 giờ không ai xử lý
UPDATE orders SET return_decision_due_at = now() - interval '1 minute' WHERE id = :o;

-- Yêu cầu trả hàng quá hạn ở bước hiện tại (:r = refund_requests.id)
UPDATE refund_requests SET shop_response_due_at = shop_response_due_at - interval '49 hours',
       evidence_requested_at = evidence_requested_at - interval '49 hours',
       shop_rejected_at = shop_rejected_at - interval '49 hours',
       return_due_at = return_due_at - interval '8 days' WHERE id = :r;

-- Hết hạn đình chỉ; hết hạn chờ xóa tài khoản; điểm danh hôm qua (:u = users.id)
UPDATE users SET suspended_until = now() - interval '1 minute' WHERE id = :u;
UPDATE users SET deletion_requested_at = now() - interval '31 days' WHERE id = :u;
UPDATE daily_checkins SET last_checkin_at = last_checkin_at - interval '1 day' WHERE customer_id = :u;

-- Hết hạn bổ sung KYC; hết chế độ nghỉ
UPDATE vendor_profiles SET kyc_supplement_deadline_at = now() - interval '1 minute' WHERE user_id = :u;
UPDATE vendor_profiles SET vacation_ends_at = now() - interval '1 minute' WHERE user_id = :u;
```

| Tác vụ | Chạy khi nào |
|---|---|
| Hủy phiên quá hạn thanh toán; mở và đóng Flash Sale | Mỗi 60 giây |
| Thông báo hẹn giờ | Mỗi 30 giây |
| Mở khóa đình chỉ hết hạn; khớp lại giao dịch ngân hàng; gửi lại email | Mỗi 5 phút |
| Giải ngân; tự xác nhận đơn; hạn trả hàng; hàng hoàn về; nhắc hàng thất lạc; bù kết quả cảm xúc | Mỗi 15 phút |
| Tự hoàn tất đơn; kết thúc chế độ nghỉ | Mỗi giờ, phút 0 |
| Nhắc và tự hủy đơn trễ bàn giao | Mỗi giờ, phút 20 |
| Điểm hết hạn 00:15 · hạn bổ sung KYC 01:00 · đối soát sổ cái 02:00 · ẩn danh tài khoản 02:30 · dọn phiên 03:00 · tỷ lệ phản hồi chat 03:30 · nhắc lệnh rút 09:00 | Hằng ngày, giờ Việt Nam |

Ở profile `local` có sẵn ba lệnh chạy ngay (cần đăng nhập): `POST /api/v1/dev/orders/auto-complete`, `POST /api/v1/dev/orders/return-timeout` và `POST /api/v1/dev/orders/handover`. Các tác vụ ban đêm: để môi trường chạy qua giờ đó; không chờ được thì ghi "Chưa kiểm được" kèm tên test tự động đã phủ.

## 5. Dùng chung cho ca Đồng thời và ca Quyền

- **Hai người cùng lúc:** mở sẵn hai cửa sổ ở bước cuối rồi bấm liền nhau. Ca cần nhiều hơn hai người thì gửi song song bằng script:

  ```bash
  for i in $(seq 1 20); do
    curl -s -o /dev/null -w '%{http_code}\n' -X POST "$BASE/api/v1/<đường dẫn>" \
      -H "Authorization: Bearer ${TOKENS[$i]}" -H "Idempotency-Key: $(uuidgen)" \
      -H 'Content-Type: application/json' -d "$BODY" &
  done; wait
  ```

- **Gọi thẳng API:** lấy access token ở tab Network của trình duyệt (header `Authorization`). Đường dẫn và mã lỗi tra ở [API_SPEC.md](../../Document/document/API_SPEC.md).
- **Kết quả đúng của ca Đồng thời:** một thao tác thắng, thao tác kia nhận câu báo đọc được; tồn kho, ví, Điểm không âm và không cộng hai lần.

## 6. Bảng phủ use case

**Tổng: 839 ca** (bảng dưới và 33 ca `TC-E2E` ở file 08). `node scripts/check-docs.mjs` đếm lại và báo khi số ca, mã ca hoặc use case bị lệch. Mã ca có dạng `TC-<PHÂN HỆ><SỐ UC>-<THỨ TỰ>`, ví dụ `TC-ORD07-04`. Thêm ca mới thì nối vào cuối bảng của use case, không đánh số lại.

| Use case | Tên | Tổng | Chính | Biên | Sai dữ liệu | Quyền | Đồng thời | Hết hạn | Sự cố | Giao diện |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| [UC-AUTH-01](01-tai-khoan.md#uc-auth-01--đăng-ký-tài-khoản-khách-hàng) | Đăng ký tài khoản khách hàng | 16 | 2 | 4 | 5 | 1 | 1 | 2 |  | 1 |
| [UC-AUTH-02](01-tai-khoan.md#uc-auth-02--đăng-nhập) | Đăng nhập | 16 | 4 | 4 | 3 | 3 | 1 | 1 |  |  |
| [UC-AUTH-03](01-tai-khoan.md#uc-auth-03--đăng-nhập-và-liên-kết-google-zalo) | Đăng nhập và liên kết Google, Zalo | 15 | 4 | 1 | 5 | 3 | 1 |  | 1 |  |
| [UC-AUTH-04](01-tai-khoan.md#uc-auth-04--quên-mật-khẩu) | Quên mật khẩu | 10 | 3 | 1 | 3 | 1 | 1 | 1 |  |  |
| [UC-AUTH-06](01-tai-khoan.md#uc-auth-06--đổi-hoặc-thiết-lập-mật-khẩu) | Đổi hoặc thiết lập mật khẩu | 9 | 3 | 1 | 3 | 1 |  |  |  | 1 |
| [UC-AUTH-08](01-tai-khoan.md#uc-auth-08--hồ-sơ-cá-nhân-và-đổi-email) | Hồ sơ cá nhân và đổi email | 10 | 2 | 2 | 3 | 1 | 1 | 1 |  |  |
| [UC-AUTH-09](01-tai-khoan.md#uc-auth-09--sổ-địa-chỉ) | Sổ địa chỉ | 11 | 4 | 2 | 3 | 1 |  |  | 1 |  |
| [UC-AUTH-10](01-tai-khoan.md#uc-auth-10--xóa-tài-khoản-và-ẩn-danh) | Xóa tài khoản và ẩn danh | 11 | 4 | 1 | 3 |  | 1 | 2 |  |  |
| [UC-AUTH-11](01-tai-khoan.md#uc-auth-11--đăng-xuất-và-thiết-bị) | Đăng xuất và thiết bị | 8 | 5 |  | 1 | 1 | 1 |  |  |  |
| [UC-CAT-01](02-san-pham.md#uc-cat-01--duyệt-cây-danh-mục) | Duyệt cây danh mục | 7 | 3 | 1 | 1 |  |  |  | 1 | 1 |
| [UC-CAT-02](02-san-pham.md#uc-cat-02--tìm-kiếm-sản-phẩm) | Tìm kiếm sản phẩm | 11 | 2 | 7 |  | 1 |  |  |  | 1 |
| [UC-CAT-04](02-san-pham.md#uc-cat-04--gợi-ý-và-từ-khóa-phổ-biến) | Gợi ý và từ khóa phổ biến | 7 | 4 | 1 |  |  | 1 |  | 1 |  |
| [UC-CAT-05](02-san-pham.md#uc-cat-05--lọc-và-sắp-xếp) | Lọc và sắp xếp | 11 | 7 | 3 |  |  |  |  |  | 1 |
| [UC-CAT-06](02-san-pham.md#uc-cat-06--trang-sản-phẩm) | Trang sản phẩm | 11 | 5 | 3 |  | 1 |  |  |  | 2 |
| [UC-CAT-07](02-san-pham.md#uc-cat-07--sản-phẩm-tương-tự) | Sản phẩm tương tự | 5 | 1 | 2 |  | 1 |  |  |  | 1 |
| [UC-CAT-08](02-san-pham.md#uc-cat-08--yêu-thích) | Yêu thích | 8 | 3 | 2 |  | 2 | 1 |  |  |  |
| [UC-CAT-09](02-san-pham.md#uc-cat-09--đăng-sản-phẩm-mới) | Đăng sản phẩm mới | 15 | 4 | 4 | 4 | 1 | 1 |  |  | 1 |
| [UC-CAT-10](02-san-pham.md#uc-cat-10--sửa-sản-phẩm) | Sửa sản phẩm | 9 | 5 |  | 1 | 1 | 2 |  |  |  |
| [UC-CAT-11](02-san-pham.md#uc-cat-11--ẩn-khóa-xóa-sản-phẩm) | Ẩn, khóa, xóa sản phẩm | 8 | 5 | 1 | 2 |  |  |  |  |  |
| [UC-CAT-12](02-san-pham.md#uc-cat-12--kiểm-duyệt-bằng-ai) | Kiểm duyệt bằng AI | 9 | 3 | 1 |  | 1 | 1 |  | 2 | 1 |
| [UC-CAT-13](02-san-pham.md#uc-cat-13--duyệt-sản-phẩm-bằng-người) | Duyệt sản phẩm bằng người | 9 | 5 | 1 | 1 | 1 | 1 |  |  |  |
| [UC-CAT-14](02-san-pham.md#uc-cat-14--danh-mục-sàn-và-hoa-hồng) | Danh mục sàn và hoa hồng | 10 | 5 | 2 | 2 | 1 |  |  |  |  |
| [UC-CAT-15](02-san-pham.md#uc-cat-15--thuộc-tính-theo-ngành) | Thuộc tính theo ngành | 8 | 5 | 1 | 2 |  |  |  |  |  |
| [UC-CAT-16](02-san-pham.md#uc-cat-16--trang-shop) | Trang shop | 8 | 5 | 1 |  | 1 |  |  |  | 1 |
| [UC-CAT-17](02-san-pham.md#uc-cat-17--đề-xuất-danh-mục) | Đề xuất danh mục | 7 | 2 | 2 | 1 |  | 2 |  |  |  |
| [UC-CAT-18](02-san-pham.md#uc-cat-18--chia-sẻ-sản-phẩm) | Chia sẻ sản phẩm | 7 | 4 | 2 | 1 |  |  |  |  |  |
| [UC-ORD-01](03-dat-hang-thanh-toan.md#uc-ord-01--giỏ-hàng) | Giỏ hàng | 14 | 4 | 4 | 1 | 2 | 2 | 1 |  |  |
| [UC-ORD-04](03-dat-hang-thanh-toan.md#uc-ord-04--xem-trước-và-tách-đơn-theo-shop) | Xem trước và tách đơn theo shop | 8 | 3 | 2 | 1 |  | 1 |  |  | 1 |
| [UC-ORD-06](03-dat-hang-thanh-toan.md#uc-ord-06--phí-vận-chuyển) | Phí vận chuyển | 8 | 4 | 1 | 1 |  |  |  | 2 |  |
| [UC-ORD-07](03-dat-hang-thanh-toan.md#uc-ord-07--đặt-hàng) | Đặt hàng | 13 | 3 | 1 | 3 | 3 | 2 |  | 1 |  |
| [UC-ORD-08](03-dat-hang-thanh-toan.md#uc-ord-08--tự-hủy-đơn-quá-hạn-thanh-toán) | Tự hủy đơn quá hạn thanh toán | 7 | 2 | 1 |  |  | 1 | 2 | 1 |  |
| [UC-ORD-09](03-dat-hang-thanh-toan.md#uc-ord-09--theo-dõi-đơn) | Theo dõi đơn | 8 | 4 | 2 |  | 1 |  |  | 1 |  |
| [UC-ORD-10](03-dat-hang-thanh-toan.md#uc-ord-10--khách-hủy-đơn) | Khách hủy đơn | 11 | 6 |  | 2 | 1 | 1 | 1 |  |  |
| [UC-ORD-11](03-dat-hang-thanh-toan.md#uc-ord-11--xác-nhận-đã-nhận-hàng) | Xác nhận đã nhận hàng | 7 | 3 | 1 | 2 |  | 1 |  |  |  |
| [UC-ORD-12](03-dat-hang-thanh-toan.md#uc-ord-12--tự-hoàn-tất-sau-7-ngày) | Tự hoàn tất sau 7 ngày | 6 | 1 | 1 |  |  |  | 4 |  |  |
| [UC-PAY-01](03-dat-hang-thanh-toan.md#uc-pay-01--thanh-toán-vnpay-và-vietqr) | Thanh toán VNPay và VietQR | 11 | 5 | 1 | 1 | 1 | 1 |  | 1 | 1 |
| [UC-PAY-03](03-dat-hang-thanh-toan.md#uc-pay-03--ipn-vnpay-và-webhook-sepay) | IPN VNPay và webhook SePay | 10 | 2 | 2 | 2 |  | 2 |  | 2 |  |
| [UC-PAY-05](03-dat-hang-thanh-toan.md#uc-pay-05--ký-quỹ-và-hoa-hồng) | Ký quỹ và hoa hồng | 9 | 6 | 1 | 2 |  |  |  |  |  |
| [UC-PAY-06](03-dat-hang-thanh-toan.md#uc-pay-06--sổ-cái-và-tất-toán) | Sổ cái và tất toán | 11 | 4 |  | 2 | 2 | 1 | 1 |  | 1 |
| [UC-PAY-07](03-dat-hang-thanh-toan.md#uc-pay-07--giải-ngân-về-ví-shop) | Giải ngân về ví shop | 7 | 2 | 1 | 1 |  | 1 | 1 | 1 |  |
| [UC-VND-01](04-nguoi-ban-van-chuyen.md#uc-vnd-01--mở-shop) | Mở shop | 7 | 2 | 1 | 2 | 1 | 1 |  |  |  |
| [UC-VND-02](04-nguoi-ban-van-chuyen.md#uc-vnd-02--nộp-hồ-sơ-xác-minh) | Nộp hồ sơ xác minh | 10 | 5 | 2 | 2 | 1 |  |  |  |  |
| [UC-VND-03](04-nguoi-ban-van-chuyen.md#uc-vnd-03--thẩm-định-tự-động) | Thẩm định tự động | 11 | 7 | 1 |  | 1 | 1 |  | 1 |  |
| [UC-VND-04](04-nguoi-ban-van-chuyen.md#uc-vnd-04--duyệt-hồ-sơ) | Duyệt hồ sơ | 9 | 5 |  |  | 2 | 1 | 1 |  |  |
| [UC-VND-05](04-nguoi-ban-van-chuyen.md#uc-vnd-05--địa-chỉ-kho) | Địa chỉ kho | 7 | 3 |  | 1 | 1 |  |  | 1 | 1 |
| [UC-VND-06](04-nguoi-ban-van-chuyen.md#uc-vnd-06--trả-lời-tự-động) | Trả lời tự động | 7 | 5 | 1 | 1 |  |  |  |  |  |
| [UC-VND-07](04-nguoi-ban-van-chuyen.md#uc-vnd-07--tài-khoản-nhận-tiền) | Tài khoản nhận tiền | 8 | 2 | 1 | 3 | 1 |  |  |  | 1 |
| [UC-VND-08](04-nguoi-ban-van-chuyen.md#uc-vnd-08--báo-cáo-bán-hàng) | Báo cáo bán hàng | 8 | 3 | 2 | 1 | 1 |  |  |  | 1 |
| [UC-VND-19](04-nguoi-ban-van-chuyen.md#uc-vnd-19--tạm-nghỉ) | Tạm nghỉ | 7 | 3 | 1 | 1 |  | 1 | 1 |  |  |
| [UC-VND-20](04-nguoi-ban-van-chuyen.md#uc-vnd-20--ví-của-shop) | Ví của shop | 8 | 4 | 2 |  | 1 |  |  |  | 1 |
| [UC-VND-21](04-nguoi-ban-van-chuyen.md#uc-vnd-21--cài-đặt-gian-hàng) | Cài đặt gian hàng | 8 | 3 | 2 | 2 |  | 1 |  |  |  |
| [UC-LOG-01](04-nguoi-ban-van-chuyen.md#uc-log-01--nhận-đơn-và-đóng-gói) | Nhận đơn và đóng gói | 14 | 5 | 3 | 1 | 1 | 2 | 2 |  |  |
| [UC-LOG-02](04-nguoi-ban-van-chuyen.md#uc-log-02--vận-đơn-và-phiếu-gửi-hàng) | Vận đơn và phiếu gửi hàng | 7 | 1 |  | 1 | 1 | 1 |  | 3 |  |
| [UC-LOG-03](04-nguoi-ban-van-chuyen.md#uc-log-03--hành-trình-hoàn-về-thất-lạc-đối-soát-cod) | Hành trình, hoàn về, thất lạc, đối soát COD | 15 | 7 |  | 2 | 1 | 3 | 2 |  |  |
| [UC-LOG-15](04-nguoi-ban-van-chuyen.md#uc-log-15--chọn-hãng-vận-chuyển) | Chọn hãng vận chuyển | 7 | 2 | 1 | 1 |  |  |  | 2 | 1 |
| [UC-LOG-16](04-nguoi-ban-van-chuyen.md#uc-log-16--xác-nhận-hoặc-từ-chối-đơn) | Xác nhận hoặc từ chối đơn | 7 | 3 | 1 | 1 |  | 1 | 1 |  |  |
| [UC-PRO-01](05-khuyen-mai.md#uc-pro-01--voucher-của-shop) | Voucher của shop | 10 | 3 | 3 | 3 | 1 |  |  |  |  |
| [UC-PRO-02](05-khuyen-mai.md#uc-pro-02--voucher-toàn-sàn) | Voucher toàn sàn | 9 | 4 | 1 | 2 | 1 | 1 |  |  |  |
| [UC-PRO-03](05-khuyen-mai.md#uc-pro-03--kho-voucher) | Kho voucher | 7 | 2 | 1 | 1 | 2 | 1 |  |  |  |
| [UC-PRO-04](05-khuyen-mai.md#uc-pro-04--chồng-voucher-khi-thanh-toán) | Chồng voucher khi thanh toán | 12 | 5 | 4 | 1 | 1 | 1 |  |  |  |
| [UC-PRO-05](05-khuyen-mai.md#uc-pro-05--tổ-chức-flash-sale) | Tổ chức Flash Sale | 9 | 3 | 2 | 3 |  |  | 1 |  |  |
| [UC-PRO-06](05-khuyen-mai.md#uc-pro-06--mua-flash-sale) | Mua Flash Sale | 8 | 2 | 2 | 1 | 1 | 1 | 1 |  |  |
| [UC-PRO-08](05-khuyen-mai.md#uc-pro-08--điểm-danh) | Điểm danh | 6 | 1 | 2 |  | 1 | 1 | 1 |  |  |
| [UC-PRO-09](05-khuyen-mai.md#uc-pro-09--số-dư-lịch-sử-đổi-quà) | Số dư, lịch sử, đổi quà | 8 | 3 |  | 3 |  | 1 | 1 |  |  |
| [UC-PRO-10](05-khuyen-mai.md#uc-pro-10--dùng-điểm-khi-thanh-toán) | Dùng Điểm khi thanh toán | 7 | 3 | 3 |  |  | 1 |  |  |  |
| [UC-SOC-01](06-tuong-tac-tra-hang.md#uc-soc-01--chat-khách-và-shop) | Chat khách và shop | 10 | 3 | 3 | 1 | 1 | 1 |  |  | 1 |
| [UC-SOC-02](06-tuong-tac-tra-hang.md#uc-soc-02--gửi-ảnh-thẻ-sản-phẩm-thẻ-đơn) | Gửi ảnh, thẻ sản phẩm, thẻ đơn | 6 | 2 | 2 |  | 2 |  |  |  |  |
| [UC-SOC-03](06-tuong-tac-tra-hang.md#uc-soc-03--đánh-giá-sản-phẩm) | Đánh giá sản phẩm | 9 | 5 | 1 | 1 |  | 1 |  |  | 1 |
| [UC-SOC-04](06-tuong-tac-tra-hang.md#uc-soc-04--shop-phản-hồi) | Shop phản hồi | 6 | 2 | 1 | 2 | 1 |  |  |  |  |
| [UC-SOC-05](06-tuong-tac-tra-hang.md#uc-soc-05--báo-cáo-và-kiểm-duyệt-đánh-giá) | Báo cáo và kiểm duyệt đánh giá | 7 | 3 |  | 1 | 1 | 1 |  |  | 1 |
| [UC-SOC-06](06-tuong-tac-tra-hang.md#uc-soc-06--theo-dõi-shop) | Theo dõi shop | 6 | 2 |  | 1 | 2 | 1 |  |  |  |
| [UC-AI-07](06-tuong-tac-tra-hang.md#uc-ai-07--phân-tích-cảm-xúc-đánh-giá) | Phân tích cảm xúc đánh giá | 7 | 2 | 1 |  | 2 |  |  | 1 | 1 |
| [UC-SUP-01](06-tuong-tac-tra-hang.md#uc-sup-01--tạo-yêu-cầu-trả-hàng) | Tạo yêu cầu trả hàng | 11 | 4 | 1 | 4 | 1 | 1 |  |  |  |
| [UC-SUP-02](06-tuong-tac-tra-hang.md#uc-sup-02--shop-xử-lý-yêu-cầu) | Shop xử lý yêu cầu | 12 | 4 |  | 2 | 1 |  | 5 |  |  |
| [UC-SUP-03](06-tuong-tac-tra-hang.md#uc-sup-03--sàn-phân-xử) | Sàn phân xử | 9 | 6 |  | 1 | 1 | 1 |  |  |  |
| [UC-SUP-04](06-tuong-tac-tra-hang.md#uc-sup-04--hoàn-tiền) | Hoàn tiền | 12 | 6 | 2 |  |  | 2 |  | 2 |  |
| [UC-NOT-01](06-tuong-tac-tra-hang.md#uc-not-01--thông-báo-trong-ứng-dụng) | Thông báo trong ứng dụng | 9 | 4 | 1 |  | 1 | 1 |  | 1 | 1 |
| [UC-NOT-03](06-tuong-tac-tra-hang.md#uc-not-03--email-giao-dịch) | Email giao dịch | 8 | 2 | 1 |  | 1 | 1 |  | 2 | 1 |
| [UC-NOT-05](06-tuong-tac-tra-hang.md#uc-not-05--thông-báo-toàn-sàn) | Thông báo toàn sàn | 9 | 4 | 1 | 2 | 1 | 1 |  |  |  |
| [UC-ADM-01](07-quan-tri.md#uc-adm-01--nhân-viên-và-lời-mời) | Nhân viên và lời mời | 12 | 5 | 1 | 3 | 1 | 1 | 1 |  |  |
| [UC-ADM-02](07-quan-tri.md#uc-adm-02--phân-quyền) | Phân quyền | 10 | 4 | 1 | 2 | 1 | 1 |  |  | 1 |
| [UC-ADM-03](07-quan-tri.md#uc-adm-03--khóa-và-mở-khóa-tài-khoản) | Khóa và mở khóa tài khoản | 12 | 5 | 1 | 2 | 2 | 1 | 1 |  |  |
| [UC-ADM-04](07-quan-tri.md#uc-adm-04--shop-rút-tiền) | Shop rút tiền | 10 | 2 | 2 | 4 | 1 | 1 |  |  |  |
| [UC-ADM-05](07-quan-tri.md#uc-adm-05--duyệt-chi) | Duyệt chi | 11 | 3 | 1 | 2 | 1 | 2 | 1 |  | 1 |
| [UC-ADM-06](07-quan-tri.md#uc-adm-06--tổng-quan-sàn) | Tổng quan sàn | 8 | 5 | 1 |  | 1 |  |  |  | 1 |
| [UC-ADM-07](07-quan-tri.md#uc-adm-07--nhật-ký-hệ-thống) | Nhật ký hệ thống | 8 | 2 | 2 |  | 3 |  |  |  | 1 |
| [UC-ADM-12](07-quan-tri.md#uc-adm-12--banner-và-trang-chiến-dịch) | Banner và trang chiến dịch | 12 | 6 | 1 | 3 |  |  | 1 |  | 1 |
| [E2E-01](08-xuyen-suot.md#e2e-01--từ-người-lạ-tới-người-bán-có-tiền-trong-tài-khoản) | Từ người lạ tới người bán có tiền trong tài khoản | 3 | 3 |  |  |  |  |  |  |  |
| [E2E-02](08-xuyen-suot.md#e2e-02--một-phiên-hai-shop-một-đơn-hủy-một-đơn-trả-hàng) | Một phiên hai shop, một đơn hủy, một đơn trả hàng | 3 | 3 |  |  |  |  |  |  |  |
| [E2E-03](08-xuyen-suot.md#e2e-03--cod-trọn-vòng) | COD trọn vòng | 2 | 2 |  |  |  |  |  |  |  |
| [E2E-04](08-xuyen-suot.md#e2e-04--khóa-shop-giữa-lúc-đang-bán) | Khóa shop giữa lúc đang bán | 3 | 3 |  |  |  |  |  |  |  |
| [E2E-05](08-xuyen-suot.md#e2e-05--flash-sale-đông-người) | Flash Sale đông người | 2 | 1 |  |  |  | 1 |  |  |  |
| [E2E-06](08-xuyen-suot.md#e2e-06--trọn-đời-một-tài-khoản) | Trọn đời một tài khoản | 1 | 1 |  |  |  |  |  |  |  |
| [E2E-07](08-xuyen-suot.md#e2e-07--hệ-thống-bị-gián-đoạn) | Hệ thống bị gián đoạn | 5 |  |  |  |  |  |  | 5 |  |
| [E2E-08](08-xuyen-suot.md#e2e-08--soát-giao-diện-mọi-màn) | Soát giao diện mọi màn | 8 |  |  |  |  |  |  |  | 8 |
| [E2E-09](08-xuyen-suot.md#e2e-09--kiểm-quyền-chéo) | Kiểm quyền chéo | 4 |  |  |  | 4 |  |  |  |  |
| [E2E-10](08-xuyen-suot.md#e2e-10--nội-dung-trang-chính-sách) | Nội dung trang chính sách | 2 | 1 |  |  |  |  |  |  | 1 |
| **Tổng** | | **839** | **329** | **128** | **126** | **81** | **66** | **37** | **33** | **39** |
