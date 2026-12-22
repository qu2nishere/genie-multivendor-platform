# PLAN SỬA TÀI LIỆU THEO POLICY 2.2

| | |
|---|---|
| **Ngày lập** | 2026-12-22 |
| **Nguồn chuẩn** | [Policy_Voucher_Commission_Escrow_Refund.md](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) (bản 2.2) · [Policy_Thanh_Toan_Toi_Thieu.md](../../../docs/Document/kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md) (bản 0.2) |
| **Theo dõi** | [progress_sua_tai_lieu_policy.md](./progress_sua_tai_lieu_policy.md) |
| **Plan đi kèm** | [plan_sua_code_policy.md](../code/plan_sua_code_policy.md) |
| **Phạm vi** | Tài liệu trong `docs/`, `CLAUDE.md`, `.env.example`, `scripts/seed/README.md`. Không sửa code |
| **Tổng** | 50 task, 7 giai đoạn, 4 PR |

Gốc đường dẫn tài liệu trong plan này là `docs/Document/`, trừ khi ghi khác. Số dòng đo tại commit `5984c500`; file đổi thì tìm lại theo tên mục hoặc câu trích.

## 1. Mục tiêu

1. Mọi tài liệu nói cùng một luật tiền với policy 2.2.
2. Mọi tài liệu dùng cùng một bộ thuật ngữ: tiếng Anh, lần đầu có nghĩa tiếng Việt trong ngoặc.
3. Người đọc phân biệt được luật nào đã chạy, luật nào chưa làm.

## 2. Quy tắc khi sửa

| # | Quy tắc |
|---|---|
| R1 | Policy là nguồn chuẩn. Tài liệu khác chỉ tóm tắt và dẫn link, không chép lại toàn bộ luật |
| R2 | Luật chưa có trong code thì ghi **[Chưa làm]** kèm mã task code, ví dụ `[Chưa làm, P04]`. Code xong thì gỡ nhãn trong cùng PR code |
| R3 | Không đổi tên bảng, cột, enum, mã use case, tên use case (NFR-12). `CO_SPONSOR`, `platform_share_percent` giữ trong ENTITY.md, ghi "không dùng nữa" |
| R4 | `ENTITY.md` sửa **trước** migration tương ứng |
| R5 | Báo cáo lịch sử (`BAO_CAO_DOI_CHIEU_GIAO_DIEN.md`, plan cũ) không viết lại, chỉ thêm ghi chú trỏ về policy |
| R6 | Sửa API_SPEC, SRS, ENTITY thì thêm dòng lịch sử phiên bản |
| R7 | Mỗi PR chỉ chứa tài liệu, trừ trường hợp gỡ nhãn ở R2 |

### 2.1. Bảng thuật ngữ dùng chung

Lần đầu trong mỗi tài liệu viết `Escrow (ký quỹ)`, các lần sau viết `Escrow`. Câu giải thích vẫn viết tiếng Việt.

| Dùng | Thay cho |
|---|---|
| Escrow (ký quỹ) | ký quỹ, giữ tiền đảm bảo |
| Release (giải ngân) · Payout (rút tiền) | giải ngân · chi trả, rút ví |
| Commission (hoa hồng) · Commission Revenue (doanh thu hoa hồng) | hoa hồng |
| Gross Amount (tiền hàng của shop) · Net Amount (tiền shop thực nhận) | doanh thu tịnh, tiền gộp, tiền ròng |
| Subtotal (tiền gốc) · Grand Total (tổng khách trả) | tạm tính, tổng tiền |
| Shop Voucher · Platform Voucher · Freeship Voucher | voucher shop · voucher sàn · mã freeship |
| Freeship Threshold (ngưỡng miễn ship của shop) · Seller-paid Shipping (người bán trả ship) | ngưỡng freeship · người bán trả ship |
| Refund (hoàn tiền) · Partial Refund (hoàn một phần) | hoàn tiền · trả một phần |
| Outbound Fee (ship chiều đi) · Return Fee (ship chiều về) | ship đi · ship về |
| Ledger (sổ cái) · Ledger Entry (bút toán) · Debit / Credit (ghi nợ / ghi có) | sổ cái · bút toán · Nợ / Có |
| Vendor Wallet (ví shop) · Vendor Receivable (phải thu shop) | ví shop · công nợ shop |
| Reconciliation (đối soát) · Checkout Session (phiên đặt hàng) · Sub-order (đơn con) | đối soát · phiên · đơn con |

