# BÁO CÁO PHÂN NHÓM USE CASE THEO MỨC ĐỘ ĐỘC LẬP — GENIE (BẢN TLCN)

> **Ngày lập:** 2026-11-16 (phân công cập nhật 2026-11-26, tiến độ B1 / B2 / B3 cập nhật 2026-11-24, B4 cập nhật 2026-11-25, C8 cập nhật 2026-12-05, C10 cập nhật 2026-12-06) · **Phạm vi:** 87 use case của [Usecase.md](diagrams/UseCaseDiagram/Usecase.md) (TLCN v1.4)
> **Báo cáo dùng để chia việc lúc lập plan, số liệu dừng ở 2026-12-06.** Trạng thái hiện tại của từng use case: [CHECKLIST_TIEN_DO_UC.md](CHECKLIST_TIEN_DO_UC.md).
> **Mục đích:** chỉ ra use case nào làm riêng được (một plan riêng, chạy song song) mà không chờ hay làm ảnh hưởng use case khác, use case nào phải làm theo cụm hoặc theo chuỗi — làm đầu vào để lập plan trong `plan/<ngày>/<thể loại>/`.
> **Nguồn đã quét:** quan hệ «include» / «extend», *Tiền điều kiện* và *Thực thể CSDL* của từng use case trong Usecase.md; bảng ánh xạ use case ↔ API ở [API_SPEC.md](document/API_SPEC.md); hiện trạng code `genie-multivendor-platform` (AUTH đã hiện thực; 65 bảng + `V1…V14` có sẵn; `common` đã có Silo, email, nhật ký kiểm toán, phân quyền). Tiến độ từng use case: [CHECKLIST_TIEN_DO_UC.md](CHECKLIST_TIEN_DO_UC.md).
> **Ghi chú 2026-12-22:** các dòng về voucher freeship của shop, đồng tài trợ (co-sponsor) và ai chịu ship trong báo cáo này là hiện trạng tại ngày lập. Luật đang áp dụng: [policy tiền 2.2](kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md).
> **Cách ghi:** mỗi use case ghi **tên đầy đủ** theo Usecase.md, mã đặt trong ngoặc để tra cứu.

---

## Thành viên & phân công

> Cập nhật 2026-11-26. Cột **Phụ trách** ở bảng mục 3, 4 và dòng *Phụ trách* của từng cụm / chuỗi ghi người nhận làm; `—` = chưa phân công. Đổi / nhận thêm use case thì sửa cột đó, bảng này, cột *Người phụ trách* trong `Quản Lý UseCase.xlsx` và ghi một dòng Nhật ký.

| Thành viên | Phụ trách | Hiện trạng |
|---|---|---|
| **Nguyễn Quốc Khoa** | Toàn bộ phân hệ 01 — Xác thực & Tài khoản (9 use case `UC-AUTH-*`) · cụm **B1 Nhân viên & phân quyền** (UC-ADM-01, 02, 03) · cụm **B2 Danh mục sàn** (UC-CAT-01, 14, 15) | AUTH: đang triển khai — xem mục 3 (UC-AUTH-09 xong 2026-11-18; còn phần còn lại của UC-AUTH-03, 08), plan `plan/2026-11-14/auth.md`. B1: **3 / 3 ✅** (UC-ADM-03 xong 2026-11-24). B2: **3 / 3 ✅** (2026-11-24). Phần còn thiếu của B1 / B2 do Nguyễn Ngọc Thiện rà soát làm bù — plan `plan/2026-11-24/server-spring/plan_hoan_thien_b1_b2_b3.md` |
| **Nguyễn Ngọc Thiện** | 21 use case: Tra cứu nhật ký kiểm toán hệ thống bất biến (UC-ADM-07) · Quản lý banner trang chủ & chiến dịch tĩnh (UC-ADM-12) · Điểm danh nhận Điểm hàng ngày & Duy trì chuỗi điểm danh (UC-PRO-08) + Tra cứu số dư Điểm Genie & Lịch sử biến động Điểm (UC-PRO-09) · Quản lý danh sách sản phẩm yêu thích (UC-CAT-08) · Khách hàng theo dõi gian hàng (UC-SOC-06) · cụm B4 Mở shop & KYC: UC-VND-01, 02, 03, 04, 05, 07, 21 · **nhận 2026-11-26:** Admin phát thông báo toàn sàn (UC-NOT-05) · cụm **B5 Voucher** (UC-PRO-01, 02, 03) · cụm **B6 Chat & realtime** (UC-SOC-01, 02, UC-VND-06, UC-NOT-01) | Đang triển khai — seed dữ liệu mẫu xong (nhánh `feature/db-seed-demo`); UC-ADM-07 chờ chạy thật (nhánh `feature/admin-audit-log`); UC-ADM-12 chờ chạy thật (nhánh `feature/admin-home-banner`); UC-PRO-08, PRO-09 chờ chạy thật (nhánh `feature/promotion-coin-checkin`); UC-CAT-08 chờ chạy thật (nhánh `feature/catalog-wishlist`); UC-SOC-06 chờ chạy thật (nhánh `feature/social-shop-follow`); B4: **7 / 7 ✅** (2026-11-25 — UC-VND-05 làm xong ở nhánh `feature/vendor-k07-pickup`; 6 UC còn lại chạy thật bằng Playwright + AI Worker thật, sửa lỗi ở nhánh `bugfix/b4-real-run-fixes`) — xem cụm B4 mục 5. UC-NOT-05, B5, B6: plan 2026-11-26 (`plan/2026-11-26/server-spring/`) — **UC-NOT-01, UC-NOT-05 ✅ 2026-11-27**; **chat UC-SOC-01, 02, UC-VND-06 ✅ 2026-11-27** (B6 xong 4 / 4); **B5 UC-PRO-01, 02, 03 ✅ 2026-11-28** (B5 xong 3 / 3); **nhận 2026-12-05: chuỗi C10 Báo cáo** (UC-VND-19, 08, UC-ADM-06) — **3 / 3 ✅ 2026-12-06** (xem C10 mục 6) |
| **Nghiêm Phú Đăng Quân** | Cụm **B3 Storefront đọc công khai** (7 use case): Tìm kiếm sản phẩm theo từ khóa (UC-CAT-02) · Gợi ý từ khóa tìm kiếm & Xu hướng (UC-CAT-04) · Lọc nâng cao & Sắp xếp sản phẩm đa tiêu chí (UC-CAT-05) · Xem chi tiết sản phẩm, ma trận biến thể SKU & Tồn kho (UC-CAT-06) · Xem gợi ý sản phẩm tương tự (UC-CAT-07) · Xem trang gian hàng (UC-CAT-16) · Chia sẻ sản phẩm bằng liên kết — Deeplink (UC-CAT-18) · chuỗi **C8 Trả hàng & hoàn tiền** (UC-SUP-01, 02, 03, 04 — nhận 2026-12-04, tên git `qu2nishere`) | **7 / 7 ✅ Đã triển khai** (6 UC chạy thật 2026-11-21; *Lọc nâng cao & Sắp xếp* (UC-CAT-05) xong 2026-11-24 — lọc "Shop có voucher" + bộ lọc thuộc tính, làm bù ở plan rà soát 2026-11-24); plan `plan/2026-11-17/server-spring/plan_tim_kiem_va_trang_san_pham.md` · C8: **4 / 4 🟡** — code + test + web xong, chờ chạy thật |

