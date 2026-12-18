# PROGRESS — Chuỗi C9 Ví & rút tiền (UC-VND-20 · UC-ADM-04 · UC-ADM-05)

| | |
|---|---|
| **Plan** | [plan_vi_rut_tien_c9.md](./plan_vi_rut_tien_c9.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 |
| **Use case** | Xem ví & sổ giao dịch người bán (UC-VND-20) · Người bán gửi yêu cầu rút tiền từ Ví về Ngân hàng (UC-ADM-04) · Nhân viên sàn phê duyệt & Thực hiện lệnh chuyển khoản — Payout (UC-ADM-05) |
| **Tổng** | 34 task + 8 commit, 8 giai đoạn |
| **Nhánh** | `feature/c9` (một nhánh — người dùng đã tạo; plan cũ ghi `feature/c9-seller-wallet` → `feature/c9-payouts`) |
| **Phụ trách** | Khoa18062005 (tên git theo CLAUDE.md mục 4 — xác nhận lại bằng `git config user.name` trên máy) |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-12-06 — 33 commit trên `feature/c9` (`7607d96` … `8154321`), verify xanh; còn push + PR (I07.08) và chạy thật (I06.03): **40 / 42** |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Khối tổng quan ví** (API 10.10 `GET /seller/wallet`) | ☑ | Khuôn API 10.10 (available / held / cod_pending / pending_withdrawal / revenue_30d / commission_example / payout_account / min_withdrawal) — 2026-12-06 |
| D2 | **Khi nào trừ số dư** — UC-ADM-04 b5 ("trừ `balance`, cộng `pending`") lệch entity (`pending` chỉ giữ chỗ; `availableBalance = balance − pending`) | ☑ | Theo entity: giữ `pending`, trừ `balance` khi hoàn tất — 2026-12-06 |
| D3 | **Điều kiện tạo lệnh** | ☑ | Như đề xuất; hash lệch → `409 GNE-WAL-4095` — 2026-12-06 |
| D4 | **Một lệnh chờ tại một thời điểm** | ☑ | 1 lệnh mở / ví (`4093`) + chỉ mục duy nhất một phần — 2026-12-06 |
| D5 | **Xác thực bước cao** | ☑ | `@RequireStepUp(WITHDRAWAL)` + `StepUpPrecondition` (`4032` khi xin OTP) — 2026-12-06 |
| D6 | **Sổ giao dịch** (API 10.10) | ☑ | Khuôn API 10.10 (type / state / page / size / summary) — 2026-12-06 |
| D7 | **Xuất CSV** | ☑ | `SafeCsv` có sẵn; `so-giao-dich-vi-MM-YYYY.csv` — 2026-12-06 |
| D8 | **Migration** | ☑ | `V35` (không cột transfer_code — mã suy từ id) — 2026-12-06 |
| D9 | **Duyệt & chuyển khoản** (API 11.6) | ☑ | Như đề xuất + `qr_image_url`, `is_unconfirmed`; reason_code 16.4 — 2026-12-06 |
| D10 | **Khớp SePay tiền ra** | ☑ | Như đề xuất; đã xong → `UNMATCHED ALREADY_COMPLETED` — 2026-12-06 |
| D11 | **Hoàn tất** (một transaction) | ☑ | Như đề xuất; thông báo / email trong transaction (quy ước C11) — 2026-12-06 |
| D12 | **Cài `PayoutAccountGuard`** | ☑ | `PaymentPayoutAccountGuard` — 2026-12-06 |
| D13 | **Thông báo** | ☑ | `WithdrawalNotifier` + 3 email (xong J08 C11) — 2026-12-06 |
| D14 | **Cờ web** | ☑ | `seller-wallet`, `admin-withdrawals` — 2026-12-06 |
| D15 | **Ngoài phạm vi** | ☑ | Như đề xuất — 2026-12-06 |
| D16 | Cạnh `payment ──► auth` (phát sinh) | ☑ | Cho phép (auth không import module nào) — 2026-12-06 |
| D17 | `ShopFacade.payoutAccount` (phát sinh) | ☑ | Thêm vào vendor — 2026-12-06 |
| D18 | `WalletPoster.lock / holdForWithdrawal / settleWithdrawal` (phát sinh) | ☑ | Thêm vào C3 — 2026-12-06 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| I00 | Chuẩn bị | 5 | 0 | 5 / 5 |
| I01 | Tài liệu trước | 3 | 1 | 4 / 4 |
| I02 | Ví & sổ giao dịch (UC-VND-20) | 4 | 1 | 5 / 5 |
| I03 | Tạo lệnh rút (UC-ADM-04) | 4 | 2 | 6 / 6 |
| I04 | Duyệt & chuyển khoản (UC-ADM-05) | 4 | 1 | 5 / 5 |
| I05 | Nối web (cờ `seller-wallet`, `admin-withdrawals`) | 3 | 1 | 4 / 4 |
| I06 | Kiểm thử & chạy thật | 3 | 1 | 3 / 4 |
| I07 | Hoàn thiện use case & tick tiến độ | 8 | 1 | 8 / 9 |
| **Tổng** | | **34** | **8** | **40 / 42** (task 32 / 34 — gồm 2 task `[-]`; commit 8 / 8 — tách thành 33 commit) |

## I00 — Chuẩn bị

- [x] **I00.01** Chạy `git config user.name` / `user.email`
- [x] **I00.02** Chốt D1–D15 vào progress.
- [-] **I00.03** Tạo nhánh `feature/c9-seller-wallet` từ `develop`.
- [x] **I00.04** Đọc cơ chế bước cao 🔐 của AUTH (`purpose`, header, thời hạn), `PayoutAccountGuard` + chỗ vendor gọi, `AuditLogCsvWriter` (có tách lên `common` được không
- [x] **I00.05** Đọc màn mock Seller › Ví & Escrow (4 thẻ số, khối "Cách tính tiền về ví", sổ giao dịch lọc tháng / loại, CSV, hộp Rút tiền + OTP) và Admin › Xử lý rút tiền (tab, chi tiết, modal "Chờ chuyển khoản" có QR, từ chối có lý do, xác nhận tay).

## I01 — Tài liệu trước

- [x] **I01.01** ENTITY 6.4 (luồng giữ / chốt theo D2
- [x] **I01.02** API_SPEC
- [x] **I01.03** Usecase.md
- [x] **I01.C1** 🔖 COMMIT `docs(payment): specify seller wallet statements, withdrawal holds and payout confirmation` · hash: `7607d96` `29cd3e3` `c1b64b6` `92893fc`

## I02 — Ví & sổ giao dịch (UC-VND-20)

- [x] **I02.01** `SellerWalletQuery`
- [x] **I02.02** `WalletStatementCsv` + `CsvWriter` (D7).
- [x] **I02.03** `SellerWalletController`
- [x] **I02.04** Test
- [x] **I02.C1** 🔖 COMMIT `feat(payment): show seller wallet balances and a merged transaction statement` · hash: `f9fd10e` `a8d7903` `33ed7e9` (API ví gộp cùng rút tiền)

## I03 — Tạo lệnh rút (UC-ADM-04)

- [x] **I03.01** `V33__c9_withdrawals.sql` (D8) + entity / repo + `ErrorCode`.
- [x] **I03.02** `WithdrawalService.request` (D2–D5) + `POST /seller/withdrawals` 🔁 🔐.
- [x] **I03.03** `PaymentPayoutAccountGuard` (D12) + thông báo (D13).
- [x] **I03.04** Test
- [x] **I03.C1** 🔖 COMMIT `feat(db): add withdrawal transfer codes and approval columns` · hash: `bfebdfb`
- [x] **I03.C2** 🔖 COMMIT `feat(payment): let sellers request withdrawals that hold available balance` · hash: `68f560f` `1203f15` `bf17f8c` `196c7c4` `87389fe` `ede2f0e` `0151b2a`

## I04 — Duyệt & chuyển khoản (UC-ADM-05) — nhánh `feature/c9-payouts`

- [x] **I04.01** `WithdrawalService.approve / reject / complete` (D9, D11) + `AdminWithdrawalController` (5 endpoint 11.6, `PROCESS_PAYOUT`).
- [x] **I04.02** `WithdrawalTransferMatcher` (D10) đăng ký vào `BankTransferRouter`.
- [x] **I04.03** Hàng đợi `UNCONFIRMED` (truy vấn `APPROVED` + `approved_at < now − 24h`), AdminNotification nhắc mỗi ngày (job 09:00 giờ VN).
- [x] **I04.04** Test
- [x] **I04.C1** 🔖 COMMIT `feat(payment): let finance staff approve payouts and confirm transfers through sepay` · hash: `1704551` `bc86a74` `27b9b54` · test: `02de7b2` `0aa591d` `84810a9` `4b56d74`

## I05 — Nối web (cờ `seller-wallet`, `admin-withdrawals`)

- [x] **I05.01** `seller-wallet/wallet.api.ts` (3 hàm + CSV)
- [x] **I05.02** `admin-finance/finance.api.ts` (5 hàm rút tiền)
- [x] **I05.03** vi / en + `error-codes.ts`; test mapper; kiểm 9 theme, 360 px; `npm run verify`.
- [x] **I05.C1** 🔖 COMMIT `feat(web): connect the seller wallet and payout processing to the real api` · hash: `a5b463a` `5f833fb` `8cf7d46`

## I06 — Kiểm thử & chạy thật

- [x] **I06.01** `docs/api-tests/wallet.http`
- [x] **I06.02** `docs/kiem-thu/kich-ban-2026-11-28-c9.md`
- [ ] **I06.03** Chạy thật
- [x] **I06.C1** 🔖 COMMIT `docs(payment): add wallet and payout api tests and real-run scenarios` · hash: `640500e` `a91733e`

## I07 — Hoàn thiện use case & tick tiến độ

- [x] **I07.01** OpenAPI
- [x] **I07.02** `docs/web-backend-handoff.md`
- [x] **I07.03** Usecase.md
- [x] **I07.04** `CHECKLIST_TIEN_DO_UC.md`
- [x] **I07.05** `BAO_CAO_UC_DOC_LAP.md`
- [x] **I07.06** `Quản Lý UseCase.xlsx`
- [-] **I07.07** README ngày (mục 7)
- [x] **I07.C1** 🔖 COMMIT `docs(payment): record seller wallet, withdrawals and payouts as implemented` · hash: `62ac85f` `98da612` `e0ff8aa` `a365156` `bc45cdf` `8154321`
- [ ] **I07.08** Mở 2 PR xếp chồng vào `develop` (`c9-seller-wallet` → `c9-payouts`).

## Ghi chú

| Task | Ghi chú |
|---|---|
| I00.03 | `[-]` Người dùng đã tạo sẵn nhánh `feature/c9` từ `develop` @ `3cb7da6` — làm trên một nhánh (tổng thay đổi > 400 dòng: khi mở PR có thể tách 2 PR theo nhóm commit I02–I03 / I04–I05) |
| I00.04 | Bước cao: `@RequireStepUp` + `StepUpAspect` (header `X-OTP-Challenge-Id`, `X-OTP-Code`; thiếu → `422 GNE-AUTH-4222`); `PayoutAccountService` gọi `List<PayoutAccountGuard>` khi xóa / xin OTP `PAYOUT_ACCOUNT_DELETE`; CSV dùng `common/csv/SafeCsv` (C10 đã tách); CHECK `withdrawal_requests.status` đủ 5 giá trị, `wallet_transactions.type` có `DEBIT_WITHDRAWAL` |
| I00.05 | Web đã viết sẵn nhánh thật theo khuôn API 10.10 / 11.6 (`wallet.api.ts`, `finance.api.ts`) — backend theo đúng khuôn đó thay vì tên trường của plan D1 |
| I02.04, I03.04, I04.04 | Chạy bằng Postgres 16 + Redis cục bộ (môi trường của Claude không có Docker — `IntegrationTestBase` sửa tạm, không commit): `SellerWalletIT` 6, `WithdrawalRequestIT` 5, `WithdrawalConcurrencyIT` 1, `AdminWithdrawalIT` 5, `WithdrawalTransferMatcherIT` 2, `WithdrawalCodesTest` 4 — **xanh**. Toàn bộ 1198 test: chỉ `SecurityIT.staffPassesAdminUrlRule` hỏng do dùng `/admin/withdrawals` làm "đường dẫn chưa có controller" → đã đổi sang `/admin/__no-such-endpoint`; các lỗi còn lại do thiếu Silo / Docker. **Cần chạy lại `./mvnw verify` trên máy dự án** → **Đã chạy `./mvnw clean verify` (JDK 21) xanh trên máy dự án 2026-12-06** |
| I05.03 | `npm run verify` **xanh trên máy dự án (2026-12-06)** — lint (gồm luật ranh giới) → astro check + tsc → vitest → build → check-i18n. Kiểm 9 theme / 360 px: để I06.03 |
| I0x.Cn | Theo yêu cầu người dùng (2026-12-06): tách 8 commit dự kiến thành **33 commit** chi tiết (mỗi commit một thay đổi logic, đã dựng lại tuần tự — bước backend nào cũng biên dịch được). Để tách được, `PaymentPayoutAccountGuard` dùng `WithdrawalRequest.OPEN_STATUSES` thay vì `WithdrawalService.OPEN` (bỏ phụ thuộc vòng giữa hai lớp). Tick các task COMMIT + ghi hash khi người dùng commit xong |
| I06.03 | Chưa chạy thật — kịch bản 23 ca `docs/kiem-thu/kich-ban-2026-11-28-c9.md` |
| I07.07 | `[-]` Dòng C9 ở mục 7 của README ngày (`plan/2026-11-28/README.md`) chỉ tick khi 3 UC ✅ — sau chạy thật (I06.03) |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan + progress (34 task, 8 commit, 15 quyết định chờ chốt) | nhánh `feature/plan-c3-c11` |
| 2026-12-06 | I00–I07 (trừ commit / PR / chạy thật): chốt D1–D15 + D16–D18; `V35__c9_withdrawals.sql`; `payment/wallet` (`SellerWalletQuery`, `WithdrawalService`, `WithdrawalCodes`, `WithdrawalNotifier`, `WithdrawalTransferMatcher`, `PaymentPayoutAccountGuard`, `UnconfirmedWithdrawalReminderJob`, `SellerWalletController`, `AdminWithdrawalController`); `WalletPoster` + `ShopFacade` + `WithdrawalRequest` + `ErrorCode` (8 mã `GNE-WAL-*`); 19 IT + 4 unit; web cờ `seller-wallet`, `admin-withdrawals` (CSV do server sinh, ảnh VietQR, ẩn nút "Đã chuyển khoản" khi API thật); ENTITY 6.4 / 6.6 / E.6, API_SPEC 1.18, Usecase.md, CHECKLIST, BAO_CAO, Excel, handoff; `wallet.http`, kịch bản 23 ca | chưa commit (nhánh `feature/c9`) |
| 2026-12-06 | I05.03: `npm run verify` xanh trên máy dự án (web — cờ `seller-wallet`, `admin-withdrawals`) | chưa commit |
| 2026-12-06 | Cổng kiểm tra (plan mục 6): `./mvnw clean verify` (JDK 21 — JDK 25 làm Lombok lỗi `TypeTag :: UNKNOWN`) xanh trên máy dự án | chưa commit |
| 2026-12-06 | Commit 33 thay đổi trên `feature/c9` (tác giả Khoa18062005) — 4 docs đi trước, 14 backend, 4 test, 3 web, 8 docs / tiến độ | `7607d96` … `8154321` |