**Không đổi:** "Điểm Genie", "Chính hãng" (tên thương hiệu); tên enum và field; tên use case; chữ hiển thị cho khách trên web (khách đọc tiếng Việt, xem P08 của plan code).

## 3. Chỗ đang sai so với policy

| # | Tài liệu đang nói | Policy | Task |
|---|---|---|---|
| S1 | Shop tạo được voucher `FREESHIP` (API_SPEC 296, 815, 2056; UC-PRO-01) | Cấm | T02.04, T02.08, T03.04 |
| S2 | Có đồng tài trợ `CO_SPONSOR` (SRS 276, LLD 799, ENTITY 2745, 8272) | Sàn chịu 100% | T01.03, T01.04, T03.05, T04.01 |
| S3 | Phần dư làm tròn cộng vào **dòng cuối** (LLD, API_SPEC 1285, ENTITY 4264, 4285, 8321, implement 802) | Cộng vào dòng có số tiền còn lại **lớn nhất**. ENTITY 4188 đã đúng, nên file đang tự mâu thuẫn | T01.03, T02.03, T04.02, T05.02 |
| S4 | "Giá trị tối thiểu sau giảm 1.000đ", không nói rõ tính trên gì (BRD 162, LLD 9.3) | Tiền hàng cả Checkout Session, không gồm ship; khác mức 5.000đ của VNPay | T01.01, T01.03 |
| S5 | Công thức 3 tầng bỏ sót bước shop tự miễn ship (LLD 9.3, HLD 220, SRS 278) | Là bước 1, tính trên Subtotal trước voucher | T01.02 đến T01.05 |
| S6 | Net Amount không trừ ship shop chịu (LLD 9.4) | Có trừ | T01.03 |
| S7 | Hệ thống tự chọn hãng rẻ nhất (LLD 9.5, SRS 270) | Khách chọn; mặc định GHN | T01.03, T01.04, T03.03 |
| S8 | Chưa nói ai chịu ship khi trả hàng (SRS 295, UC-SUP-04) | Bên có lỗi chịu | T01.04, T03.07 |
| S9 | UC-SUP-04 thu hồi tiền từ ví sau Release (dòng 2459) | Bản TLCN không nhận yêu cầu sau Release | T03.07 |
| S10 | Không có mức tối thiểu của VNPay (UC-PAY-01, API 6.8, 6.10, 6.12) | Dưới 5.000đ thì khóa | T02.03, T02.05, T03.06 |
| S11 | Trang chính sách trên web (`policies.data.ts`) nói "tuyệt đối không hỗ trợ COD", shop phản hồi 24 giờ, VNPay 3 đến 5 ngày | Có COD, 48 giờ, 3 đến 15 ngày làm việc | Thuộc code: P08.04 |

## 4. Công việc

### T00. Chuẩn bị

- **T00.01** Chốt các quyết định Q1 đến Q6 trong plan code mục 3. Q1, Q3, Q4 ảnh hưởng trực tiếp câu chữ của T01 đến T04.
- **T00.02** Cập nhật policy theo kết quả T00.01, tăng phiên bản, gỡ ghi chú "đang chờ chốt" ở mục 5.2.
- **T00.03** Tạo nhánh `docs/policy-spec-alignment` từ `develop` mới nhất. Quét lại bằng lệnh ở mục 6 để bắt nội dung mới phát sinh.

### T01. Tài liệu tổng thể (PR 1)

- **T01.01 `document/BRD.md`**: dòng 113 (chi phí sàn chịu: thêm ship lỗi hãng, giao thất bại, phần ship vượt mức shop chịu), 162 (S4, thêm bước shop tự miễn ship), 164 và 165 (Release; ai chịu ship khi trả hàng).
- **T01.02 `document/PRD.md`** dòng 118: tách "Freeship Threshold của shop" khỏi "voucher freeship". **`document/HLD.md`** dòng 220: thêm bước 1, dẫn link policy.
- **T01.03 `document/LLD.md`**:
  - 9.3 (792 đến 800): viết lại đủ 6 bước; trần 85% cắt Platform Voucher trước rồi tới Shop Voucher; Price Floor 1.000đ; phần dư vào dòng lớn nhất; bỏ đồng tài trợ; Freeship Voucher có phạm vi shop.
  - 9.4 (801 đến 807): thêm ship shop chịu vào công thức Net Amount, thêm Vendor Receivable.
  - 9.5 (808 đến 810): khách chọn hãng, mặc định GHN.
  - 6 (dòng 303) và 10 (cron): thêm hạn 48 giờ của `RETURNED_AWAITING_ACTION`.