Cụm / chuỗi ở mục 5, 6 không ghi *Phụ trách* = chưa phân công. **Chuỗi C3 → C11** (lập plan 2026-11-28, `plan/2026-11-28/`): *Phụ trách* = **theo `git config user.name` của người làm plan** — không phân công tên cố định; người nhận chạy `git config user.name` ở task đầu của plan và dùng đúng tên đó khi tick.

## 1. Tiêu chí "độc lập"

Một use case được xếp **độc lập** khi thỏa cả 3 điều kiện:

1. **Không «include» / «extend» use case nào chưa làm** (theo mục *Quan hệ Use Case* của Usecase.md).
2. **Tiền điều kiện đáp ứng được bằng dữ liệu seed** (`R__seed_demo.sql`) — không phải đợi use case khác chạy trước để sinh dữ liệu.
3. **Chỉ ghi vào bảng của chính nó**; làm xong không buộc use case khác phải sửa. Use case khác có thể *đọc* kết quả của nó sau này.

| Nhóm | Ý nghĩa | Cách lập plan |
|---|---|---|
| 🟢 **A** | Độc lập hoàn toàn | Mỗi use case một plan, làm song song được |
| 🟡 **B** | Độc lập theo cụm — các use case trong cụm dính nhau, nhưng cụm không đụng cụm khác | Mỗi cụm một plan |
| 🔴 **C** | Chuỗi đơn hàng → tiền, phụ thuộc lẫn nhau | Làm tuần tự theo chuỗi |

## 2. Tổng kết

| Nhóm | Số use case |
|---|---:|
| ✅ Đã / gần xong (phân hệ Xác thực & Tài khoản) | 6 |
| 🟢 A — Độc lập hoàn toàn | 10 |
| 🟡 B — Độc lập theo cụm (6 cụm) | 27 |
| 🔴 C — Chuỗi đơn hàng → tiền (11 chuỗi) | 44 |
| **Tổng** | **87** |

## 3. ✅ Use case đã / gần xong (không cần plan mới)

| Use case | Trạng thái | Còn lại | Phụ trách |
|---|---|---|---|
| Đăng ký tài khoản Khách hàng (UC-AUTH-01) | ✅ Đã triển khai | — | Nguyễn Quốc Khoa |
| Đăng nhập hệ thống (UC-AUTH-02) | ✅ Đã triển khai | — | Nguyễn Quốc Khoa |
| Khôi phục mật khẩu qua Email OTP (UC-AUTH-04) | ✅ Đã triển khai | — | Nguyễn Quốc Khoa |
| Đổi / Thiết lập mật khẩu (UC-AUTH-06) | 🟡 Code + test xong | Chạy thử thật trên giao diện | Nguyễn Quốc Khoa |
| Đăng xuất & Quản lý thiết bị đăng nhập (UC-AUTH-11) | 🟡 Code + test xong | Chạy thử thật | Nguyễn Quốc Khoa |
| Yêu cầu ẩn danh hóa & Xóa dữ liệu cá nhân — Xóa tài khoản (UC-AUTH-10) | 🟡 Code + test xong | Chạy thử thật; khi làm nhóm C, module đơn hàng / ví cài cổng `AccountDeletionBlocker` | Nguyễn Quốc Khoa |

## 4. 🟢 Nhóm A — Độc lập hoàn toàn (mỗi use case một plan)

| Use case | Vì sao độc lập | Cần chuẩn bị | Phụ trách |
|---|---|---|---|
| **Quản lý sổ địa chỉ giao hàng chuẩn GHN** (UC-AUTH-09) | Chỉ ghi `addresses`, `customer_profiles.default_address_id`; không quan hệ use case nào. *Tính phí vận chuyển qua GHN API* sau này chỉ *đọc* địa chỉ | `GHN_TOKEN` hoặc ảnh chụp JSON danh mục hành chính (plan AUTH A12) | Nguyễn Quốc Khoa |
| **Quản lý thông tin hồ sơ cá nhân** — phần còn lại: `GET /me` + đổi email (UC-AUTH-08) | Bộ đếm / shop lấy qua cổng đảo ngược, mặc định `0` / `null` khi module khác chưa có | Không | Nguyễn Quốc Khoa |
| **Đăng nhập & Liên kết tài khoản Google / Zalo** — phần Zalo (UC-AUTH-03) | Đã có code và test; Apple ngoài phạm vi TLCN (mục 4.1) | Tên miền thật để Zalo duyệt ứng dụng | Nguyễn Quốc Khoa |
| **Tra cứu nhật ký kiểm toán hệ thống bất biến** (UC-ADM-07) | Chỉ *đọc* `system_logs` — bảng phân hệ AUTH đang ghi thật | Không | Nguyễn Ngọc Thiện |
| **Quản lý banner trang chủ & chiến dịch tĩnh** (UC-ADM-12) | Bảng `home_banners` riêng; storefront chỉ đọc `GET /public/banners` | Thêm purpose `BANNER_IMAGE` ở `UploadPurpose` | Nguyễn Ngọc Thiện |
| **Admin phát thông báo toàn sàn** (UC-NOT-05) | Bảng `platform_notifications`, `user_platform_notification_reads` riêng | **✅ Đã triển khai 2026-11-27** (cùng UC-NOT-01 — plan `plan/2026-11-26/server-spring/plan_thong_bao_realtime.md`; chạy thật 13 / 13 ca) | Nguyễn Ngọc Thiện |
| **Điểm danh nhận Điểm hàng ngày & Duy trì chuỗi điểm danh** (UC-PRO-08) + **Tra cứu số dư Điểm Genie & Lịch sử biến động Điểm** (UC-PRO-09) | Chỉ cần user; ghi `daily_checkins`, `user_coins`, `coin_transactions` | Không — nguồn Điểm từ đơn / đánh giá cộng thêm sau | Nguyễn Ngọc Thiện |
| **Quản lý danh sách sản phẩm yêu thích** (UC-CAT-08) | Bảng `user_wishlists` riêng | Seed vài sản phẩm | Nguyễn Ngọc Thiện |
| **Khách hàng theo dõi gian hàng** (UC-SOC-06) | Bảng `shop_follows` riêng | Seed shop đã KYC; thông báo "shop có hàng mới" để sau | Nguyễn Ngọc Thiện |

> *Điểm danh nhận Điểm* và *Tra cứu số dư Điểm* dùng chung bảng `user_coins` nên đếm là 2 use case nhưng nên gộp một plan.

