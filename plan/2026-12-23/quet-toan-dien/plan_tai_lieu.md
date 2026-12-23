# PLAN CẬP NHẬT TÀI LIỆU

| | |
|---|---|
| **Ngày lập** | 2026-12-23 |
| **Nguồn chuẩn** | Code trên `develop`; riêng luật tiền thì [policy](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) là chuẩn và code phải theo |
| **Theo dõi** | [progress_tai_lieu.md](./progress_tai_lieu.md) |
| **Mục lục bộ plan** | [README.md](./README.md) |
| **Phạm vi** | Toàn bộ `docs/`, `README.md`, `CLAUDE.md`, `CHANGELOG.md`, chú thích trong các file `.env.example`, phép kiểm lệch tài liệu |
| **Ngoài phạm vi** | Viết lại văn phong, đổi cấu trúc bộ tài liệu, sửa nội dung lịch sử trong các plan cũ |
| **Tổng** | 46 task, 10 giai đoạn, 10 PR |
| **Trạng thái** | Đã chốt mục 4 theo đề xuất (2026-12-23), chưa làm |

## 1. Tóm tắt

Các số dưới đây lấy bằng script so `docs/` với code ngày 2026-12-23.

| # | Chỗ lệch | Chi tiết | Giai đoạn |
|---|---|---|---|
| 1 | API có trong code, thiếu trong API_SPEC | `GET /admin/disputes/{id}`, `POST /admin/ledger-reconciliation`, `POST /auth/oauth/{provider}/signup` | T02 |
| 2 | API có trong API_SPEC, không có trong code | `GET /public/categories/{id}/attribute-filters` (web đọc từ `summary.facets`), `GET /public/health` (thật ra là `/actuator/health`), hai API đổi email (N02 sẽ làm) | T02 |
| 3 | Chỉ mục CSDL | Migration có 94, trong đó 63 không được nhắc trong ENTITY | T03 |
| 4 | Cột | `orders.shipping_carrier` không có trong ENTITY | T03 |
| 5 | Số bảng | Thật là **74**. Tài liệu ghi 60, 62, 64, 65, 69 hoặc 71 tùy chỗ | T03, T05 |
| 6 | Số enum | Tài liệu ghi 63; trong code có 79 enum ở các gói `domain`. Phải tách enum lưu CSDL với enum chỉ dùng trong code rồi mới ghi số | T03 |
| 7 | Mã lỗi | API_SPEC đủ 137 mã. Web thiếu 7: `GNE-AUTH-4095`, `4096`, `4097`, `4224`, `GNE-SYS-4040`, `4050`, `5000` | T02 |
| 8 | Mục lục kiểm thử | Có 19 kịch bản, `README.md` mới nhắc 4 | T07 |
| 9 | `kyc-viec-chua-lam.md` | Ghi "chờ module notification, payment, order" cho nhiều cổng, trong khi các module đó đã xong | T07 |
| 10 | `CLAUDE.md` | Ghi web chạy dữ liệu giả, `server-python` còn là khung, 71 bảng, sai đường dẫn thư mục, squash merge | T07 |
| 11 | `web-backend-handoff.md` | Viết cho giai đoạn chưa có backend, dễ làm người mới hiểu nhầm | T07 |
| 12 | `deploy/.env.example` | Chú thích "4 API chưa làm" đã cũ; thiếu `GHN_MODE`, `GHTK_MODE`, `GHN_PICKUP_MODE`; tên mô hình Gemini khác `.env.example` | T07 |
| 13 | `CHANGELOG.md` | Trống | T08 |
| 14 | Không có phép kiểm nào | Đổi code mà quên tài liệu thì CI vẫn xanh | T01 |

**Đã soát và đúng:** mọi bảng đều có trong ENTITY; không có liên kết nội bộ nào hỏng.

| Giai đoạn | Nội dung | Làm khi nào |
|---|---|---|
| T00 | Quy ước cập nhật tài liệu | Đợt 1 |
| T01 | Phép kiểm lệch chạy trong CI | Đợt 1 |
| T02 | API_SPEC và mã lỗi | Đợt 6 |
| T03 | ENTITY, giải nghĩa, sơ đồ lớp | Đợt 6 |
| T04 | Use case, checklist, Excel, sơ đồ | Đợt 6 |
| T05 | Document_Vi, SRS, HLD, LLD, BRD, PRD | Đợt 6 |
| T06 | Thư mục `kien-thuc` | Đợt 6 |
| T07 | Tài liệu vận hành, `CLAUDE.md`, README | Đợt 6 |
| T08 | ADR, nhật ký thay đổi, API mẫu | Đợt 6 |
| T09 | Kiểm lần cuối | Đợt 8, sau khi chạy thật |

