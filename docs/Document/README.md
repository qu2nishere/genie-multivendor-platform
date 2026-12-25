# Bộ tài liệu Genie

Khối số liệu dưới đây do script sinh, không sửa tay. Các tài liệu khác không chép lại những con số này.

<!-- so-lieu:dau -->
| Số liệu | Giá trị | Chi tiết ở |
|---|---:|---|
| Use case | 87 | [CHECKLIST_TIEN_DO_UC.md](CHECKLIST_TIEN_DO_UC.md) |
| Bảng CSDL | 74 | [ENTITY.md](diagrams/ClassDiagram/ENTITY.md) |
| Enum lưu xuống CSDL | 71 | [ENTITY.md](diagrams/ClassDiagram/ENTITY.md) Phụ lục A |
| Chỉ mục tạo riêng | 131 | [ENTITY.md](diagrams/ClassDiagram/ENTITY.md) mục 13.1 |
| Migration mới nhất | V49 | `server-spring/src/main/resources/db/migration` |
| API | 317 | [API_SPEC.md](document/API_SPEC.md) |
| Mã lỗi | 136 | [API_SPEC.md](document/API_SPEC.md) mục 15 |
<!-- so-lieu:cuoi -->

## Đọc gì ở đâu

| Cần biết | Đọc |
|---|---|
| Luật tiền: voucher, hoa hồng, ký quỹ, hoàn tiền, sổ cái | [Policy_Voucher_Commission_Escrow_Refund.md](kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md), [Policy_Thanh_Toan_Toi_Thieu.md](kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md) |
| API, mã lỗi, màn hình gọi API nào | [API_SPEC.md](document/API_SPEC.md) |
| Bảng, cột, chỉ mục, enum | [ENTITY.md](diagrams/ClassDiagram/ENTITY.md); giải nghĩa dễ hiểu ở [GIAI_NGHIA_ENTITY.md](diagrams/ClassDiagram/GIAI_NGHIA_ENTITY.md) |
| Nghiệp vụ từng use case | [Usecase.md](diagrams/UseCaseDiagram/Usecase.md) |
| Use case nào xong, còn thiếu gì | [CHECKLIST_TIEN_DO_UC.md](CHECKLIST_TIEN_DO_UC.md) |
| Yêu cầu, thiết kế tổng thể, thiết kế chi tiết | [SRS.md](document/SRS.md), [HLD.md](document/HLD.md), [LLD.md](document/LLD.md); bản gộp [Document_Vi.md](document/Document_Vi.md) |
| Công nghệ và quy ước code | [TECH_STACK_VA_QUY_UOC.md](kien-thuc/TECH_STACK_VA_QUY_UOC.md) |
| Redis, PostgreSQL, kho tệp lưu gì | [LUU_TRU_DU_LIEU.md](kien-thuc/LUU_TRU_DU_LIEU.md) |
| Vì sao chọn cách làm này | [adr/](../adr/README.md) |
| Chạy trên máy, biến môi trường | [huong-dan-chay-local.md](../huong-dan-chay-local.md), [cau-hinh-moi-truong.md](../cau-hinh-moi-truong.md) |
| Chữ trên giao diện: từ nên dùng, từ tránh | [tu-dien-giao-dien.md](../tu-dien-giao-dien.md) |
| Kịch bản kiểm thử | [kiem-thu/](../kiem-thu/README.md) |

## Mỗi thông tin có một nơi gốc

| Thông tin | Nơi gốc | Nơi khác chỉ được |
|---|---|---|
| Luật tiền | Policy | Tóm tắt một câu và dẫn liên kết |
| Đường dẫn, dữ liệu gửi và nhận, mã lỗi | API_SPEC | Dẫn liên kết |
| Bảng, cột, chỉ mục, enum | ENTITY | Dẫn liên kết |
| Số bảng, enum, use case, API, migration mới nhất | Khối số liệu ở đầu file này | Không ghi số. Báo cáo bắt buộc có số thì ghi kèm ngày |
| Trạng thái use case | CHECKLIST_TIEN_DO_UC | Excel và `Usecase.md` khớp theo, kiểm bằng `python scripts/sync-usecase-status.py` (thêm `--write` để ghi lại Excel) |
| Biến môi trường | cau-hinh-moi-truong | README chỉ ghi biến tối thiểu |

Bảng lịch sử phiên bản ghi số của thời điểm đó, không sửa lại.

## Đổi gì thì sửa file nào

Sửa ngay trong cùng PR với code.

| Thay đổi trong code | Tài liệu phải sửa |
|---|---|
| Thêm hoặc đổi API | API_SPEC, file mẫu trong [docs/api-tests](../api-tests); chạy backend rồi `node scripts/export-openapi.mjs` để xuất lại `docs/openapi/openapi.json` |
| Migration | ENTITY, GIAI_NGHIA_ENTITY; sơ đồ lớp nếu thêm bảng |
| Mã lỗi | API_SPEC mục 15, LLD mục 12, Document_Vi mục 3.7, `web/src/shared/api/error-codes.ts` |
| Luật tiền | Policy **trước**, rồi code và `PolicyScenariosIT` |
| Khóa Redis, nơi lưu tệp | LUU_TRU_DU_LIEU, [redis-local.md](../redis-local.md) |
| Tác vụ nền, máy trạng thái | LLD mục 6 và 10 |
| Biến môi trường | cau-hinh-moi-truong, `.env.example`, `deploy/.env.example` |
| Màn hình mới | API_SPEC mục 14, kịch bản kiểm thử |
| Quyết định kỹ thuật | ADR mới. Không sửa ADR cũ, chỉ ghi "Thay bằng NNNN" |

## Kiểm trước khi mở PR

```bash
node scripts/check-docs.mjs           # so docs/ với code, CI cũng chạy lệnh này
node scripts/check-docs.mjs --write   # sinh lại khối số liệu ở đầu file
```

Chỗ lệch có lý do lâu dài thì khai trong `scripts/docs-check-allow.json` kèm lý do. Khi code và tài liệu trái nhau, xét
policy và use case trước: code sai thì mở lỗi, không sửa tài liệu theo code sai.