### 4.1 Ghi chú: đổi Apple sang nhà cung cấp miễn phí (Facebook / Zalo)

> **Đã chốt 2026-11-17:** chọn Zalo thay Apple. Code và test đã có, chờ tên miền thật để Zalo duyệt. Phần dưới giữ lại để biết lý do.

"Đăng nhập bằng Apple" bắt buộc có **Apple Developer Program (99 USD / năm)** và tên miền HTTPS thật. Hiện giao diện đã có nút "Tiếp tục với Apple" (`web/src/features/auth/ui/SocialButtons.tsx`) nhưng backend chỉ có Google (`OAuthProvider`) → khi chạy API thật bấm nút Apple sẽ lỗi. Có thể **đổi Apple thành Facebook hoặc Zalo** (đều miễn phí):

| Phương án | Chi phí | Công làm | Lưu ý khi đổi |
|---|---|---|---|
| **Giữ Google, bỏ Apple** (để DATN) | 0đ | Rất ít — ẩn nút Apple, sửa tài liệu | Nhanh nhất; "Đăng nhập & Liên kết tài khoản" chuyển sang Đã triển khai ngay |
| **Facebook Login** | 0đ | Trung bình — thêm một nhà cung cấp OAuth2 | Phổ biến ở Việt Nam. Chế độ phát triển chỉ cho tài khoản thử nghiệm (đủ để demo); mở cho mọi người phải qua duyệt của Meta. Không phải OpenID Connect → không có cờ `email_verified`; có tài khoản không trả email (đăng ký bằng số điện thoại) → phải viết lại luật tự liên kết theo email |
| **Zalo Login** | 0đ | Nhiều | Rất "Việt Nam" nhưng **không trả email** → không tự liên kết được với tài khoản email, chỉ tạo tài khoản mới hoặc liên kết thủ công; lệch nhiều với mô hình hiện tại (email là định danh chính) |

**Khi đổi cần sửa:** đặc tả *Đăng nhập & Liên kết tài khoản* trong Usecase.md, tác nhân `ACT-IDP` (sơ đồ PlantUML, XMI), API_SPEC §2.9–2.10 và §3.3 (giá trị `provider`), Excel, hợp đồng Swagger `genie-api-spec`, nút ở `SocialButtons.tsx`, enum `OAuthProvider`. Cơ sở dữ liệu **không đổi**: cột `users.oauth_provider` là chuỗi (`"google"`, `"facebook"`, `"zalo"`) và mỗi tài khoản chỉ gắn một nhà cung cấp.

## 5. 🟡 Nhóm B — Độc lập theo cụm (mỗi cụm một plan)

### B1. Nhân viên & phân quyền (3 use case)
- Quản lý danh sách nhân viên nội bộ & Lời mời kích hoạt (UC-ADM-01)
- Phân cấp vai trò & Cấp phát / Thu hồi mã quyền chi tiết — RBAC (UC-ADM-02)
- Khóa / Mở khóa tài khoản nhân viên và người dùng vi phạm (UC-ADM-03)

*Phụ trách:* **Nguyễn Quốc Khoa** — plan `plan/2026-11-19/b1.md` (R00–R10), nhánh `feature/b1`.

| Use case | Trạng thái | Còn lại |
|---|---|---|
| Quản lý danh sách nhân viên nội bộ & Lời mời kích hoạt (UC-ADM-01) | ✅ Đã triển khai | — |
| Phân cấp vai trò & Cấp phát / Thu hồi mã quyền chi tiết — RBAC (UC-ADM-02) | ✅ Đã triển khai | — |
| Khóa / Mở khóa tài khoản nhân viên và người dùng vi phạm (UC-ADM-03) | ✅ Đã triển khai | — (cron `SuspensionExpiryJob` + email mở lại tài khoản xong 2026-11-24) |

*Ghi chú:* *Quản lý danh sách nhân viên* «include» *Phân cấp vai trò & cấp quyền* nên phải làm chung. *Khóa / Mở khóa tài khoản* dùng `UserFacade.suspend` đã có. Nối phân hệ AUTH qua `POST /auth/staff-activations`; đổi quyền gọi `StaffPermissionAuthorityProvider.evict`.

### B2. Danh mục sàn (3 use case)
- Quản lý danh mục sàn toàn cục & Cấu hình tỷ lệ hoa hồng (UC-CAT-14)
- Cấu hình bộ thuộc tính chuẩn theo ngành hàng (UC-CAT-15)
- Duyệt cây danh mục đa cấp (UC-CAT-01)