## 2. Vì sao bị lệch

- Cùng một con số, như số bảng, chép ở hơn 15 file. Thêm bảng thì chỉ một hai file được sửa.
- PR đổi code không bị hỏi tới tài liệu.
- Các file "hiện trạng" viết theo thời điểm rồi không ai quay lại.

## 3. Cách giữ cho không lệch lại

### 3.1 Mỗi thông tin có một nơi gốc

| Thông tin | Nơi gốc | Nơi khác |
|---|---|---|
| Luật tiền | Policy | Tóm tắt một câu và dẫn liên kết |
| Đường dẫn, dữ liệu gửi và nhận, mã lỗi | API_SPEC | Dẫn liên kết |
| Bảng, cột, chỉ mục, enum | ENTITY | Dẫn liên kết |
| Số bảng, enum, use case, migration mới nhất | Khối số liệu đầu `docs/Document/README.md` do script sinh | Không ghi số; báo cáo phải có số thì ghi kèm ngày |
| Trạng thái use case | `CHECKLIST_TIEN_DO_UC.md` | Excel và `Usecase.md` khớp theo |
| Biến môi trường | `cau-hinh-moi-truong.md` | README chỉ ghi biến tối thiểu |

### 3.2 Đổi gì thì sửa file nào

| Thay đổi trong code | Tài liệu phải sửa cùng PR |
|---|---|
| Thêm hoặc đổi API | API_SPEC, file mẫu trong `docs/api-tests` |
| Migration | ENTITY, GIAI_NGHIA_ENTITY; sơ đồ lớp nếu thêm bảng |
| Mã lỗi | API_SPEC 15, LLD 12, Document_Vi 3.7, `error-codes.ts` |
| Luật tiền | Policy trước, rồi `PolicyScenariosIT` |
| Khóa Redis, nơi lưu tệp | LUU_TRU_DU_LIEU, `redis-local.md` |
| Tác vụ nền, máy trạng thái | LLD mục 6 và 10 |
| Biến môi trường | `cau-hinh-moi-truong.md`, hai file `.env.example` |
| Màn hình mới | API_SPEC 14, kịch bản kiểm thử |
| Quyết định kỹ thuật | ADR mới; không sửa ADR cũ, chỉ ghi "thay bằng" |

Bảng này đưa vào mẫu PR dưới dạng danh sách tick.

### 3.3 Phép kiểm `scripts/check-docs.mjs`

| Kiểm | Báo đỏ khi |
|---|---|
| Đường dẫn API | Code có mà API_SPEC không có, hoặc ngược lại |
| Bảng, cột, chỉ mục | Migration có mà ENTITY không có |
| Mã lỗi | Backend, API_SPEC và web không khớp nhau |
| Enum lưu CSDL | Giá trị trong code khác danh sách ở ENTITY |
| Liên kết | Trỏ tới file không tồn tại |
| Khối số liệu | Khác kết quả script tính lại |
| Kịch bản kiểm thử | File không có trong mục lục |
| Checklist | Tổng số khác số dòng, hoặc trạng thái không khớp 5 ô |

Danh sách ngoại lệ nằm ở `scripts/docs-check-allow.json`, mỗi dòng phải có lý do và nơi xử lý. Tên API cũ trong bảng so sánh, API của GHN là ngoại lệ hợp lệ. Lúc đầu các chỗ lệch đang có được đưa vào danh sách này; các giai đoạn sau gỡ dần tới khi chỉ còn ngoại lệ thật.

## 4. Quyết định đã chốt

| # | Câu hỏi | Chốt | Đã cân nhắc |
|---|---|---|---|
| QT1 | Sửa số bảng ở mọi nơi hay bỏ số? | Bỏ ở tài liệu mô tả; giữ ở báo cáo và ghi kèm ngày | Sửa hết từng chỗ: lần thêm bảng sau lại lệch |
| QT2 | Phép kiểm có chặn PR? | Có, sau khi đưa chỗ lệch cũ vào ngoại lệ | Chỉ cảnh báo: sẽ bị bỏ qua |
| QT3 | `web-backend-handoff.md` | Giữ làm lịch sử, thêm dòng đầu nói đã hoàn thành và trỏ sang tài liệu đang dùng | Xóa: mất dấu vết nhiều nơi đang dẫn tới |
| QT4 | Số liệu trong các bản lịch sử phiên bản | Không sửa | Sửa: làm sai lịch sử |
| QT5 | Quy ước squash merge | Sửa tài liệu theo thực tế là merge commit | Đổi cách merge: không cần thiết |

