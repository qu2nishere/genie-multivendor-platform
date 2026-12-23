# PLAN SỬA LỖI RÀ SOÁT: CỜ API, VOUCHER THEO NGÀNH, NHẬT KÝ, HOA HỒNG SHOP

| | |
|---|---|
| **Ngày lập** | 2026-12-23 |
| **Nguồn chuẩn** | [Policy_Voucher_Commission_Escrow_Refund.md](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md), [API_SPEC.md](../../../docs/Document/document/API_SPEC.md) |
| **Theo dõi** | [progress_sua_loi_ra_soat.md](./progress_sua_loi_ra_soat.md) |
| **Plan trước** | [plan_sua_so_cai.md](../../2026-12-22/so-cai/plan_sua_so_cai.md) |
| **Phạm vi** | CSDL, backend `server-spring`, giao diện `web`, cấu hình deploy, tài liệu, test |
| **Ngoài phạm vi** | Phân cụm khách hàng bằng học máy: chủ dự án quyết định bỏ ngày 2026-12-23. Giữ nguyên 87 use case |
| **Tổng** | 49 task, 9 giai đoạn, 9 PR |
| **Trạng thái** | Đã chốt mục 4 theo đề xuất (2026-12-23), đang làm |

Viết tắt đường dẫn: `BE/` = `server-spring/src/main/java/com/genie/` · `BT/` = `server-spring/src/test/java/com/genie/` · `DB/` = `server-spring/src/main/resources/db/` · `FE/` = `web/src/features/`.

## 1. Tóm tắt

Các kết luận dưới đây đến từ việc **đọc code**, chưa chạy tái hiện. Mỗi giai đoạn bắt đầu bằng test đỏ để xác nhận lỗi rồi mới sửa.

| # | Lỗi | Hậu quả | Mức độ | Giai đoạn |
|---|---|---|---|---|
| 1 | Bốn cờ API thật chưa bật: `bank-transactions`, `carrier-claims`, `settlements`, `payment-refunds` | Giao dịch ngân hàng, Khoản đòi hãng, Tất toán và lệnh hoàn trả trùng đang hiện **dữ liệu giả**, dù backend đã xong | Nghiêm trọng | F01 |
| 2 | Form voucher của Admin chỉ chọn được ngành gốc | Muốn giảm cho Điện thoại thì phải chọn cả Điện tử, tức là **giảm nhầm cho mọi ngành con** | Cao | F03 |
| 3 | Form voucher của shop chỉ hiện ngành cấp 2 | Không chọn được cấp 1 và cấp 3 | Trung bình | F02, F03 |
| 4 | Ô loại trừ ngành chỉ giữ một ngành | Voucher có 2 ngành loại trừ, đổi ô này rồi lưu thì **mất ngành còn lại** | Trung bình | F03 |
| 5 | Cho phép chọn ngành con nhưng loại trừ ngành cha | Voucher lưu được mà không áp dụng cho sản phẩm nào | Trung bình | F02 |
| 6 | Tạo, sửa, ẩn, xóa danh mục không ghi nhật ký | Không biết ai đã đổi cây danh mục | Cao | F04 |
| 7 | `system_logs` chưa có chặn ở CSDL | Tài liệu nói "chỉ ghi thêm", nhưng một câu SQL vẫn sửa hoặc xóa được | Cao | F04 |
| 8 | Hoa hồng riêng của shop chỉ đặt được lúc duyệt KYC | Đặt sai không sửa được. Khoảng cho phép là 0–50%, lệch với 3,5–8% của ngành | Cao | F05 |
| 9 | Tab "Cần chú ý" của shop chỉ xét số sao | Đánh giá 5 sao nhưng lời lẽ tiêu cực bị bỏ sót, dù AI đã gắn nhãn | Trung bình | F06 |
| 10 | Shop gửi lệnh rút tiền không ghi nhật ký | Chỉ có dấu vết lúc duyệt hoặc từ chối | Thấp | F04 |
| 11 | Thiếu backend: tìm nhanh của shop, trang chiến dịch, thương hiệu xác minh | Ba chỗ này luôn dùng dữ liệu giả | Trung bình | F07 |

**Phần đã soát và đúng, không sửa:**

