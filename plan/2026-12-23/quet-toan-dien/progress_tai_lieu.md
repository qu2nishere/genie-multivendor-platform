# PROGRESS CẬP NHẬT TÀI LIỆU

| | |
|---|---|
| **Plan** | [plan_tai_lieu.md](./plan_tai_lieu.md) |
| **Cập nhật gần nhất** | 2026-12-24: T09: đọc chéo 10 use case, sửa 3 chỗ lệch và bảng thời hạn gọi dịch vụ; cập nhật trạng thái theo kết quả chạy thật |
| **Trạng thái** | 46 / 46 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; làm dở ghi `[~]`; bỏ qua thì ghi `[-]` kèm lý do ở Ghi chú. Sau mỗi buổi cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và Nhật ký.

## Tổng quan

| Giai đoạn | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---:|---:|---|---|---|
| T00 Quy ước cập nhật tài liệu | 3 | 3 | | `docs/documentation-rules` | Xong |
| T01 Phép kiểm lệch chạy trong CI | 5 | 5 | | `ci/docs-drift-check` | Xong |
| T02 API_SPEC và mã lỗi | 6 | 6 | | `docs/api-spec-sync` | Xong |
| T03 ENTITY, giải nghĩa, sơ đồ lớp | 5 | 5 | | `docs/entity-sync` | Xong |
| T04 Use case, checklist, Excel, sơ đồ | 5 | 5 | | `docs/use-case-status-sync` | Xong |
| T05 Document_Vi, SRS, HLD, LLD, BRD, PRD | 5 | 5 | | `docs/core-documents-sync` | Xong |
| T06 Thư mục `kien-thuc` | 5 | 5 | | `docs/knowledge-base-sync` | Xong |
| T07 Tài liệu vận hành, `CLAUDE.md`, README | 6 | 6 | | `docs/operations-sync` | Xong |
| T08 ADR, nhật ký thay đổi, API mẫu | 3 | 3 | | `docs/adr-and-changelog` | Xong |
| T09 Kiểm lần cuối | 3 | 3 | | `docs/final-docs-check` | Xong |
| **Tổng** | **46** | **46** | | | |

## Quyết định

| # | Câu hỏi | Kết quả chốt | Ngày |
|---|---|---|---|
| QT1 | Sửa số bảng ở mọi nơi hay bỏ số? | Theo đề xuất: Bỏ ở tài liệu mô tả; giữ ở báo cáo và ghi kèm ngày | 2026-12-23 |
| QT2 | Phép kiểm có chặn PR? | Theo đề xuất: Có, sau khi đưa chỗ lệch cũ vào ngoại lệ | 2026-12-23 |
| QT3 | `web-backend-handoff.md` | Theo đề xuất: Giữ làm lịch sử, thêm dòng đầu nói đã hoàn thành và trỏ sang tài liệu đang dùng | 2026-12-23 |
| QT4 | Số liệu trong các bản lịch sử phiên bản | Theo đề xuất: Không sửa | 2026-12-23 |
| QT5 | Quy ước squash merge | Theo đề xuất: Sửa tài liệu theo thực tế là merge commit | 2026-12-23 |

## Công việc

### T00. Quy ước cập nhật tài liệu

- [x] T00.01 Tạo `docs/Document/README.md`: mục lục bộ tài liệu, bảng 3.1 và 3.2.
- [x] T00.02 Thêm danh sách tick vào `.github/pull_request_template.md`.
- [x] T00.03 Thêm quy tắc vào `CLAUDE.md` mục 4.

### T01. Phép kiểm lệch chạy trong CI

- [x] T01.01 Viết `check-docs.mjs` theo bảng 3.3, thông báo nêu rõ file, dòng và cách sửa.
- [x] T01.02 Test cho từng phép kiểm bằng dữ liệu nhỏ, gồm ca phải báo đỏ.
- [x] T01.03 Tạo danh sách ngoại lệ từ hiện trạng.
- [x] T01.04 Thêm bước vào `ci.yml`, chạy khi đổi `docs/`, controller, migration, mã lỗi hoặc `CLAUDE.md`; chạy dưới 10 giây.
- [x] T01.05 Sinh khối số liệu ở `docs/Document/README.md`.

### T02. API_SPEC và mã lỗi

- [x] T02.01 Thêm 3 API ở dòng 1 của mục 1.
- [x] T02.02 Gạch `attribute-filters`, sửa `health`, bỏ các ghi chú "Chưa hiện thực" đã cũ.
- [x] T02.03 So từng nhóm API: tham số, quyền, trường trả về với DTO thật. Ưu tiên sổ cái (2650), đòi hãng (2990), tất toán (3015).
- [x] T02.04 Mục 14 màn hình gọi API nào: đối chiếu với code web.
- [x] T02.05 Thêm 7 mã lỗi còn thiếu vào web, vi và en.
- [x] T02.06 Xuất OpenAPI vào `docs/openapi`, hiện đang trống; ghi lệnh xuất lại.