## 5. Công việc

### T00. Quy ước cập nhật tài liệu

**Nhánh** `docs/documentation-rules` · **PR** `docs(common): define single sources and update rules`

- **T00.01** Tạo `docs/Document/README.md`: mục lục bộ tài liệu, bảng 3.1 và 3.2.
- **T00.02** Thêm danh sách tick vào `.github/pull_request_template.md`.
- **T00.03** Thêm quy tắc vào `CLAUDE.md` mục 4.

**Xong khi:** người mới biết đổi thứ gì phải sửa file nào.

### T01. Phép kiểm lệch chạy trong CI

**Nhánh** `ci/docs-drift-check` · **PR** `ci(common): fail when docs drift from code`

- **T01.01** Viết `check-docs.mjs` theo bảng 3.3, thông báo nêu rõ file, dòng và cách sửa.
- **T01.02** Test cho từng phép kiểm bằng dữ liệu nhỏ, gồm ca phải báo đỏ.
- **T01.03** Tạo danh sách ngoại lệ từ hiện trạng.
- **T01.04** Thêm bước vào `ci.yml`, chạy khi đổi `docs/`, controller, migration, mã lỗi hoặc `CLAUDE.md`; chạy dưới 10 giây.
- **T01.05** Sinh khối số liệu ở `docs/Document/README.md`.

**Xong khi:** thêm một API mà quên API_SPEC thì CI đỏ.

### T02. API_SPEC và mã lỗi

**Nhánh** `docs/api-spec-sync` · **PR** `docs(api): sync api spec with controllers`

- **T02.01** Thêm 3 API ở dòng 1 của mục 1.
- **T02.02** Gạch `attribute-filters`, sửa `health`, bỏ các ghi chú "Chưa hiện thực" đã cũ.
- **T02.03** So từng nhóm API: tham số, quyền, trường trả về với DTO thật. Ưu tiên sổ cái (2650), đòi hãng (2990), tất toán (3015).
- **T02.04** Mục 14 màn hình gọi API nào: đối chiếu với code web.
- **T02.05** Thêm 7 mã lỗi còn thiếu vào web, vi và en.
- **T02.06** Xuất OpenAPI vào `docs/openapi`, hiện đang trống; ghi lệnh xuất lại.

**Xong khi:** phần API của danh sách ngoại lệ chỉ còn tên cũ và API của bên ngoài.

### T03. ENTITY, giải nghĩa, sơ đồ lớp

**Nhánh** `docs/entity-sync` · **PR** `docs(db): sync entity reference with migrations`

- **T03.01** Thêm `orders.shipping_carrier`; rà các cột từ V14 tới migration mới nhất.
- **T03.02** Mục 13.1: bổ sung chỉ mục còn thiếu và chỉ mục của V47, mỗi dòng ghi use case dùng tới.
- **T03.03** Đếm lại enum lưu CSDL, thêm enum thiếu ở Phụ lục.
- **T03.04** GIAI_NGHIA_ENTITY: đủ 74 bảng.
- **T03.05** Sơ đồ lớp `java-code` và XMI: thêm các bảng từ V38 trở đi. Nếu chưa vẽ lại được XMI thì ghi rõ phiên bản của nó.

**Xong khi:** phép kiểm bảng, cột, chỉ mục, enum xanh mà không cần ngoại lệ.

### T04. Use case, checklist, Excel, sơ đồ

**Nhánh** `docs/use-case-status-sync` · **PR** `docs(common): sync use case status across documents`

- **T04.01** So câu Hiện trạng của 87 use case trong `Usecase.md` với code và checklist.
- **T04.02** Checklist mục 1: số bảng, migration, câu "chạy mock"; mục 3 bỏ việc đã xong.
- **T04.03** Đồng bộ cột Hiện trạng trong Excel và soát lại công thức đếm.
- **T04.04** Sơ đồ PlantUML: đủ 87 use case, đúng tác nhân.
- **T04.05** BAO_CAO_PHAM_VI_MVP, BAO_CAO_DOI_CHIEU_GIAO_DIEN, BAO_CAO_UC_DOC_LAP: thêm dòng ngày của số liệu.

**Xong khi:** một use case có cùng trạng thái ở cả ba nơi.

### T05. Document_Vi, SRS, HLD, LLD, BRD, PRD

**Nhánh** `docs/core-documents-sync` · **PR** `docs(common): sync srs, hld and lld with the implementation`