- **Voucher không leo từ con lên cha.** Backend lấy ngành của sản phẩm cùng các ngành **phía trên** rồi so với ngành của voucher. Voucher Điện thoại không áp dụng cho sản phẩm nằm thẳng ở Điện tử; voucher Điện tử thì áp dụng cho Điện thoại. Lỗi 2 nằm ở form, không nằm ở luật tính.
- Hoa hồng mặc định và theo ngành cấu hình được; ngành con lấy theo cha gần nhất; chỉ áp dụng cho đơn mới.
- Menu có 21 mục của Admin và 11 mục của Seller, mục nào cũng có đường dẫn và màn hình.
- Hoàn tiền, rút tiền, phân quyền nhân viên đã có code và test. Phần còn thiếu là chạy tay (F08).

### Thứ tự làm

| Giai đoạn | Nội dung | Phụ thuộc | Migration |
|---|---|---|---|
| F00 | Chốt quyết định, sửa tài liệu trước | Chốt mục 4 | |
| F01 | Bật cờ và thêm phép kiểm cờ | | |
| F02 | Luật voucher theo ngành ở backend | F00 | |
| F03 | Ô chọn ngành dạng cây | F02 | |
| F04 | Nhật ký danh mục và khóa `system_logs` | F00 | V46 |
| F05 | Sửa hoa hồng riêng của shop | F00 | |
| F06 | Tab "Cần chú ý" dùng nhãn AI | F00 | |
| F07 | Ba API còn thiếu | F00, F01 | |
| F08 | Nghiệm thu | Tất cả | |

F01 không cần chờ quyết định nào, nên làm ngay. F02 đến F06 không đụng nhau, có thể chia người làm.

## 2. Nguyên nhân trong code

### 2.1 Cờ API (lỗi 1)

- `isMocked('<cờ>')` trả dữ liệu giả khi `PUBLIC_USE_MOCK=true` và cờ không có trong `PUBLIC_REAL_API`.
- Code web dùng **58 cờ**, danh sách đang bật có 53. Danh sách này bị chép ở 5 nơi: `web/.env.example`, `web/Dockerfile`, `deploy/.env.example`, `deploy/docker-compose.yml` và `web/.env` trên từng máy.
- Cả 5 nơi thiếu đúng 5 cờ: bốn cờ của plan sổ cái, cộng `seller-search` (chưa có backend nên thiếu là đúng).
- Không có phép kiểm nào so code với các danh sách, nên quên thêm cờ thì test vẫn xanh.

### 2.2 Form voucher (lỗi 2, 3, 4)