### T03. ENTITY, giải nghĩa, sơ đồ lớp

- [x] T03.01 Thêm `orders.shipping_carrier`; rà các cột từ V14 tới migration mới nhất.
- [x] T03.02 Mục 13.1: bổ sung chỉ mục còn thiếu và chỉ mục của V47, mỗi dòng ghi use case dùng tới.
- [x] T03.03 Đếm lại enum lưu CSDL, thêm enum thiếu ở Phụ lục.
- [x] T03.04 GIAI_NGHIA_ENTITY: đủ 74 bảng.
- [x] T03.05 Sơ đồ lớp `java-code` và XMI: thêm các bảng từ V38 trở đi. Nếu chưa vẽ lại được XMI thì ghi rõ phiên bản của nó.

### T04. Use case, checklist, Excel, sơ đồ

- [x] T04.01 So câu Hiện trạng của 87 use case trong `Usecase.md` với code và checklist.
- [x] T04.02 Checklist mục 1: số bảng, migration, câu "chạy mock"; mục 3 bỏ việc đã xong.
- [x] T04.03 Đồng bộ cột Hiện trạng trong Excel và soát lại công thức đếm.
- [x] T04.04 Sơ đồ PlantUML: đủ 87 use case, đúng tác nhân.
- [x] T04.05 BAO_CAO_PHAM_VI_MVP, BAO_CAO_DOI_CHIEU_GIAO_DIEN, BAO_CAO_UC_DOC_LAP: thêm dòng ngày của số liệu.

### T05. Document_Vi, SRS, HLD, LLD, BRD, PRD

- [x] T05.01 Bỏ hoặc cập nhật số bảng theo QT1.
- [x] T05.02 HLD: sơ đồ phụ thuộc module theo code, đường đi của địa chỉ khách, danh sách dịch vụ thật và giả lập.
- [x] T05.03 LLD: máy trạng thái đơn, trả hàng, khoản đòi hãng; danh sách tác vụ nền so với `@Scheduled`; mã lỗi.
- [x] T05.04 SRS, BRD, PRD: yêu cầu đã đổi do policy 2.3 và bộ plan này.
- [x] T05.05 Tăng phiên bản, ghi lịch sử từng file.

### T06. Thư mục `kien-thuc`

- [x] T06.01 TECH_STACK: cây thư mục, migration, quy ước giao diện mới (lớp nổi, ô ngày, phân trang), cách merge.
- [x] T06.02 LUU_TRU_DU_LIEU: so khóa Redis, thời gian sống, tên bucket với code.
- [x] T06.03 Policy: đối chiếu từng tham số với cấu hình và `PolicyScenariosIT`; thêm câu đánh giá đơn COD không ảnh hưởng tiền.
- [x] T06.04 `implement.md`, `Kien_Thuc_Can_Nam.md`: sửa số liệu và câu trả lời bảo vệ đã cũ.
- [x] T06.05 Ba báo cáo kinh doanh, chi phí, pháp lý: ghi ngày của số liệu; chỉ sửa khi trái với policy.

### T07. Tài liệu vận hành, `CLAUDE.md`, README

- [x] T07.01 `CLAUDE.md`: viết lại mục 1 và 2 cho gọn, chuyển lịch sử plan cũ sang bảng liên kết; gỡ các bẫy đã hết đúng ở mục 9.
- [x] T07.02 `README.md`: chạy với backend thật là cách chính, dữ liệu giả là cách phụ.
- [x] T07.03 `huong-dan-chay-local.md`, `cau-hinh-moi-truong.md`, `redis-local.md`: làm theo từng bước trên máy sạch, sửa chỗ không chạy được.
- [x] T07.04 Hai file `.env.example`: chú thích, công tắc GHN và GHTK, tên mô hình Gemini. Không đụng `.env` thật.
- [x] T07.05 `kiem-thu/README.md`: đủ mọi kịch bản kèm use case và kết quả gần nhất.
- [x] T07.06 `kyc-viec-chua-lam.md`: kiểm từng cổng, đánh dấu cái đã cài; `web-backend-handoff.md` theo QT3.

### T08. ADR, nhật ký thay đổi, API mẫu

- [x] T08.01 ADR 0013: web gửi tiếp địa chỉ khách, backend quyết định tin hay không. ADR 0012 làm ở U00.
- [x] T08.02 Ghi `CHANGELOG.md` từ lịch sử các plan.
- [x] T08.03 `docs/api-tests`: thêm ngân hàng, đòi hãng, tất toán, hoa hồng shop, tìm nhanh; chạy lại từng file.

### T09. Kiểm lần cuối

- [x] T09.01 Danh sách ngoại lệ chỉ còn các dòng có lý do lâu dài.
- [x] T09.02 Đọc chéo: chọn 10 use case, đi từ `Usecase.md` tới API_SPEC, ENTITY, màn hình và kịch bản.
- [x] T09.03 Cập nhật trạng thái theo kết quả chạy thật; đóng 4 file tiến độ.