- **T05.01** Bỏ hoặc cập nhật số bảng theo QT1.
- **T05.02** HLD: sơ đồ phụ thuộc module theo code, đường đi của địa chỉ khách, danh sách dịch vụ thật và giả lập.
- **T05.03** LLD: máy trạng thái đơn, trả hàng, khoản đòi hãng; danh sách tác vụ nền so với `@Scheduled`; mã lỗi.
- **T05.04** SRS, BRD, PRD: yêu cầu đã đổi do policy 2.3 và bộ plan này.
- **T05.05** Tăng phiên bản, ghi lịch sử từng file.

**Xong khi:** không câu nào mô tả cách làm mà code không còn theo.

### T06. Thư mục `kien-thuc`

**Nhánh** `docs/knowledge-base-sync` · **PR** `docs(common): refresh tech stack and storage guides`

- **T06.01** TECH_STACK: cây thư mục, migration, quy ước giao diện mới (lớp nổi, ô ngày, phân trang), cách merge.
- **T06.02** LUU_TRU_DU_LIEU: so khóa Redis, thời gian sống, tên bucket với code.
- **T06.03** Policy: đối chiếu từng tham số với cấu hình và `PolicyScenariosIT`; thêm câu đánh giá đơn COD không ảnh hưởng tiền.
- **T06.04** `implement.md`, `Kien_Thuc_Can_Nam.md`: sửa số liệu và câu trả lời bảo vệ đã cũ.
- **T06.05** Ba báo cáo kinh doanh, chi phí, pháp lý: ghi ngày của số liệu; chỉ sửa khi trái với policy.

**Xong khi:** mọi tham số trong policy khớp giá trị mặc định trong cấu hình.

### T07. Tài liệu vận hành, `CLAUDE.md`, README

**Nhánh** `docs/operations-sync` · **PR** `docs(deploy): refresh setup guides and project context`

- **T07.01** `CLAUDE.md`: viết lại mục 1 và 2 cho gọn, chuyển lịch sử plan cũ sang bảng liên kết; gỡ các bẫy đã hết đúng ở mục 9.
- **T07.02** `README.md`: chạy với backend thật là cách chính, dữ liệu giả là cách phụ.
- **T07.03** `huong-dan-chay-local.md`, `cau-hinh-moi-truong.md`, `redis-local.md`: làm theo từng bước trên máy sạch, sửa chỗ không chạy được.
- **T07.04** Hai file `.env.example`: chú thích, công tắc GHN và GHTK, tên mô hình Gemini. Không đụng `.env` thật.
- **T07.05** `kiem-thu/README.md`: đủ mọi kịch bản kèm use case và kết quả gần nhất.
- **T07.06** `kyc-viec-chua-lam.md`: kiểm từng cổng, đánh dấu cái đã cài; `web-backend-handoff.md` theo QT3.

**Xong khi:** một người chưa biết dự án làm theo README là chạy được hệ thống.

### T08. ADR, nhật ký thay đổi, API mẫu

**Nhánh** `docs/adr-and-changelog` · **PR** `docs(common): add decision records and changelog`

- **T08.01** ADR 0013: web gửi tiếp địa chỉ khách, backend quyết định tin hay không. ADR 0012 làm ở U00.
- **T08.02** Ghi `CHANGELOG.md` từ lịch sử các plan.
- **T08.03** `docs/api-tests`: thêm ngân hàng, đòi hãng, tất toán, hoa hồng shop, tìm nhanh; chạy lại từng file.

**Xong khi:** mọi nhóm API có ít nhất một file mẫu chạy được.

### T09. Kiểm lần cuối

**Nhánh** `docs/final-docs-check` · **PR** `docs(release): close documentation gaps after acceptance`

- **T09.01** Danh sách ngoại lệ chỉ còn các dòng có lý do lâu dài.
- **T09.02** Đọc chéo: chọn 10 use case, đi từ `Usecase.md` tới API_SPEC, ENTITY, màn hình và kịch bản.
- **T09.03** Cập nhật trạng thái theo kết quả chạy thật; đóng 4 file tiến độ.

**Xong khi:** phép kiểm xanh và 10 use case đọc xuyên suốt không gặp mâu thuẫn.

## 6. Rủi ro

| Rủi ro | Cách giảm |
|---|---|
| Sửa tài liệu cho khớp một đoạn code đang sai | Khi lệch, xét policy và use case trước. Code sai thì mở lỗi, không sửa tài liệu theo |
| PR tài liệu quá lớn, không ai đọc | Chia theo giai đoạn, mỗi PR một nhóm file |
| Phép kiểm báo sai làm phiền | Có danh sách ngoại lệ kèm lý do và test cho chính phép kiểm |
| File Excel hỏng công thức | Lưu bản sao trước khi sửa, mở lại và so số tổng |