| Chỗ | Hiện tại |
|---|---|
| [PlatformVouchersPage.tsx:111](../../../web/src/features/admin-marketing/ui/PlatformVouchersPage.tsx#L111) | Gọi `listRootCategories`, chỉ có ngành gốc |
| [promo.api.ts:269](../../../web/src/features/seller-promotions/infrastructure/promo.api.ts#L269) | `cats.flatMap((c) => c.children ?? [])`, chỉ có cấp 2 |
| `BE/catalog/product/application/SellerCatalogService.java` `tree()` | Chỉ trả 2 cấp, cấp 3 bị bỏ |
| [VoucherFormModal.tsx:461](../../../web/src/features/seller-promotions/ui/VoucherFormModal.tsx#L461) | Đọc `excludedCategoryIds?.[0]`, ghi lại mảng một phần tử |

### 2.3 Kiểm tra dữ liệu voucher (lỗi 5)

`VoucherInputValidator` dòng 163 chỉ so hai danh sách có **trùng mã** hay không, chưa xét quan hệ cha con. `VoucherReadModel.activeCategories` chỉ xét ngành đó đang bật, chưa xét ngành cha đã ẩn.

### 2.4 Nhật ký (lỗi 6, 7, 10)

- `CategoryAdminService` chỉ `log.info`. `CategoryAttributeService` và `CategoryProposalService` cũng không gọi `AuditLogger`. Riêng đổi hoa hồng đã ghi `COMMISSION_UPDATED`.
- `delete(long id, long actorId)` không nhận `ClientInfo`, nên chưa có IP và trình duyệt để ghi.
- `financial_ledger` có trigger `financial_ledger_append_only()` từ V28; `system_logs` thì không. SRS và LUU_TRU_DU_LIEU đều ghi bảng này "chỉ ghi thêm".
- Bốn chỗ trong test đang sửa hoặc xóa `system_logs`, trigger sẽ làm chúng đỏ: `BT/admin/AuditLogQueryIT.java:67`, `BT/admin/AuditLogTestSupport.java:56`, `BT/catalog/category/CommissionIT.java:75`, `BT/support/IntegrationTestBase.java:236`.

### 2.5 Hoa hồng shop (lỗi 8)

`VendorProfile.setNegotiatedCommission` chỉ được gọi ở `KycReviewService.approve`, với trần 50%. Không có API xem hay sửa sau đó. Thứ tự áp dụng (shop, rồi ngành, rồi mặc định) đã đúng policy.

### 2.6 "Cần chú ý" (lỗi 9)

`SellerReviewService.Filter.LOW_RATING` là `r.rating <= 3`. Hàng chờ kiểm duyệt của Admin thì đã dùng nhãn `NEGATIVE` với điểm từ 0,85.

## 3. Thiết kế sau khi sửa

### 3.1 Phép kiểm cờ

Thêm `scripts/check-api-flags.mjs`, chạy trong `npm run verify`:

1. Quét `web/src` lấy mọi `isMocked('…')`.
2. Đọc danh sách ở 4 file có trong git.
3. Báo lỗi khi: code có cờ mà file thiếu, file có cờ mà code không dùng, một file lặp cờ, hoặc 4 file khác nhau.
4. Cờ chưa có backend phải khai trong danh sách chờ kèm lý do. Danh sách chờ rỗng sau F07.

`web/.env` không nằm trong git, nên script chỉ **cảnh báo** khi file này thiếu cờ, không chặn.

### 3.2 Quy tắc voucher theo ngành

| Voucher áp dụng cho | Sản phẩm nằm ở | Kết quả |
|---|---|---|
| Điện tử | Điện tử | Áp dụng |
| Điện tử | Điện thoại (con) | Áp dụng |
| Điện tử | Điện thoại › Android (cháu) | Áp dụng |
| Điện thoại | Điện tử (cha) | **Không** |
| Điện thoại | Laptop (anh em) | **Không** |
| Điện tử, loại trừ Điện thoại | Điện thoại hoặc cháu của nó | **Không** |
| Điện tử, loại trừ Điện thoại | Laptop | Áp dụng |

Đây là luật hiện có, bảng này thành test. Luật mới duy nhất: **không được loại trừ ngành trùng với, hoặc nằm trên, một ngành đang áp dụng** (`422`, trường `excluded_category_ids`, mã chi tiết `OVERLAP` sẵn có).

### 3.3 Ô chọn ngành

- Hiện đủ 3 cấp, có ô tìm không phân biệt dấu, ghi cả đường dẫn "Điện tử › Điện thoại".
- Tick ngành cha thì ngành con tự hiện là "đã gồm", không tick riêng được. Chỉ gửi mã ngành cha.
- Dưới ô có một câu xác nhận: *"Áp dụng cho Điện thoại và các ngành con. Không áp dụng cho Điện tử."*
- Ô loại trừ dùng cùng thành phần, chọn được nhiều. Khi phạm vi là theo ngành thì chỉ chọn được ngành nằm **dưới** ngành áp dụng.
- Voucher cũ có ngành đã ẩn: vẫn hiện tên kèm nhãn "Đã ẩn", không tự bỏ.

### 3.4 Nhật ký

| Mã mới | Khi nào | `details` |
|---|---|---|
| `CATEGORY_CREATED` | Tạo ngành, kể cả từ đề xuất được duyệt | tên, đường dẫn, `proposal_id` nếu có |
| `CATEGORY_UPDATED` | Sửa tên, slug, thứ tự, giấy phép, chuyển ngành cha | `changes {trường: {from, to}}` |
| `CATEGORY_ACTIVATED`, `CATEGORY_DEACTIVATED` | Hiện hoặc ẩn | tên, số ngành con bị ảnh hưởng |
| `CATEGORY_DELETED` | Xóa | ảnh chụp ngành trước khi xóa |
| `CATEGORY_ATTRIBUTE_CHANGED` | Thêm, sửa, bật, tắt thuộc tính | mã thuộc tính, `changes` |
| `CATEGORY_PROPOSAL_REVIEWED` | Duyệt hoặc từ chối đề xuất | kết quả, lý do |
| `WITHDRAWAL_REQUESTED` | Shop gửi lệnh rút | mã lệnh, số tiền; **không** ghi số tài khoản |

Một thao tác vừa sửa tên vừa sửa hoa hồng ghi hai dòng: `CATEGORY_UPDATED` và `COMMISSION_UPDATED` (dòng sau đã có, không ghi trùng).

**V46** `V46__category_audit_and_append_only_logs.sql`: khai lại `ck_system_logs_action_type` với đủ mã cũ cộng 8 mã trên; tạo trigger `BEFORE UPDATE OR DELETE` theo mẫu V28.

Giới hạn cần nói rõ khi bảo vệ: trigger chặn lỗi ứng dụng và câu SQL gõ nhầm. Người có quyền chủ CSDL vẫn tắt được trigger.

### 3.5 Hoa hồng riêng của shop

| API | Quyền | Nội dung |
|---|---|---|
| `GET /admin/shop-commissions?q=&page=` | `UPDATE_COMMISSION` | Shop đang có mức riêng; `q` tìm shop để thêm |
| `PATCH /admin/shops/{id}/commission` | `UPDATE_COMMISSION` | `{ "rate": 4.5, "reason": "…" }`; `rate: null` là bỏ mức riêng |

- Ghi `COMMISSION_UPDATED` với `shop_id`, `from`, `to`, `reason`, giống lúc duyệt KYC.
- Chỉ áp dụng cho đơn tạo sau đó; đơn cũ đã chụp tỷ lệ.
- Màn `/admin/commission` thêm khối "Shop có mức riêng". Shop nhận thông báo khi mức đổi.

### 3.6 Ba API còn thiếu

| API | Cách làm |
|---|---|
| `GET /seller/search` | Theo API_SPEC 10.1b: từ 2 ký tự, tối đa 5 dòng mỗi nhóm, chỉ dữ liệu của shop đang gọi, trả rỗng khi chưa `VERIFIED`. Đơn và sản phẩm thuộc hai module nên mỗi module mở một cổng đọc riêng |
| `GET /public/brands/verified` | Đọc `brands.is_verified = TRUE`. Web đang chờ `string[]`, spec trả danh sách đối tượng: sửa **web** theo spec |
| `GET /public/campaigns/{slug}`, `/slugs` | Theo Q6. Web gọi `USE_MOCK` thẳng, phải đổi sang `isMocked('campaigns')` |

## 4. Quyết định cần chốt

| # | Câu hỏi | Lựa chọn | Đề xuất | Chặn |
|---|---|---|---|---|
| Q1 | Loại trừ ngành cha của ngành đang áp dụng? | A. Chặn 422 · B. Cho lưu, chỉ cảnh báo | **A**, vì voucher đó không bao giờ dùng được | F02 |
| Q2 | Shop được chọn ngành cấp mấy? | A. Cả 3 cấp · B. Giữ cấp 2 | **A**, giống Admin | F02, F03 |
| Q3 | Khoảng hoa hồng riêng của shop? | A. 0–8% · B. Giữ 0–50% · C. 3,5–8% như ngành | **A**: thỏa thuận riêng để giảm phí, không để thu cao hơn trần ngành; 0% dùng cho ưu đãi mở shop | F05 |
| Q4 | Shop đang có mức riêng trên 8%? | A. Giữ nguyên, lần sửa sau phải theo khoảng mới · B. Tự hạ về 8% | **A**, không tự đổi thỏa thuận đã có | F05 |
| Q5 | "Cần chú ý" tính thế nào? | A. Từ 3 sao trở xuống **hoặc** AI báo tiêu cực từ 0,85 · B. Chỉ theo AI · C. Giữ nguyên | **A**. Mô hình còn sai (macro-F1 khoảng 0,62–0,64), nên chỉ dùng để bổ sung | F06 |
| Q6 | Nội dung trang chiến dịch để ở đâu? | A. File cấu hình `campaigns.yml` ở backend · B. Bảng mới và màn quản trị · C. Bỏ trang | **A**: UC-ADM-12 ghi "chiến dịch tĩnh". B tốn thêm bảng và màn hình | F07 |
| Q7 | Ghi `WITHDRAWAL_REQUESTED`? | A. Có · B. Không | **A**, đây là thao tác tiền | F04 |

## 5. Nguyên tắc

1. Test đỏ trước, sửa sau. Mỗi lỗi ở mục 1 phải có ít nhất một test sẽ đỏ nếu lỗi quay lại.
2. Migration đã merge không sửa. Chỉ **thêm** mã enum, không đổi tên (NFR-12).
3. Luật tiền (F05) sửa policy trước rồi mới sửa code.
4. Chữ trên màn hình có đủ vi và en. Màn mới kiểm ở 9 theme.
5. Mã lỗi mới thêm ở `ErrorCode.java`, `error-codes.ts` và khóa `errors.GNE-*`. Plan này chưa cần mã mới.
6. Mỗi giai đoạn một nhánh, xếp chồng từ `feature/ledger-acceptance`. Trước khi xong phải chạy đủ `./mvnw clean verify` và `npm run verify`, không chỉ chạy test của phần vừa sửa.

## 6. Công việc

### F00. Chốt và sửa tài liệu

**Nhánh** `docs/audit-fixes` · **PR** `docs: define voucher category, shop commission and audit rules`

- **F00.01** Chốt Q1 đến Q7, ghi vào progress.
- **F00.02** Policy: thêm bảng 3.2 và khoảng hoa hồng riêng (Q3, Q4).
- **F00.03** `ENTITY.md`, `GIAI_NGHIA_ENTITY.md`: 8 mã nhật ký mới, trigger trên `system_logs`.
- **F00.04** `API_SPEC.md`: hai API ở 3.5, cấp 3 của `/seller/categories`, nghĩa mới của `LOW_RATING`, chiến dịch theo Q6.

**Xong khi:** tài liệu khớp thiết kế mục 3, không còn chỗ nào nói khác nhau.

### F01. Bật cờ và phép kiểm cờ

**Nhánh** `bugfix/enable-ledger-api-flags` · **PR** `fix(web): enable ledger api flags and check them in ci`

- **F01.01** Viết `scripts/check-api-flags.mjs`, chạy thử cho thấy thiếu đúng 4 cờ, `seller-search` nằm trong danh sách chờ.
- **F01.02** Thêm 4 cờ vào `web/.env.example`, `web/Dockerfile`, `deploy/.env.example`, `deploy/docker-compose.yml`; sửa ghi chú "53 cờ".
- **F01.03** Gắn script vào `npm run verify`; thêm test cho hàm so sánh. Bảo đảm CI chạy lại khi chỉ `deploy/` đổi.
- **F01.04** Sửa `docs/kiem-thu/kich-ban-so-cai.md` (thiếu `payment-refunds`) và `docs/huong-dan-chay-local.md`.
- **F01.05** Chạy web với backend thật, mở 4 màn: danh sách, bộ lọc, thao tác chính, trạng thái rỗng. Các màn này **chưa từng chạy với API thật**, nên phải so từng trường trả về với DTO và sửa chỗ lệch.
- **F01.06** `playwright.config.ts`: truyền `PUBLIC_REAL_API` rỗng cho web server để E2E luôn chạy trên dữ liệu giả, không phụ thuộc `web/.env`. Rồi chạy lại L09.02 của plan sổ cái.

`web/.env` là file riêng của bạn, plan này không tự sửa. Cần thêm tay: `bank-transactions,carrier-claims,settlements,payment-refunds`.

**Xong khi:** xóa thử một cờ khỏi file bất kỳ thì `npm run verify` đỏ; bốn màn hiện dữ liệu từ CSDL.

### F02. Luật voucher theo ngành

**Nhánh** `bugfix/voucher-category-rules` · **PR** `fix(promotion): reject dead category exclusions`

- **F02.01** `StackingEngineTest`: đủ 7 dòng của bảng 3.2.
- **F02.02** IT với cây 3 cấp thật: xem trước checkout và lọc sản phẩm theo voucher phải cho **cùng kết quả**, vì hai chỗ dùng hai câu SQL khác nhau.
- **F02.03** `VoucherInputValidator`: thêm luật Q1, dùng cây danh mục. Test cho cha, ông và ngành trùng.
- **F02.04** `VoucherReadModel.activeCategories`: ngành có cha đã ẩn thì không chọn mới được. Voucher cũ vẫn sửa được các trường khác.
- **F02.05** `SellerCatalogService.tree()` trả đủ 3 cấp. Kiểm các nơi đang dùng API này: form sản phẩm, trang ngành của shop, đề xuất ngành.
- **F02.06** Viết câu SQL chỉ đọc liệt kê voucher đang chạy bị lỗi 5, để vận hành sửa tay.

**Xong khi:** 7 dòng của bảng 3.2 xanh ở cả test đơn vị và IT.

### F03. Ô chọn ngành dạng cây

**Nhánh** `feature/voucher-category-picker` · **PR** `feat(web): add category tree picker to voucher forms`

- **F03.01** Hàm thuần ở `domain`: dựng cây, tìm không dấu, tick cha thì gộp con, danh sách được phép loại trừ. Có test.
- **F03.02** `CategoryTreePicker` ở `seller-promotions/ui`, nơi có `VoucherEditor` dùng chung cho cả hai màn.
- **F03.03** Form Admin dùng cây công khai đủ cấp thay cho `listRootCategories`.
- **F03.04** Form shop dùng cây từ F02.05; sửa cả dữ liệu giả.
- **F03.05** Loại trừ nhiều ngành. Test: mở voucher có 2 ngành loại trừ, lưu lại, vẫn còn đủ 2.
- **F03.06** Câu xác nhận phạm vi, trạng thái "Đã ẩn", giới hạn 20 ngành áp dụng và 50 ngành loại trừ.
- **F03.07** Dùng được bằng bàn phím và trình đọc màn hình; kiểm khổ 360 px và 9 theme; vi và en.

**Xong khi:** Admin tạo được voucher riêng cho Điện thoại, và sản phẩm nằm thẳng ở Điện tử không được giảm.

### F04. Nhật ký danh mục và khóa nhật ký

**Nhánh** `feature/category-audit-log` · **PR** `feat(catalog): audit category changes and lock system logs`

- **F04.01** Sửa 4 chỗ test ở mục 2.4 trước: `TRUNCATE` thay `DELETE`, chèn sẵn `user_agent` thay vì sửa, lọc theo mã đối tượng thay vì xóa. Chạy xanh khi **chưa** có trigger.
- **F04.02** Migration V46. IT: `UPDATE` và `DELETE` bị từ chối, `INSERT` vẫn chạy.
- **F04.03** `AuditAction` thêm 8 mã và nhóm của chúng; bỏ `@Setter` của `SystemLog`.
- **F04.04** `CategoryAdminService`: ghi nhật ký tạo, sửa, ẩn, hiện, xóa; `delete` nhận `ClientInfo`. Lưu mà không đổi gì thì không ghi.
- **F04.05** `CategoryAttributeService`, `CategoryProposalService`.
- **F04.06** `WithdrawalService` ghi `WITHDRAWAL_REQUESTED` (Q7).
- **F04.07** Web: nhãn vi và en cho 8 mã, bộ lọc, hộp chi tiết đọc được `changes`.
- **F04.08** IT: mỗi thao tác đúng một dòng; thao tác lỗi và bị hủy thì không để lại dòng nào.

**Xong khi:** Admin đổi tên một ngành thì trang Nhật ký hiện người sửa, giá trị cũ và mới; xóa thẳng bằng SQL bị CSDL từ chối.

**Trước khi chạy V46 trên máy chủ:** đọc các mã đang có trong `system_logs`. Có mã ngoài danh sách thì khai lại ràng buộc sẽ lỗi và backend không khởi động được.

### F05. Hoa hồng riêng của shop

**Nhánh** `feature/shop-commission-override` · **PR** `feat(vendor): manage negotiated shop commission`

- **F05.01** Gom khoảng cho phép vào một chỗ, dùng cho cả duyệt KYC và API mới (Q3).
- **F05.02** Hai API ở mục 3.5, bắt buộc có lý do. Khóa dòng shop khi sửa để hai người không ghi đè nhau.
- **F05.03** Nhật ký và thông báo cho shop.
- **F05.04** Khối "Shop có mức riêng" trên `/admin/commission`: tìm shop, đặt, bỏ mức riêng, xem mức ngành để so.
- **F05.05** IT: đơn mới lấy mức mới, đơn cũ giữ mức cũ, bỏ mức riêng thì về mức ngành, thiếu quyền trả 403.

**Xong khi:** đổi mức của một shop rồi đặt hai đơn trước và sau, tiền hoa hồng của mỗi đơn đúng theo mức lúc đặt.

### F06. "Cần chú ý" dùng nhãn AI

**Nhánh** `feature/seller-review-attention` · **PR** `feat(social): surface negative reviews to sellers`

- **F06.01** Đổi điều kiện `LOW_RATING` theo Q5 ở **cả hai** chỗ: danh sách và số đếm trên tab. Giữ nguyên tên enum.
- **F06.02** Ngưỡng 0,85 dùng chung một hằng số với hàng chờ kiểm duyệt của Admin.
- **F06.03** Web: đánh giá lọt vào vì AI có nhãn "AI nhận thấy tiêu cực"; sửa cả dữ liệu giả.
- **F06.04** IT: 5 sao tiêu cực 0,90 có mặt; 5 sao tiêu cực 0,60 không; chưa phân tích thì xét theo sao; số đếm khớp danh sách.

**Xong khi:** đánh giá 5 sao với nội dung chê hiện trong tab kèm lý do.

### F07. Ba API còn thiếu

**Nhánh** `feature/missing-public-apis` · **PR** `feat(api): add seller search, campaigns and verified brands`

- **F07.01** `GET /seller/search`: IT cho shop khác không thấy, dưới 2 ký tự, chưa `VERIFIED`, ký tự `%` và `_` trong ô tìm.
- **F07.02** `GET /public/brands/verified`, có cache; web đổi DTO theo spec; cờ `brands`.
- **F07.03** `GET /public/campaigns/{slug}` và `/slugs` theo Q6. Hết hạn trả `404 GNE-CMP-4041`; voucher hết lượt thì không hiện.
- **F07.04** Web: cờ `campaigns`; thống nhất DTO chiến dịch giữa web và spec, hiện hai bên đang khác nhau.
- **F07.05** Bật 3 cờ ở 4 file, xóa `seller-search` khỏi danh sách chờ.

**Xong khi:** không còn màn nào dùng dữ liệu giả khi bật đủ cờ; danh sách chờ rỗng.

### F08. Nghiệm thu

**Nhánh** `feature/audit-fixes-acceptance` · **PR** `test: cover audit fixes end to end`

- **F08.01** `./mvnw clean verify`, `npm run verify`, Playwright.
- **F08.02** Viết `docs/kiem-thu/kich-ban-ra-soat.md`: mỗi lỗi ở mục 1 một kịch bản bấm tay.
- **F08.03** Bạn bấm tay các phần đã có code nhưng chưa chạy thật: hoàn tiền UC-SUP-01 đến 04, rút tiền UC-ADM-04, 05, và 14 ca của sổ cái.
- **F08.04** Cập nhật `CLAUDE.md` (migration tiếp theo), `CHECKLIST_TIEN_DO_UC.md`, `Usecase.md`, file Excel theo dõi.

**Xong khi:** mọi lệnh ở F08.01 xanh và bạn đã xác nhận kịch bản F08.02.

## 7. Rủi ro

| Rủi ro | Cách giảm |
|---|---|
| Bật cờ xong màn hình lỗi vì DTO lệch | F01.05 kiểm từng màn trước khi merge |
| Trigger làm đỏ nhiều IT cùng lúc | F04.01 sửa test trước, thêm trigger sau |
| `TRUNCATE` khóa cả bảng, nghẽn với luồng ghi nhật ký ngầm trong test | Chờ luồng ngầm xong rồi mới dọn; nếu vẫn nghẽn thì bỏ dọn, lọc theo mã đối tượng |
| Voucher cũ vi phạm luật Q1 không sửa được trường khác | Chỉ kiểm luật mới khi danh sách ngành thay đổi; F02.06 liệt kê để xử lý |
| Tab "Cần chú ý" nhiều báo nhầm | Ngưỡng 0,85 và nhãn ghi rõ nguồn AI |