*Phụ trách:* **Nguyễn Quốc Khoa** — plan `plan/2026-11-19/b2.md` (C00–C09), nhánh `feature/b2` (PR #92 vào `develop`). Kiểm 2026-11-24: `./mvnw verify` + `npm run verify` xanh, 26 bước `docs/api-tests/catalog-category.http` đúng trên backend thật.

| Use case | Trạng thái | Còn lại |
|---|---|---|
| Duyệt cây danh mục đa cấp (UC-CAT-01) | ✅ Đã triển khai | — |
| Quản lý danh mục sàn toàn cục & Cấu hình tỷ lệ hoa hồng (UC-CAT-14) | ✅ Đã triển khai | —. Duyệt đề xuất danh mục thuộc UC-CAT-17, đã nối backend |
| Cấu hình bộ thuộc tính chuẩn theo ngành hàng (UC-CAT-15) | ✅ Đã triển khai | `CategoryFacade.attributesFor` + kiểm thuộc tính bắt buộc làm cùng *Thêm mới sản phẩm* (UC-CAT-09) |

*Ghi chú:* *Cấu hình bộ thuộc tính* cần ngành hàng tạo ở *Quản lý danh mục sàn*; *Duyệt cây danh mục* chỉ đọc. Là **gốc** của mọi cụm sản phẩm — nên làm sớm.

### B3. Storefront đọc công khai (7 use case)

*Phụ trách:* **Nghiêm Phú Đăng Quân** — plan `plan/2026-11-17/server-spring/plan_tim_kiem_va_trang_san_pham.md` (+ progress, 66 / 66 task), nhánh `feature/web-catalog-real-api` (PR #86 vào `develop`). Chạy thật hai phía 2026-11-21 (web `PUBLIC_REAL_API=product,search,shop` + backend `local`, seed 200 sản phẩm / 11 shop). Kiểm lại 2026-11-24: test của cụm xanh, `catalog-search.http` + SSR đúng; sửa ETag `/public/**` để nhận `304`.

| Use case | Trạng thái | Còn lại |
|---|---|---|
| Tìm kiếm sản phẩm theo từ khóa (UC-CAT-02) | ✅ Đã triển khai | — |
| Gợi ý từ khóa tìm kiếm & Xu hướng (UC-CAT-04) | ✅ Đã triển khai | — |
| Lọc nâng cao & Sắp xếp sản phẩm đa tiêu chí (UC-CAT-05) | ✅ Đã triển khai | — (lọc "Shop có voucher" do module promotion cài 2026-11-24; cụm B5 đã xóa cache `promotion:shop_voucher_vendors` sau commit mỗi lần tạo / sửa / tắt voucher shop — 2026-11-28) |
| Xem chi tiết sản phẩm, ma trận biến thể SKU & Tồn kho (UC-CAT-06) | ✅ Đã triển khai | — |
| Xem gợi ý sản phẩm tương tự (UC-CAT-07) | ✅ Đã triển khai | — |
| Xem trang gian hàng (UC-CAT-16) | ✅ Đã triển khai | — |
| Chia sẻ sản phẩm bằng liên kết — Deeplink (UC-CAT-18) | ✅ Đã triển khai | Thử dán link vào Zalo / Facebook khi có tên miền công khai (thẻ OG đã kiểm trên HTML) |

*Ghi chú:* chỉ đọc `products` + ghi bộ đếm riêng (lượt xem, từ khóa). Chạy trên **seed sản phẩm**, không chờ người bán đăng bán. *Xem chi tiết sản phẩm* «include» *Xem gợi ý sản phẩm tương tự*; *Gợi ý từ khóa* «extend» *Tìm kiếm sản phẩm*; *Xem trang gian hàng* và *Chia sẻ sản phẩm* «extend» *Xem chi tiết sản phẩm*. Cần cụm B2 có cây danh mục (hoặc seed).

### B4. Mở shop & KYC (7 use case)

*Phụ trách:* **Nguyễn Ngọc Thiện** — plan `plan/2026-11-16/server-spring/plan_mo_shop_kyc.md` (backend + nối web, K00–K12; K07 làm lại 2026-11-25 theo D16; K11.08 chạy thật xong 2026-11-25) và `plan/2026-11-16/server-python/plan_kyc_ai_worker.md` (AI Worker) + plan sửa `plan/2026-11-22/server-python/plan_sua_kyc_anh_that.md`. Đã merge vào `develop`: PR #83 (`feature/vendor-shop-kyc`), #84 (`feature/ai-worker-kyc`), #96 (sửa KYC với ảnh điện thoại thật). Rà 2026-11-25: đủ endpoint mở shop / KYC / duyệt tay / callback AI / tài khoản nhận tiền / cài đặt shop + 12 lớp IT vendor + `pytest` AI Worker; kịch bản kiểm thử `docs/kiem-thu/kich-ban-2026-11-16-mo-shop-kyc.md`, việc chưa làm `docs/kiem-thu/kyc-viec-chua-lam.md`. **Chạy thật 2026-11-25:** Chromium (Playwright) trên hệ thống thật + AI Worker thật với ảnh CCCD thật của người phụ trách — 80 ca đạt; 4 lỗi phát hiện đã sửa (tín hiệu rủi ro trên màn duyệt, menu Seller Center không tự mở khóa, hộp thoại xóa tài khoản nhận tiền treo, gợi ý "mã thử" khi chạy thật).

| Use case | Trạng thái | Còn lại |
|---|---|---|
| Đăng ký mở gian hàng — Become a Seller (UC-VND-01) | ✅ Đã triển khai (2026-11-25) | — |
| Tải hồ sơ pháp lý & Giấy tờ định danh KYC (UC-VND-02) | ✅ Đã triển khai (2026-11-25) | — |
| Thẩm định KYC tự động qua AI — QR, MRZ & Face Match (UC-VND-03) | ✅ Đã triển khai (2026-11-25) | — (chạy thật qua web với AI Worker thật + ảnh CCCD thật); `FACE_DUPLICATE`, quốc huy / vân tay để DATN |
| Kiểm duyệt thủ công hồ sơ KYC (UC-VND-04) | ✅ Đã triển khai (2026-11-25) | Báo nhân viên khi có hồ sơ mới chờ module `notification` |
| Cấu hình kho lấy hàng & Đồng bộ GHN Shop ID (UC-VND-05) | ✅ Đã triển khai (2026-11-25) | — (địa giới 2 cấp; GHN thật `GHN_PICKUP_MODE=http` chưa kiểm vì `shop/register` của GHN còn đòi mã quận cũ — mặc định dùng giả lập) |
| Đăng ký tài khoản nhận giải ngân (UC-VND-07) | ✅ Đã triển khai (2026-11-25) | Tra tên chủ tài khoản đang giả lập (`MockBankAccountLookup`); chặn đổi khi còn lệnh rút chờ module `payment` |
| Cập nhật thông tin gian hàng & cài đặt vận hành (UC-VND-21) | ✅ Đã triển khai (2026-11-25) | — |

*Ghi chú:* *Tải hồ sơ KYC* «include» *Thẩm định KYC tự động qua AI*; *Kiểm duyệt thủ công hồ sơ KYC* «extend» *Thẩm định KYC tự động*. Thẩm định AI cần AI Worker (`server-python` mới có khung) — có thể làm *Kiểm duyệt thủ công* trước, AI sau. *Cấu hình kho lấy hàng*, *Đăng ký tài khoản nhận giải ngân*, *Cập nhật thông tin gian hàng* chỉ cần shop `VERIFIED`.

### B5. Voucher — quản lý, chưa áp vào giá (3 use case)
- Tạo & Quản lý Voucher Toàn sàn (UC-PRO-02)
- Khách hàng thu thập Voucher vào Kho Voucher cá nhân (UC-PRO-03)
- Tạo & Quản lý Voucher Gian hàng (UC-PRO-01)

*Phụ trách:* **Nguyễn Ngọc Thiện** (nhận 2026-11-26) — plan `plan/2026-11-26/server-spring/plan_voucher_b5.md` (+ progress, V00–V10), nhánh `feature/voucher-management` → `feature/voucher-wallet`. **Xong 3 / 3 (2026-11-28).**

| Use case | Trạng thái | Còn lại |
|---|---|---|
| Tạo & Quản lý Voucher Gian hàng (UC-PRO-01) | ✅ Đã triển khai (2026-11-28) | — (áp vào giá ở C6) |
| Tạo & Quản lý Voucher Toàn sàn (UC-PRO-02) | ✅ Đã triển khai (2026-11-28) | — (đã bỏ đồng tài trợ từ policy 2.2) |
| Khách hàng thu thập Voucher vào Kho Voucher cá nhân (UC-PRO-03) | ✅ Đã triển khai (2026-11-28) | — (Voucher Picker / tra mã khi thanh toán ở C6) |

*Ghi chú:* chỉ tạo / sửa / lưu voucher. *Voucher Gian hàng* cần shop `VERIFIED` (seed được). Việc **áp** voucher khi mua (*Thuật toán Stacking Voucher 3 Tầng & Điểm*) thuộc nhóm C.

### B6. Chat & realtime (4 use case)
- Nhắn tin trò chuyện thời gian thực Khách – Shop (UC-SOC-01)
- Gửi thẻ sản phẩm, hình ảnh và trạng thái đơn hàng trong chat (UC-SOC-02)
- Cấu hình tin nhắn trả lời tự động (UC-VND-06)
- Thông báo trong ứng dụng thời gian thực — WebSocket (UC-NOT-01)

*Phụ trách:* **Nguyễn Ngọc Thiện** (nhận 2026-11-26) — 2 plan: `plan/2026-11-26/server-spring/plan_thong_bao_realtime.md` (UC-NOT-01 + UC-NOT-05, N00–N10) và `plan_chat_khach_shop.md` (UC-SOC-01, 02, UC-VND-06, M00–M10); migration chung `V27` cho cả B5 / B6. **Cụm B6 xong 4 / 4 (2026-11-27).** Lưu ý: phần *cấu hình* tự trả lời (UC-VND-06 bước 1–3) đã có từ B4 (`PATCH /seller/settings` khối `auto_reply`) — plan chat làm phần gửi tự động.

| Use case | Trạng thái | Còn lại |
|---|---|---|
| Nhắn tin trò chuyện thời gian thực Khách – Shop (UC-SOC-01) | ✅ Đã triển khai (2026-11-27) | — (REST + STOMP `/app/chat.*`, chạy thật 15 / 15 ca, 50 cặp p95 235 ms) |
| Gửi thẻ sản phẩm, hình ảnh và trạng thái đơn hàng trong chat (UC-SOC-02) | ✅ Đã triển khai (2026-11-27) | — (ảnh riêng tư `chat-media`, thẻ sản phẩm / đơn, API 8.6) |
| Cấu hình tin nhắn trả lời tự động (UC-VND-06) | ✅ Đã triển khai (2026-11-27) | — (lời chào / vắng mặt / tạm nghỉ + job tỉ lệ phản hồi 03:30) |
| Thông báo trong ứng dụng thời gian thực — WebSocket (UC-NOT-01) | ✅ Đã triển khai (2026-11-27) | — (hub WebSocket web + `NotificationFacade` sẵn cho chat và các chuỗi C gọi) |

*Ghi chú:* cùng hạ tầng WebSocket / STOMP. *Gửi thẻ sản phẩm, hình ảnh trong chat* «extend» *Nhắn tin trò chuyện*; *Tin nhắn trả lời tự động* cần chat. *Thông báo thời gian thực* là nền mà nhiều use case khác đẩy thông báo vào → làm cụm này *sớm* thì các nhóm khác đỡ chờ.

## 6. 🔴 Nhóm C — Chuỗi đơn hàng → tiền (làm tuần tự)

### C1. Đăng bán (6 use case)
- Thêm mới sản phẩm & Biến thể SKU — Người bán (UC-CAT-09)
- Cập nhật thông tin sản phẩm, giá bán & hình ảnh (UC-CAT-10)
- Ẩn / Khóa / Xóa mềm sản phẩm (UC-CAT-11)
- Kiểm duyệt sản phẩm tự động qua AI — Google Gemini API (UC-CAT-12)
- Kiểm duyệt sản phẩm thủ công theo hàng đợi — Staff Moderator (UC-CAT-13)
- Người bán đề xuất danh mục mới & Duyệt đề xuất (UC-CAT-17)

*Phụ thuộc:* cần cụm B2 (danh mục) + B4 (shop `VERIFIED`). *Thêm mới* và *Cập nhật sản phẩm* «include» *Kiểm duyệt tự động qua AI* (Gemini); *Kiểm duyệt thủ công* «extend» *Kiểm duyệt tự động*; *Đề xuất danh mục mới* «extend» *Thêm mới sản phẩm*.

### C2. Giỏ → Checkout (5 use case)
- Quản lý giỏ hàng mua sắm cá nhân (UC-ORD-01)
- Xem trước đơn hàng & Tách giỏ hàng đa nhà bán (UC-ORD-04)
- Tính phí vận chuyển qua GHN API (UC-ORD-06)
- Tạo phiên Checkout & Các Đơn hàng con theo Shop (UC-ORD-07)
- Tự động hủy đơn quá hạn thanh toán & Hoàn kho — Sweeper Cron (UC-ORD-08)

*Phụ thuộc:* *Tính phí vận chuyển* cần *Quản lý sổ địa chỉ* (nhóm A) + *Cấu hình kho lấy hàng* (cụm B4); *Tạo phiên Checkout* «include» *Xem trước đơn hàng* «include» *Tính phí vận chuyển*.

*Tiến độ (2026-11-28, plan `plan/2026-11-25/server-spring/plan_gio_hang_checkout_c2.md`):* **Xong 5 / 5 ✅** — backend + test xong cả 5, web nối API thật (cờ `cart`, `checkout`) cho UC-ORD-01 / 04 / 06 / 07; đã chạy thật trên giao diện (kịch bản `docs/kiem-thu/kich-ban-2026-11-26-c2.md`, Nghiêm Phú Đăng Quân xác nhận đạt 2026-11-28). Chờ chuỗi sau: voucher / Điểm (C6 — cổng `CheckoutDiscountPolicy`, `CheckoutCompensation`), cổng thanh toán thật (C3 — cổng `PaymentInitiator`), spike GHN địa giới 2 cấp (cần `GHN_TOKEN`). Phụ trách: chưa phân công.

### C3. Thanh toán & ký quỹ (5 use case)
- Khởi tạo thanh toán trực tuyến — VNPay / chuyển khoản VietQR qua SePay (UC-PAY-01)
- Xử lý IPN VNPay & webhook SePay idempotent (UC-PAY-03)
- Ghi nhận ký quỹ (Escrow) & Khấu trừ hoa hồng (UC-PAY-05)
- Ghi sổ cái tài chính kép bất biến (UC-PAY-06)
- Tự động giải phóng tiền ký quỹ về ví người bán (UC-PAY-07)

*Phụ thuộc:* cần *Tạo phiên Checkout*; *Xử lý IPN & webhook SePay* «include» *Ghi nhận ký quỹ* và *Ghi sổ cái*; cần VNPay sandbox + webhook SePay.

*Plan (lập 2026-11-28):* [`plan_thanh_toan_ky_quy_c3.md`](../../plan/2026-11-28/server-spring/plan_thanh_toan_ky_quy_c3.md) + [progress](../../plan/2026-11-28/server-spring/progress_thanh_toan_ky_quy_c3.md) — mã task `Exx.yy`, 57 task + 11 task commit; nhánh xếp chồng `feature/c3-ledger-escrow` → `c3-vnpay` → `c3-sepay-vietqr` → `c3-escrow-release`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

*Tiến độ (2026-11-30, Phụ trách **Thien211105**):* **Xong 3 / 5 ✅, 2 / 5 🟡** — UC-PAY-05, 06, 07 đủ 5 lớp; UC-PAY-01, 03 xong backend + test + nối web (cờ `payment`), chạy thật Chromium ở `PAYMENT_MODE=stub` đạt 14 ca (`docs/kiem-thu/kich-ban-2026-11-28-c3.md`) — **Chạy ◐** vì chưa kiểm với VNPay sandbox / SePay thật. Đã có cho chuỗi sau: sổ cái `LedgerPoster` (chỉ ghi thêm), `EscrowFacade` (`openCod`, `holdOnline`, `scheduleRelease`, `releaseNow`), `WalletPoster` (`credit` / `debit` + hash), sổ ngân hàng SePay `bank_transactions` + cổng `BankTransferMatcher`.

### C4. Vận chuyển (5 use case)
- Người bán xác nhận / từ chối đơn hàng mới (UC-LOG-16)
- Tiếp nhận đơn hàng & Đóng gói tại kho shop (UC-LOG-01)
- Đẩy vận đơn sang GHN & In phiếu gửi hàng PDF (UC-LOG-02)
- Điều phối đa hãng vận chuyển (UC-LOG-15)
- Đồng bộ hành trình giao nhận qua Webhook GHN (UC-LOG-03)

*Phụ thuộc:* cần đơn đã thanh toán; *Đẩy vận đơn sang GHN* «include» *Điều phối đa hãng vận chuyển*; webhook GHN.

*Plan (lập 2026-11-28):* [`plan_van_chuyen_c4.md`](../../plan/2026-11-28/server-spring/plan_van_chuyen_c4.md) + [progress](../../plan/2026-11-28/server-spring/progress_van_chuyen_c4.md) — mã task `Hxx.yy`, 54 task + 12 task commit; nhánh xếp chồng `feature/c4-seller-orders` → `c4-ghn-shipment` → `c4-carrier-webhook` → `c4-cod-reconciliation`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

*Tiến độ 2026-11-30, qu2nishere:* C4 đã có API, vận đơn, webhook và đối soát COD. C5 tái sử dụng OrderLifecycleService; C8 dùng ShipmentFacade.createReturn và CancellationRefunds. Chờ nghiệm thu giao diện thật.

### C5. Sau giao hàng (4 use case)
- Khách hàng theo dõi chi tiết hành trình đơn hàng (UC-ORD-09)
- Khách hàng yêu cầu hủy đơn hàng (UC-ORD-10)
- Khách hàng xác nhận "Đã nhận hàng thành công" (UC-ORD-11)
- Hệ thống tự động hoàn tất đơn sau 7 ngày từ khi Delivered (UC-ORD-12)

*Phụ thuộc:* cần đơn + vận đơn + ký quỹ; *Tự động hoàn tất đơn* «include» *Tự động giải phóng tiền ký quỹ*.

*Plan (lập 2026-11-28):* [`plan_sau_giao_hang_c5.md`](../../plan/2026-11-28/server-spring/plan_sau_giao_hang_c5.md) + [progress](../../plan/2026-11-28/server-spring/progress_sau_giao_hang_c5.md) — mã task `Dxx.yy`, 35 task + 8 task commit; nhánh xếp chồng `feature/c5-buyer-orders` → `c5-cancel-complete`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

*Nền từ C3 (2026-11-30):* "Đã nhận hàng" / tự hoàn tất gọi `EscrowFacade.releaseNow(orderId, now)` trong transaction chuyển đơn sang `COMPLETED`; cron `EscrowReleaseJob` 15 phút đã chạy.

*Tiến độ (2026-11-30, Phụ trách **Khoa18062005**, nhánh `feature/c5`, plan [`plan/2026-11-30/c5.md`](../../plan/2026-11-30/c5.md) — làm **trước C4**):* **4 / 4 🟡 Đang triển khai** — backend (V29, `OrderLifecycleService`, API 7.1–7.4 + 6.13, job tự hoàn tất, listener đối soát COD), 3 unit + 4 IT, web cờ `orders` đã viết; **chưa chạy `./mvnw verify` / `npm run verify`, chưa chạy thật, chưa commit**. C5 dựng sẵn phần nền mà C4 / C8 dùng lại: cột hủy / `confirmed_at` / `ready_for_pickup_at` (V29), `OrderLifecycleService.recordTransition`, cổng `CancellationRefunds` (C8 cài), `OrderEscrowGateway`, nội dung `OrderStatusChangedEvent` / `OrderCompletedEvent`. C7 dùng `OrderCompletedEvent` + cờ `REVIEW` trong `allowed_actions`; C8 dùng `REQUEST_RETURN` / `VIEW_RETURN`.

### C6. Khuyến mãi khi mua (4 use case)
- Thuật toán Stacking Voucher 3 Tầng & Điểm tự động khi Checkout (UC-PRO-04)
- Sử dụng Điểm Genie để giảm trừ thanh toán đơn hàng (UC-PRO-10)
- Tạo chiến dịch Flash Sale & Cấu hình khung giờ vàng (UC-PRO-05)
- Mua hàng Flash Sale chống bán vượt suất (UC-PRO-06)

*Phụ thuộc:* *Stacking Voucher* «extend» *Xem trước đơn hàng*; *Sử dụng Điểm Genie* «extend» *Stacking Voucher*; *Mua hàng Flash Sale* «extend» *Tạo phiên Checkout*; cần cụm B5 có voucher.

*Plan (lập 2026-11-28):* [`plan_khuyen_mai_khi_mua_c6.md`](../../plan/2026-11-28/server-spring/plan_khuyen_mai_khi_mua_c6.md) + [progress](../../plan/2026-11-28/server-spring/progress_khuyen_mai_khi_mua_c6.md) — mã task `Xxx.yy`, 49 task + 15 task commit; nhánh xếp chồng `feature/c6-voucher-stacking` → `c6-coins-at-checkout` → `c6-flash-sale`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

### C7. Đánh giá (4 use case)
- Đánh giá sản phẩm đã mua & Tải ảnh thực tế (UC-SOC-03)
- Người bán phản hồi đánh giá của khách hàng (UC-SOC-04)
- Báo cáo đánh giá vi phạm / spam & Kiểm duyệt đánh giá (UC-SOC-05)
- Phân tích cảm xúc đánh giá bằng PhoBERT (UC-AI-07)

*Phụ thuộc:* *Đánh giá sản phẩm đã mua* yêu cầu đơn `COMPLETED`; *Phân tích cảm xúc* cần PhoBERT trong AI Worker.

*Plan (lập 2026-11-28):* [`plan_danh_gia_c7.md`](../../plan/2026-11-28/server-spring/plan_danh_gia_c7.md) + [progress](../../plan/2026-11-28/server-spring/progress_danh_gia_c7.md) — mã task `Rxx.yy`, 45 task + 11 task commit; nhánh xếp chồng `feature/c7-reviews` → `c7-review-moderation` → `c7-sentiment-backend` (+ AI Worker `feature/ai-worker-sentiment`). Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). Phần AI Worker (PhoBERT ONNX) tách plan riêng [`server-python/plan_phan_tich_cam_xuc.md`](../../plan/2026-11-28/server-python/plan_phan_tich_cam_xuc.md) (mã `Zxx.yy`, 27 task + 8 commit), hợp đồng HTTP chốt ở R00.05 ↔ Z00.03. *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

*Tiến độ (2026-12-03, Phụ trách **Thien211105**, nhánh xếp chồng `feature/c7-reviews` → `feature/c7-review-moderation` → `feature/c7-sentiment-backend`):* **3 / 4 ✅ Đã triển khai** (UC-SOC-03, 04, 05 — đủ 5 lớp, chạy thật Playwright 2026-12-03 đạt) · **UC-AI-07 🟡** — backend xong (gửi PhoBERT sau commit + thử lại, callback nội bộ, quét lại 15 phút, thống kê `GET /seller/analytics/sentiment`), chạy thật với `AI_WORKER_MODE=stub`; còn AI Worker PhoBERT ([plan [6]](../../plan/2026-11-28/server-python/plan_phan_tich_cam_xuc.md)). Migration `V33` (số tạm `V31` — `V29` … `V32` đã do C5 / C6 / C4 / C8 chiếm). Cổng của social do module khác cài: `ReviewEligibility` (order), `ReviewProductStats` (catalog), `ReviewShopStats` (vendor), `ReviewCoinBonus` (promotion — cạnh mới `promotion → social`).

*Cập nhật 2026-12-05:* plan AI Worker cảm xúc xong (nhánh `feature/ai-worker-sentiment`, Thien211105) → **UC-AI-07 ✅**, chuỗi C7 xong **4 / 4**. Mô hình công khai `mr4/phobert-base-vi-sentiment-analysis` (ONNX FP32, ghi nguồn), macro-F1 0,617 / 0,638 trên 2 tập kiểm thử công khai; chạy thật cùng backend `AI_WORKER_MODE=http` đạt.

### C8. Trả hàng & hoàn tiền (4 use case)
- Tạo yêu cầu Trả hàng / Hoàn tiền (UC-SUP-01)
- Người bán tiếp nhận và xử lý yêu cầu trả hàng (UC-SUP-02)
- Nhân viên sàn phân xử tranh chấp khiếu nại (UC-SUP-03)
- Thực hiện hoàn tiền — VNPay / VietQR / COD (UC-SUP-04)

*Phụ thuộc:* *Tạo yêu cầu Trả hàng* «extend» *Khách hàng xác nhận "Đã nhận hàng thành công"*; dùng ký quỹ + sổ cái.

*Plan (lập 2026-11-28):* [`plan_tra_hang_hoan_tien_c8.md`](../../plan/2026-12-04/server-spring/plan_tra_hang_hoan_tien_c8.md) + [progress](../../plan/2026-12-04/server-spring/progress_tra_hang_hoan_tien_c8.md) — mã task `Uxx.yy`, 47 task + 14 task commit (rà soát 2026-12-04); nhánh xếp chồng `feature/c8-refund-requests` → `c8-refund-execution` → `c8-disputes`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

*Nền từ C3 (2026-11-30):* sổ cái / ký quỹ / ví / sổ ngân hàng SePay đã có — hoàn tiền cài `BankTransferMatcher` cho `TRRF{id}` (tiền ra — C8 đã cài `RefundTransferMatcher`), ghi nợ `CUSTOMER_REFUND_PAYABLE` đã phát sinh từ tiền vào trễ / trùng; thu hồi ví bằng `WalletPoster.debit` C8 không dùng (ký quỹ không thể đã giải ngân khi hoàn — D12).

*Tiến độ (2026-12-04, Phụ trách **Nghiêm Phú Đăng Quân** — tên git `qu2nishere`, nhánh `feature/c8-refund-requests`, plan sửa & chuyển sang `plan/2026-12-04/`):* **4 / 4 🟡 Đang triển khai** — backend + test + web nối API thật xong, chờ chạy thật (`docs/kiem-thu/kich-ban-2026-12-04-c8.md`). `V32__c8_refund_dispute.sql`; `support/refund` (khách tạo / bổ sung / khiếu nại / chấp nhận; shop bổ sung 1 lần / đồng ý / từ chối / nhờ sàn / nhận hàng hoàn; `RefundDeadlineJob` 15 phút; vận đơn chiều về sau commit + webhook `RETURN`; `SupportCancellationRefunds` thay bản báo Staff của C5); `support/dispute` (4 phán quyết, mở lại, phong tỏa ký quỹ, đồng bộ / thử lại / xác nhận chuyển tay); `payment/refund` (`RefundPaymentFacade`, `RefundTransferMatcher` tiền ra `TRRF{id}`, `VnpayRefundClient` stub / http). Sửa cầu nối C3 / C4 / C5: đối soát COD vẫn chạy khi đơn đang trả hàng (D23), đơn hoàn một phần tự hoàn tất + giải ngân sau 7 ngày (D24). Bỏ thu hồi ví shop khi ký quỹ đã giải ngân (không xảy ra trong luồng MVP — Staff xử lý tay). Web cờ `refunds`, `seller-refunds`, `admin-disputes`. Kiểm: `./mvnw verify` (611 IT + unit, gồm `ModuleBoundaryTest`, `SchemaValidationIT`) và `npm run verify` xanh; 12 IT + 3 unit mới. Đã commit `37f16db` … `5886d9b` (11 commit); PR #137 vào `develop` (2026-12-05).

### C9. Ví & rút tiền (3 use case)
- Xem ví & sổ giao dịch người bán (UC-VND-20)
- Người bán gửi yêu cầu rút tiền từ Ví về Ngân hàng (UC-ADM-04)
- Nhân viên sàn phê duyệt & Thực hiện lệnh chuyển khoản — Payout (UC-ADM-05)

*Phụ thuộc:* cần ví có tiền từ *Tự động giải phóng tiền ký quỹ*; *Gửi yêu cầu rút tiền* dùng tài khoản do *Đăng ký tài khoản nhận giải ngân* (cụm B4) tạo.

*Plan (lập 2026-11-28):* [`plan_vi_rut_tien_c9.md`](../../plan/2026-11-28/server-spring/plan_vi_rut_tien_c9.md) + [progress](../../plan/2026-11-28/server-spring/progress_vi_rut_tien_c9.md) — mã task `Ixx.yy`, 34 task + 8 task commit; nhánh xếp chồng `feature/c9-seller-wallet` → `c9-payouts`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

*Nền từ C3 (2026-11-30):* ví shop (`WalletPoster.debit`, hash HMAC) và sổ ngân hàng SePay đã có — rút tiền cài `BankTransferMatcher` cho `TRWD{id}`.

*Tiến độ (2026-12-06, Phụ trách **Khoa18062005**, nhánh `feature/c9`):* **3 / 3 🟡 Đang triển khai** — backend + test + web nối API thật xong, `./mvnw clean verify` + `npm run verify` xanh trên máy dự án 2026-12-06; chờ chạy thật (`docs/kiem-thu/kich-ban-2026-11-28-c9.md`). `V35__c9_withdrawals.sql`; `payment/wallet` — ví + sổ hợp nhất + CSV (`SellerWalletQuery`), tạo lệnh rút 🔁 🔐 giữ tiền (`WithdrawalService`, `WalletPoster.holdForWithdrawal / settleWithdrawal`, một lệnh mở / ví), duyệt chi / từ chối / xác nhận tay (`AdminWithdrawalController` đặt trong `payment`), SePay tiền ra `TRWD` tự hoàn tất (`WithdrawalTransferMatcher`), sổ cái `PAYOUT_SETTLE`, email `WITHDRAWAL_*` qua outbox C11, nhắc lệnh chưa xác nhận 09:00; cổng `PayoutAccountGuard` + `StepUpPrecondition(WITHDRAWAL)` đã cài. Test: `SellerWalletIT`, `WithdrawalRequestIT`, `WithdrawalConcurrencyIT`, `AdminWithdrawalIT`, `WithdrawalTransferMatcherIT`, `WithdrawalCodesTest`. Web cờ `seller-wallet`, `admin-withdrawals`.

### C10. Báo cáo (3 use case)
- Xem báo cáo doanh thu & Phân tích bán hàng (UC-VND-08)
- Dashboard doanh thu & ký quỹ toàn sàn (UC-ADM-06)
- Bật chế độ tạm nghỉ bán hàng của shop (UC-VND-19)

*Phụ thuộc:* đọc đơn / ký quỹ — viết code sớm được nhưng không có số liệu để kiểm; *Chế độ tạm nghỉ* chặn khi shop còn đơn đang xử lý.

*Plan (lập 2026-11-28):* [`plan_bao_cao_c10.md`](../../plan/2026-11-28/server-spring/plan_bao_cao_c10.md) + [progress](../../plan/2026-11-28/server-spring/progress_bao_cao_c10.md) — mã task `Qxx.yy`, 34 task + 8 task commit; nhánh xếp chồng `feature/c10-vacation` → `c10-seller-analytics` → `c10-admin-dashboard`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* theo `git config user.name` của người làm plan (không ghi tên cố định).

*Tiến độ (2026-12-06, Phụ trách **Thien211105**, nhánh xếp chồng `feature/c10-vacation` → `feature/c10-seller-analytics` → `feature/c10-admin-dashboard`):* **3 / 3 ✅ Đã triển khai** — đủ 5 lớp, chạy thật Playwright 2026-12-06 đạt (`docs/kiem-thu/kich-ban-2026-11-28-c10.md`). Chế độ nghỉ `PUT / DELETE /seller/vacation` (chặn khi còn đơn chưa bàn giao, checkout chặn, voucher shop ẩn, job tự mở lại); báo cáo shop `GET /seller/dashboard`, `/seller/analytics/*`; dashboard sàn `GET /admin/dashboard/*`, `/admin/queues`, sổ cái `GET /admin/ledger-entries` (+ xuất CSV). Báo cáo là read-model SQL (module `vendor` / `admin` không import `order` / `payment`), cache Redis 5 phút; đo với 10.000 đơn giả mọi câu < 5 ms nên không thêm chỉ mục. C10 chỉ **đọc** sổ cái, không đụng ví / rút tiền C9.

### C11. Email giao dịch (1 use case)
- Gửi email giao dịch tự động (UC-NOT-03)

*Phụ thuộc:* hạ tầng `EmailSender` đã có; nội dung email gắn với từng use case phát sự kiện (đặt hàng, thanh toán, hoàn tiền…).

*Plan (lập lại 2026-12-06 sau khi rà code — thay bản 2026-11-28):* [`plan_email_giao_dich_c11.md`](../../plan/2026-12-06/server-spring/plan_email_giao_dich_c11.md) + [progress](../../plan/2026-12-06/server-spring/progress_email_giao_dich_c11.md) — mã task `Jxx.yy`, 42 task + 14 task commit; nhánh `feature/c11-email-outbox`. Thứ tự / phụ thuộc / đồ thị module: [README ngày](../../plan/2026-11-28/README.md). *Phụ trách:* **Nghiêm Phú Đăng Quân** (`git config user.name` = `qu2nishere`).

*Hiện trạng (2026-12-06):* 🟡 — outbox kênh `EMAIL` (`V34`), gửi bất đồng bộ + gửi lại tối đa 3 lần, 11 mẫu mới, email đơn / thanh toán / hủy / trả hàng đã nối; email rút tiền đã nối ở C9 (2026-12-06); còn chạy thật (`docs/kiem-thu/kich-ban-2026-12-06-c11.md`).

## 7. ⚠️ Điểm chung dễ xung đột khi chạy nhiều plan song song

Use case độc lập về nghiệp vụ nhưng các nhánh vẫn sửa chung vài file — dễ **conflict khi merge**:

| File / chỗ | Vì sao đụng nhau | Cách tránh |
|---|---|---|
| `common/error/ErrorCode.java` + `web/src/shared/api/error-codes.ts` + khóa `errors.GNE-*` (`vi.json`, `en.json`) | Mỗi use case thêm mã lỗi | Ghi trước trong plan các mã sẽ thêm; merge `develop` thường xuyên |
| `common/storage/UploadPurpose.java` | Mỗi use case có ảnh thêm một purpose | Ghi rõ purpose trong plan |
| `common/audit/AuditAction.java` + `CHECK` của `system_logs` | Giá trị mới cần migration sửa `CHECK` | Chốt **số migration** (`V15`, `V16`…) theo thứ tự merge trước khi làm — hai nhánh cùng `V15` sẽ hỏng |
| `R__seed_demo.sql` | Nhiều cụm cần seed shop / sản phẩm | Một người giữ file seed, các plan gửi phần cần thêm |
| `docs/web-backend-handoff.md` | Nối web theo từng nhóm | Mỗi plan chỉ sửa dòng của nhóm mình |

## 8. Thứ tự đề xuất

1. **Song song ngay:** nhóm A (bắt đầu *Quản lý sổ địa chỉ giao hàng chuẩn GHN* và *Tra cứu nhật ký kiểm toán hệ thống*) + cụm **B1 Nhân viên & phân quyền** + cụm **B2 Danh mục sàn**.
2. **Tiếp theo:** **B3 Storefront đọc công khai** (trên seed — 6 / 7 đã xong 2026-11-21), **B4 Mở shop & KYC** (**7 / 7 ✅** 2026-11-25), **B6 Chat & realtime** (**4 / 4 ✅** 2026-11-27), **B5 Voucher** (**3 / 3 ✅** 2026-11-28 — C6 dùng được voucher đã có).
3. **Sau cùng:** nhóm C theo chuỗi C1 Đăng bán → C2 Giỏ → Checkout → C3 Thanh toán & ký quỹ → C4 Vận chuyển → C5 Sau giao hàng → C6 Khuyến mãi khi mua / C7 Đánh giá / C8 Trả hàng & hoàn tiền / C9 Ví & rút tiền → C10 Báo cáo, C11 Email giao dịch.