- **T01.04 `document/SRS.md`**: FR-LOG-03 (270), FR-PRO-01 đến 04 (275 đến 278), FR-SUP-04 (295). Thêm yêu cầu mức tối thiểu theo phương thức thanh toán vào nhóm FR-PAY.
- **T01.05 `document/Document_Vi.md`**: đồng bộ nguyên văn các mục vừa sửa ở SRS, HLD, LLD (238, 240, 428, danh mục lỗi quanh 1128).
- **T01.06** Đối chiếu chéo: FR trong SRS và Document_Vi giống nhau từng câu.

### T02. `document/API_SPEC.md` (PR 2)

- **T02.01** Lịch sử phiên bản: thêm bản 1.20, liệt kê endpoint thay đổi.
- **T02.02** Mục dòng 1139 `shipping-policies`: `free_ship_threshold` trả giá trị thật (hiện luôn `null` do PR #154).
- **T02.03** 6.8 (1239 đến 1297): thứ tự 6 bước; phần dư vào dòng lớn nhất; thêm `payment_methods[]` gồm `method, is_available, reason, min_amount, coin_reduction_needed`; ghi rõ `is_free_shipping_by_shop` và cách tính khi khách đổi hãng.
- **T02.04** 6.9 và dòng 296, 815: bỏ câu về voucher shop miễn ship; thêm lý do `SHOP_ALREADY_FREESHIP` và `SHOP_NOT_IN_SCOPE` cho Freeship Voucher.
- **T02.05** 6.10 (1314), 6.12 (1387): lỗi `422 GNE-PAY-4221`, `details {method, amount, min_amount}`.
- **T02.06** 7.4a và 7.5 (1522 đến 1560), 1787: ai chịu ship giao lại; Refund chỉ gồm Điểm.
- **T02.07** 1908 đến 1959: `shipping_payer` là field có hiệu lực thật, có trong phản hồi và request sửa.
- **T02.08** 10.7 (2021 đến 2060): `discount_type` của voucher shop chỉ còn `PERCENTAGE, FIXED_AMOUNT`. 10.11 (2220): ngưỡng freeship của shop, validate `≥ 0`, `null` là tắt.
- **T02.09** 11.4 (2476 đến 2530): `at_fault_party`, `return_shipping_fee`, `shop_charge`, phần thu từ Escrow / Vendor Wallet / Vendor Receivable.
- **T02.10** 11.9 (2620): `event_type` và `account` mới. 11.14 (2789 đến 2824): bỏ `CO_SPONSOR` ở request; `max_discount` bắt buộc khi `FREESHIP`; thêm `vendor_scope`, `vendor_ids`, `excluded_vendor_ids`.
- **T02.11** Ví shop: thêm khoản nợ và loại giao dịch mới. Mục 14 (màn → API), 15 (mã lỗi), 16 (enum) cập nhật theo.

### T03. `diagrams/UseCaseDiagram/Usecase.md` (PR 3)

- **T03.01** UC-ORD-04, UC-ORD-06 (1074): bước shop tự miễn ship, đổi hãng, kiện trộn theo Q1.
- **T03.02** UC-ORD-07: Price Floor, chặn phương thức dưới mức tối thiểu trước khi giữ hàng.
- **T03.03** UC-LOG-02, 03, 15 (1832 đến 1861): khách chọn hãng; giao lại hoặc kết thúc trong 48 giờ, ai chịu ship.
- **T03.04** UC-PRO-01 (1905 đến 1920): bỏ loại freeship; thêm luồng lỗi khi shop gửi `FREESHIP`.
- **T03.05** UC-PRO-02 (1934 đến 1949): bỏ đồng tài trợ, thêm phạm vi shop, bắt buộc Max Discount. UC-PRO-04 (1984 đến 2005): 6 bước; chọn bộ mã tốt nhất tính cả ship.
- **T03.06** UC-PAY-01 (1297): nhánh dưới 5.000đ; đơn 0đ là nhánh phòng vệ. UC-PAY-05, 06, 07: ship shop chịu, Vendor Receivable.
- **T03.07** UC-SUP-01 đến 04: bên có lỗi, Return Fee, thứ tự thu; dòng 2459 chuyển thành "mở rộng DATN".
- **T03.08** UC-VND-21 (1734), UC-CAT-05, UC-CAT-09: nhãn Freeship tính từ ba nguồn; Freeship Threshold; Seller-paid Shipping.
- **T03.09** `UML_UseCase_PlantUML.md`, `Genie_UseCase_UML25.xmi`: chỉ kiểm tra. Không thêm hay bớt use case nên dự kiến không đổi.

### T04. Dữ liệu và sơ đồ lớp (PR 4, phải merge trước migration)

- **T04.01 `ENTITY.md`** voucher (2745, 2822 đến 2931, 7305, 8272 đến 8278): `CO_SPONSOR` ghi "không dùng nữa"; thêm bảng `voucher_vendors`, `voucher_excluded_vendors`.
- **T04.02 `ENTITY.md`** đơn hàng (4264, 4285, 8321): sửa "dòng cuối" thành "dòng còn lại lớn nhất" cho khớp 4188.
- **T04.03 `ENTITY.md`** tiền (4887, 5354 đến 5390, 7347): thêm `LedgerAccount.VENDOR_RECEIVABLE`, loại sự kiện và giao dịch ví mới, bảng `vendor_debts`.
- **T04.04 `ENTITY.md`** trả hàng (5939 đến 5958): cột bên có lỗi và phí ship trên `refund_requests`. Dòng 5673 đến 5703 (`freeshipThreshold`) **đang đúng, giữ nguyên**.
- **T04.05 `GIAI_NGHIA_ENTITY.md`**: 770, 787, 788, 1136, 1274 và phần cho bảng, cột mới.
- **T04.06 `java-code/`**: `Diagram03` (39, 123 và quan hệ shop), `Diagram05` (nợ shop, tài khoản sổ), `Diagram06` (refund). `Diagram06` 175 đến 182 giữ nguyên.
- **T04.07** Số bảng "65" ở đầu tài liệu và `CLAUDE.md`: đếm lại sau khi thêm bảng, sửa đồng loạt.

### T05. Kiến thức và báo cáo (PR 4)

- **T05.01 `BAO_CAO_KIEN_THUC_KINH_DOANH_KINH_TE_v1.0.md`**: 35, 126, 133 đến 156.
- **T05.02 `implement.md`**: 677 đến 694, 802.
- **T05.03 `BAO_CAO_HE_THONG_CHINH_SACH_HOP_DONG_PHAP_LY_v1.0.md`** phần 4, 5, 8, 12: quyền tự miễn ship, ai chịu ship, khấu trừ nợ vào ví. Phần 12 cần câu cho phép sàn trừ tiền shop.
- **T05.04 `Kien_Thuc_Can_Nam.md`** 272, 326: câu trả lời bảo vệ theo luật mới; thêm câu "vì sao cấm voucher freeship của shop".
- **T05.05 `TECH_STACK_VA_QUY_UOC.md`** mục 12: thêm dòng 24 (cấm voucher freeship shop, bỏ đồng tài trợ) và 25 (Price Floor, Min Amount), dẫn link policy.
- **T05.06** `BAO_CAO_DOI_CHIEU_GIAO_DIEN.md` (319, 394, 886 đến 943) và `BAO_CAO_UC_DOC_LAP.md` (159): thêm ghi chú theo R5.
- **T05.07 `CHECKLIST_TIEN_DO_UC.md`**: UC-PRO-01, 02, 04 và UC-VND-21, UC-CAT-09 chuyển về "đang triển khai" ở lớp bị thiếu, ghi mã task code. Đồng bộ `Quản Lý UseCase.xlsx`.

### T06. Kiểm thử, cấu hình, hướng dẫn (đi cùng PR code tương ứng)

- **T06.01** `docs/kiem-thu/kich-ban-2026-11-26-voucher.md`: TC-VCH-02, 07 bỏ `TECHSHIP25`, thêm ca "shop gửi FREESHIP bị từ chối".
- **T06.02** `docs/kiem-thu/kich-ban-2026-11-28-c6.md`: TC-C6-06 (80% chưa chạm trần, thêm ca Shop Voucher một mình vượt 85%), TC-C6-07, TC-C6-10 (900 Điểm, hàng 1.000đ: Price Floor chặn dùng Điểm).
- **T06.03** `docs/kiem-thu/kich-ban-2026-11-26-c2.md`: TC-C2-08 khôi phục Freeship Threshold. Kịch bản c3, c4, c8: thêm ca sổ sách, giao lại, Return Fee.
- **T06.04** Kịch bản mới `docs/kiem-thu/kich-ban-policy-2-2.md` từ bài D1 đến K8 của policy.
- **T06.05** `docs/api-tests/vouchers.http`, `checkout-promotions.http`, `refunds.http`; xuất lại `docs/openapi` nếu nhóm đang dùng thư mục này.
- **T06.06** `docs/cau-hinh-moi-truong.md`, `.env.example`: `VNPAY_MIN_AMOUNT`, `VIETQR_MIN_AMOUNT`, `CHECKOUT_MIN_NET_GOODS`.
- **T06.07** `scripts/seed/README.md`; `docs/web-backend-handoff.md`; `CLAUDE.md` (hiện ghi migration tiếp theo là `V36`, thực tế là `V38`; thêm policy vào bảng tra cứu và mục bẫy).

## 5. Thứ tự và phụ thuộc

| PR | Nội dung | Điều kiện | Tiêu đề PR gợi ý |
|---|---|---|---|
| 1 | T00.02, T01 | Chốt Q1 đến Q6 | `docs(promotion): align brd srs hld and lld with money policy` |
| 2 | T02 | PR 1 | `docs(api): align checkout voucher and refund specs with money policy` |
| 3 | T03 | PR 1 | `docs(order): align use cases with money policy` |
| 4 | T04, T05 | PR 1, trước migration đầu tiên của plan code | `docs(db): align entity docs and reports with money policy` |
| Theo code | T06 | Cùng PR code | theo PR code |

PR 2, 3, 4 làm song song được. P01 của plan code (khôi phục phần PR #154 đã tắt) **không phải chờ** PR tài liệu nào, vì ENTITY.md và API_SPEC đang mô tả đúng.

## 6. Tiêu chí hoàn thành

Chạy từ gốc repo, đọc từng kết quả còn lại và giải thích được vì sao giữ:

```bash
# thuật ngữ cũ và luật cũ
grep -rnE "đồng tài trợ|CO_SPONSOR" docs --include=*.md
grep -rnE "dòng cuối" docs --include=*.md
grep -rniE "voucher shop.*(freeship|miễn phí ship)" docs --include=*.md
grep -rnE "TECHSHIP25|24 giờ để phản hồi" docs web/src
# mã task còn treo
grep -rnE "\[Chưa làm" docs/Document
```

- [ ] 11 điểm sai ở mục 3 đều đã xử lý.
- [ ] Mọi link nội bộ và link mục lục mở đúng.
- [ ] Ví dụ số trong tài liệu khớp lời giải của policy.
- [ ] SRS, Document_Vi, Usecase, API_SPEC trả lời giống nhau cho cùng câu hỏi: ai chịu ship, dư làm tròn vào đâu, VNPay từ bao nhiêu.
- [ ] Một thành viên không viết tài liệu đọc lại và giải đúng bài D1 đến D4.

## 7. Rủi ro

| Rủi ro | Cách tránh |
|---|---|
| Thay thuật ngữ hàng loạt làm hỏng tên enum, link mục lục, tên use case | Sửa tay từng mục, không replace toàn repo; kiểm link sau mỗi PR |
| Tài liệu đi trước code, người đọc tưởng đã chạy | Nhãn `[Chưa làm, Pxx]` theo R2 |
| Hai người cùng sửa `ENTITY.md`, `API_SPEC.md` | Mỗi file một người giữ tại một thời điểm, ghi ở cột Phụ trách của progress |
| File `.xlsx` không so sánh được bằng git | Sửa sau cùng, một người làm, ghi các ô đã đổi vào nhật ký |
