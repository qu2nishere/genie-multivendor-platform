<!-- Tiêu đề PR theo chuẩn commit: feat(order): create checkout session [#GNE-41] -->

## Vấn đề
<!-- Use case / Jira: UC-…, GNE-… -->

## Giải pháp

## Ảnh hưởng CSDL
- [ ] Không có
- [ ] Có migration mới: `V<n>__….sql` (tương thích ngược ít nhất một phiên bản)

## Ảnh / video kết quả

## Checklist
- [ ] Test (unit / integration) xanh, có test cho luồng tiền nếu đụng tới
- [ ] Chuỗi i18n `vi.json` / `en.json` đầy đủ
- [ ] OpenAPI cập nhật (`@Operation(summary = "UC-…")`)
- [ ] PR ≤ ~400 dòng thay đổi (không tính migration / file sinh tự động)
- [ ] Cập nhật `Quản Lý UseCase.xlsx` khi xong UC

## Tài liệu sửa cùng PR
<!-- Bảng đầy đủ: docs/Document/README.md. Bỏ dòng không liên quan. -->
- [ ] API: `API_SPEC.md`, file mẫu trong `docs/api-tests`
- [ ] Migration: `ENTITY.md`, `GIAI_NGHIA_ENTITY.md`
- [ ] Mã lỗi: `API_SPEC.md` mục 15, `LLD.md` mục 12, `Document_Vi.md` mục 3.7, `web/src/shared/api/error-codes.ts`
- [ ] Luật tiền: policy trước, rồi code và `PolicyScenariosIT`
- [ ] Redis, kho tệp, tác vụ nền, máy trạng thái: `LUU_TRU_DU_LIEU.md`, `LLD.md` mục 6 và 10
- [ ] Biến môi trường: `cau-hinh-moi-truong.md` và hai file `.env.example`
- [ ] Màn hình mới: `API_SPEC.md` mục 14, kịch bản trong `docs/kiem-thu`
- [ ] `node scripts/check-docs.mjs` xanh