## Ghi chú

- T01 tìm thêm ngoài mục 1 của plan: 7 cột nữa thiếu ở ENTITY, 4 enum lưu CSDL thiếu ở Phụ lục A, 3 mã lỗi thiếu ở API_SPEC mục 15. Số enum lưu CSDL đếm được là 71.
- T02.03 so tự động từng trường của DTO với từng mục
- T02.06 xuất bằng scripts/export-openapi.mjs, bỏ API chỉ có ở máy dev
- XMI dừng ở V45, thiếu 4 lớp; đã ghi rõ trong ENTITY C.4, muốn mới thì nhập lại java-code vào EA.
- Phát hiện hai chỗ thiếu so với đặc tả, chưa làm: thông báo khi sàn khóa sản phẩm (UC-CAT-11), khi duyệt / từ chối đề xuất danh mục (UC-CAT-17).
- Phát hiện và đã sửa ở nhánh bugfix/deletion-with-wallet-balance: shop còn tiền vẫn xóa được tài khoản (UC-AUTH-10).
- Bảng mã lỗi và bảng CSDL trong LLD, Document_Vi giữ lại để đọc rời; CI chặn khi hai bảng này lệch code
- Đối chiếu policy với code: mọi tham số khớp, không phải sửa code. LUU_TRU từng ghi phí ship giữ 30 phút, code là 10 phút: sửa tài liệu theo code vì policy không quy định
- T07: khi làm theo hướng dẫn trên bản clone sạch phát hiện backend đọc cả ghi chú cuối dòng của .env vào giá trị; đã sửa ở DotEnvEnvironmentPostProcessor kèm test
- T08.03: 45 trong 317 API chưa có dòng mẫu riêng, nhưng nhóm nào cũng có ít nhất một file chạy được
- T08.03: file cần id đơn đã giao, ảnh đã tải lên (refunds, reviews, shipping, buyer-orders, payments) chỉ chạy tự động được phần không cần nhập tay; mọi yêu cầu đã đối chiếu với openapi.json, luồng đầy đủ chạy ở K05 đến K07
- T08.03: khi viết mẫu phát hiện openapi.json lẫn thân yêu cầu giữa các API trùng tên lớp lồng và ghi camelCase; sửa ở OpenApiConfig, có test chặn
- T08.03: 6 file mẫu cũ ghi cứng ngày nên trả 422; đổi sang ngày tính lúc chạy
- T09.01: danh sách ngoại lệ trống.
- T09.02 đọc: UC-AUTH-08, UC-CAT-12, UC-CAT-17, UC-ORD-12, UC-PAY-03, UC-LOG-03, UC-SUP-04, UC-VND-20, UC-PRO-06, UC-ADM-07. Lệch: đường dẫn webhook của hãng, thời hạn và số lần gọi Gemini, điều kiện chọn đơn tự hoàn tất.

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-23 | Lập plan từ kết quả quét toàn diện, chưa sửa code | |
| 2026-12-24 | xong T00 (mục lục, nơi gốc, bảng đổi gì sửa file nào) | |
| 2026-12-24 | xong T01 (check-docs.mjs chạy trong CI, 104 ngoại lệ ban đầu) | |
| 2026-12-24 | Xong T02: API_SPEC 1.23 khớp controller, 3 mã lỗi web, OpenAPI 267 đường dẫn | |
| 2026-12-24 | T03: ENTITY, giải nghĩa và java-code khớp migration tới V48 | |
| 2026-12-24 | T04: 87 use case khớp ở checklist, Usecase.md, Excel; thêm scripts/sync-usecase-status.py | |
| 2026-12-24 | T05: SRS 1.3, BRD 1.3, PRD 1.3, HLD 1.3, LLD 1.5, Document_Vi 1.6 khớp mã nguồn; check-docs đối chiếu thêm bảng, mã lỗi, tác vụ nền trong LLD và Document_Vi | |
| 2026-12-24 | T06: TECH_STACK 1.6, LUU_TRU 2.3 (mọi khóa Redis, thời hạn, bucket đối chiếu với code), policy 2.5 thêm bảng tham số 14.1; implement, Kiến thức cần nắm bỏ số cũ và thêm câu hỏi bảo vệ | |
| 2026-12-24 | Xong T07: CLAUDE.md, README, hướng dẫn chạy, .env mẫu, mục lục kịch bản; đã chạy thử theo README trên bản clone sạch | |
| 2026-12-24 | Xong T08: ADR 0013, CHANGELOG, mẫu cho 27 nhóm API còn thiếu; chạy cả 32 file với backend thật | |
| 2026-12-24 | T09: đọc chéo 10 use case, sửa 3 chỗ lệch và bảng thời hạn gọi dịch vụ; cập nhật trạng thái theo kết quả chạy thật | |
