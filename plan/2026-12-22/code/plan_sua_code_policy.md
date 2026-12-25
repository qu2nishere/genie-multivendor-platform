# PLAN SỬA CODE THEO POLICY 2.2

| | |
|---|---|
| **Ngày lập** | 2026-12-22 |
| **Nguồn chuẩn** | [Policy_Voucher_Commission_Escrow_Refund.md](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) (bản 2.2) · [Policy_Thanh_Toan_Toi_Thieu.md](../../../docs/Document/kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md) (bản 0.2) |
| **Theo dõi** | [progress_sua_code_policy.md](./progress_sua_code_policy.md) |
| **Plan đi kèm** | [plan_sua_tai_lieu_policy.md](../docs/plan_sua_tai_lieu_policy.md) |
| **Phạm vi** | CSDL, backend `server-spring`, giao diện `web`, seed, test |
| **Tổng** | 69 task, 10 giai đoạn, 10 PR |

Viết tắt đường dẫn: `BE/` = `server-spring/src/main/java/com/genie/` · `BT/` = `server-spring/src/test/java/com/genie/` · `DB/` = `server-spring/src/main/resources/db/` · `FE/` = `web/src/features/`.

## 1. Tóm tắt

| Giai đoạn | Nội dung | Policy mục 14 | Ưu tiên |
|---|---|---|---|
| P01 | Khôi phục Freeship Threshold và Seller-paid Shipping | 11, 12 | **Làm ngay** |
| P02 | Cấm voucher freeship của shop, bỏ đồng tài trợ, bắt buộc Max Discount | 3, 4, 5 | Cao |
| P03 | Tính giảm giá: trần 85%, Price Floor 1.000đ, chọn bộ mã tốt nhất | 2, 6, 9 | Cao |
| P04 | Mức tối thiểu VNPay 5.000đ | 1 | Cao |
| P05 | Freeship Voucher chọn hoặc loại trừ shop | 10 | Trung bình |
| P06 | Ghi sổ đúng phí ship: hủy đơn, giao thất bại, phần vượt | 7, 13 và nửa sau 8 | Cao |
| P07 | Trả hàng: ai có lỗi người đó chịu ship, nợ shop | 8, 14, 15 | Cao, lớn nhất |
| P08 | Đồng bộ giao diện và nội dung chính sách cho khách | | Trung bình |
| P09 | Seed và dữ liệu mẫu | 4 | Theo P02, P05 |
| P10 | Nghiệm thu bằng bài D1 đến K8 | | Cuối |

## 2. Kết quả kiểm tra PR #154

Yêu cầu của nhóm: bỏ **voucher freeship của shop**, giữ hai cách shop tự miễn ship. PR #154 (`67934411`, commit chính `67716547`) làm ngược lại. Code có comment "Tạm tắt … (phần mở rộng sau này)", nên đây là hiểu khác phạm vi, không phải lỗi gõ.

| Thứ | Yêu cầu | Hiện trạng sau PR #154 |
|---|---|---|
| Voucher freeship của shop | Bỏ | **Vẫn còn đủ:** tạo được ở API và form, `StackingEngine` vẫn tính, seed `TECHSHIP25` vẫn có |
| Freeship Threshold | Giữ | **Bị tắt:** `ShippingFeeQuoter` không xét; form cài đặt bị gỡ |
| Seller-paid Shipping | Giữ | **Bị tắt:** `ProductWriteService` luôn lưu `BUYER`; ô chọn bị gỡ |
| Nhãn và bộ lọc Freeship | Tính cả ba nguồn | Chỉ còn xét Freeship Voucher của sàn |

**Đang làm mất dữ liệu, nên P01 phải đi trước:**

- Shop bấm lưu trang Cài đặt vận chuyển, dù chỉ đổi hãng, thì `freeship_threshold` thành `NULL`.
- Shop sửa một sản phẩm bất kỳ thì `shipping_payer` thành `BUYER`.

Giá trị đã mất không khôi phục được bằng migration; môi trường dev nạp lại seed, dữ liệu thật thì shop phải cài lại.

**Không revert cả PR.** Giữ lại: phí GHTK thật, chọn hãng, điều kiện voucher sàn trong nhãn Freeship, sửa giao diện ví, chặn đếm khung hết hạn.

## 3. Quyết định cần chốt trước

| # | Câu hỏi | Lựa chọn | Đề xuất | Chặn |
|---|---|---|---|---|
| **Q1** | Kiện có cả món Seller-paid và món thường thì khách trả bao nhiêu? | A. Mọi món phải là Seller-paid mới miễn (policy hiện ghi). B. Khách chỉ trả phí tính riêng cho phần món thường, shop bù chênh (code trước PR #154) | **B**: shop đã hứa miễn ship cho món đó, thêm một món khác không nên làm mất lời hứa; code và test đã có sẵn. Chọn B thì sửa policy 5.2 | P01.02 |
| **Q2** | Shop tự miễn ship, khách chọn hãng đắt hơn thì ai trả chênh? | A. Shop chịu trọn mọi hãng. B. Khách trả phần chênh so với hãng mặc định | **A** như code cũ. Shop kiểm soát bằng cách tắt hãng đắt; vẫn có trần bằng số tiền sau Commission | P01.02 |
| **Q3** | Lưu nợ shop ở đâu? | A. Bảng `vendor_debts`. B. Cho Vendor Wallet âm | **A**: policy cấm ví âm; bảng riêng truy được nguồn từng khoản | P07 |
| **Q4** | Lý do lỗi hãng nhưng shop đồng ý hoặc im lặng quá 48 giờ? | A. Tự coi là lỗi hãng, sàn trả. B. Chuyển nhân viên sàn xác nhận trước khi sàn trả | **B**: tránh khách và shop thông đồng rút tiền sàn. Khách vẫn chỉ chờ thêm một bước duyệt | P07.03 |
| **Q5** | Mức tối thiểu của VietQR? | 1.000đ hoặc theo kết quả thử | Chuyển khoản thử 1.000đ qua SePay rồi chốt; để trong cấu hình | P04.01 |
| **Q6** | Freeship Voucher đang có mà bỏ trống Max Discount? | A. Đặt 30.000đ. B. Tắt voucher | **B**: không tự đổi điều kiện mã đã phát hành; Admin sửa rồi bật lại | P02.05 |

## 4. Nguyên tắc

1. **Chỉ thêm, không xóa tên** (NFR-12): giữ enum `CO_SPONSOR`, cột `platform_share_percent`, `VoucherType.SHOP` kèm `DiscountType.FREESHIP` để đọc đơn cũ. Chặn ở đường ghi.
2. **Không tính lại đơn cũ.** Số đã chụp trong `order_items`, `orders`, `order_discounts` giữ nguyên.
3. **Migration mới từ `V38`**, không sửa migration đã merge. Số `V38` đến `V40` dưới đây là dự kiến; lấy số trống kế tiếp lúc làm.
4. **Sửa `ENTITY.md` trước migration** (T04 của plan tài liệu).
5. Mọi thay đổi ví đi qua `WalletPoster`, mọi bút toán qua `LedgerPoster` với tổng Debit = tổng Credit, trong transaction chính.
6. Mỗi giai đoạn một nhánh, một PR; PR tiền phải có test tiền.
7. Mock của web tính giống server. Sửa luật ở server thì sửa `*.mock.ts` và `pricing.rules.ts` cùng PR.

## 5. Công việc

### P01. Khôi phục phần shop tự miễn ship

Nhánh `bugfix/restore-shop-funded-shipping` · PR `fix(shipping): restore shop freeship threshold and seller paid shipping`

- **P01.01 Chốt Q1, Q2.** Trong lúc chờ, có thể tách P01.03 và P01.04 làm trước để ngừng mất dữ liệu.
- **P01.02 `BE/shipping/fee/application/ShippingFeeQuoter.java`** (đoạn quanh dòng 58 đến 100): lấy lại `threshold(cfg)`, `freeByShop`, nhánh phí khách bằng 0 và `buyerOnly` (nếu Q1 = B). Mẫu: `git show 67716547^:server-spring/src/main/java/com/genie/shipping/fee/application/ShippingFeeQuoter.java`. Giữ phần GHTK và chọn hãng mới hơn. Điều kiện ngưỡng so trên Subtotal của shop, trước voucher.
- **P01.03 Lưu cài đặt:** `BE/shipping/fee/application/VendorShippingSettingsAdapter.java`, `BE/vendor/settings/application/ShopSettingsService.java`: đọc và lưu ngưỡng thật, validate `≥ 0`, tắt thì lưu `NULL`.
- **P01.04 Sản phẩm:** `BE/catalog/product/application/ProductWriteService.java` (quanh dòng 314): nhận `shipping_payer`; request không gửi field thì **giữ giá trị cũ**, không ép `BUYER`.
- **P01.05 Nhãn và bộ lọc Freeship:** `BE/catalog/product/application/ProductCardAssembler.java`, `BE/catalog/search/application/ProductSearchSqlBuilder.java`: điều kiện = Seller-paid **hoặc** một mình sản phẩm đạt Freeship Threshold của shop **hoặc** có Freeship Voucher phù hợp. Dùng một biểu thức SQL chung cho cả hai nơi.
- **P01.06 Giao diện shop:** `FE/seller-settings/ui/SettingsPage.tsx` (công tắc và ô "miễn phí từ"), `FE/seller-products/ui/editor/SaleSections.tsx` (người trả ship). Khóa i18n `seller-settings.shipping.free*`, `seller-products.shipping.*` vẫn còn. Thêm cảnh báo: "Phí ship trừ vào tiền bạn nhận" và cảnh báo hàng rẻ (bài K7).
- **P01.07 Giao diện Admin và khách:** `FE/admin-moderation/ui/ProductModerationDetail.tsx` (dòng người trả ship); kiểm tra `FE/checkout/ui/ShopOrderCard.tsx`, `FE/cart/ui/CartPage.tsx`, `FE/checkout/domain/shipping.rules.ts` hiển thị "Shop miễn phí vận chuyển" và "mua thêm X để miễn ship".
- **P01.08 Test:** đảo lại các ca bị PR #154 đổi kỳ vọng ở `BT/shipping/fee/application/ShippingFeeQuoterTest`, `BT/order/checkout/CheckoutPreviewIT`, `BT/vendor/ShopSettingsIT`, `BT/catalog/search/{FacetIT,ProductSearchIT}`, `ProductSearchSqlBuilderTest`. Thêm: đổi hãng giữ nguyên ngưỡng sau khi lưu; sửa tên sản phẩm giữ nguyên `SELLER`; ngưỡng đúng bằng và thiếu 1đ; mỗi hãng khi shop miễn ship.

**Xong khi:** bài D2 ra 290.000 / 245.500 / +14.500 và K7 ra 20.000 / 0 / −10.000 trên API xem trước cùng Escrow.

### P02. Luật tạo voucher

Nhánh `feature/voucher-funding-rules` · PR `feat(promotion): forbid shop freeship vouchers and co sponsoring`

- **P02.01 `BE/promotion/voucher/application/VoucherInputValidator.java`** (dòng 98 và 168): `Kind.SHOP` gửi `FREESHIP` → `422 GNE-VAL-4220`, field `discount_type`; `funded_by = CO_SPONSOR` → 422; `FREESHIP` của sàn bắt buộc `max_discount ≥ 1.000`.
- **P02.02** `BE/promotion/voucher/domain/Voucher.java`: factory chặn cùng luật. Vẫn đọc và tắt được voucher cũ; sao chép hoặc bật lại voucher cũ sai luật thì từ chối.
- **P02.03** `BE/promotion/stacking/application/StackingEngine.java`, `CandidateLoader.java`: không nạp voucher shop loại freeship; bỏ `shopFreeship` sau khi chắc không còn đường gọi. Khách còn mã cũ trong ví thấy lý do "Voucher đã ngừng áp dụng".
- **P02.04** API và mô tả: `AdminVoucherController` (dòng 64), `VoucherAdminViews`, `VoucherTitles`, `VoucherWalletService` (dòng 133 đến 139), `PublicVoucherService`. Phản hồi cũ vẫn có field `funded_by`, luôn là `PLATFORM` với voucher sàn mới.
- **P02.05 Migration `V38__voucher_funding_rules.sql`:** tắt voucher `SHOP` + `FREESHIP` đang bật; chuyển `CO_SPONSOR` → `PLATFORM`, `platform_share_percent = NULL`; xử lý Freeship Voucher thiếu trần theo Q6. Không đụng `order_discounts`. Xóa cache voucher sau khi chạy.
- **P02.06 Form voucher:** `FE/seller-promotions/ui/VoucherFormModal.tsx` (dòng 35, 256), `domain/promo.schema.ts`, `promo.types.ts`, `infrastructure/promo.api.ts`, `ui/PromoPage.tsx`: form shop không có lựa chọn Freeship; form sàn (dùng chung) có ô Max Discount bắt buộc khi chọn Freeship; bỏ ô đồng tài trợ. `FE/admin-marketing/ui/PlatformVouchersPage.tsx`, mapper, mock, i18n vi và en.
- **P02.07 Test:** `VoucherInputValidatorTest`, `VoucherTest`, `SellerVoucherIT`, `AdminVoucherIT`, `VoucherWalletIT`, `StackingEngineTest`; web `promo.rules.test.ts`, `voucher.api-mapper.test.ts`.

**Xong khi:** gọi thẳng API tạo voucher freeship bằng tài khoản shop bị từ chối; đơn cũ có mã đó vẫn mở xem và Refund được.

### P03. Bộ máy tính giảm giá

Nhánh `feature/stacking-caps-and-best-combo` · PR `feat(promotion): apply stacking caps price floor and best combo`

- **P03.01** Trần 85% theo từng dòng áp cho cả Shop Voucher; tổng vượt thì cắt Platform Voucher trước. Sửa trong `StackingEngine.evaluate`, đặt `capped = true` cho cả hai trường hợp.
- **P03.02 Price Floor:** tiền hàng sau voucher và Điểm của cả Checkout Session `≥ min(1.000đ, Subtotal)`. Cắt theo thứ tự Điểm → Platform Voucher → Shop Voucher, **cắt trước rồi mới chia xuống dòng**. Cấu hình `genie.checkout.min-net-goods`.
- **P03.03 Freeship Voucher:** shop đã tự miễn ship thì loại khỏi cả tổng xét Min Order Value lẫn phần chia. Lý do bỏ mã mới: `SHOP_ALREADY_FREESHIP`.
- **P03.04 `best()`:** chọn bộ Shop × Platform × Freeship có tổng giảm lớn nhất tính cả ship. Hiện chọn Shop Voucher độc lập nên sai ở bài D3 câu b. Mỗi shop xét tối đa 5 mã cộng "không dùng". Giỏ nhiều shop phải giới hạn: cải thiện lần lượt từng shop tới khi không tăng nữa, đo thời gian với 10 shop. Kết quả hòa thì chọn ít mã sàn hơn, rồi ID nhỏ hơn.
- **P03.05** `VoucherPickerService`, `VoucherEligibility`: danh sách gợi ý và số tiền hiển thị khớp kết quả `evaluate`.
- **P03.06** Web mock: `FE/promotions/domain/pricing.rules.ts`, `infrastructure/voucher.mock.ts`, `ui/VoucherPicker.tsx`; hiện lý do khi mã bị cắt.
- **P03.07 Test:** `StackingEngineTest` thêm D3, D4, K1, K2, K3 và test ngẫu nhiên: tổng chia = tổng giảm, không dòng nào âm, không vượt 85%. `CheckoutPromotionIT`, `pricing.rules.test.ts`.

**Xong khi:** K3 khớp từng dòng, tổng khách trả 2.220.000đ, sàn lỗ 67.950đ.

### P04. Mức tối thiểu theo phương thức thanh toán

Nhánh `feature/payment-min-amount` · PR `feat(payment): enforce minimum amount per payment method`

- **P04.01** Cấu hình `VNPAY_MIN_AMOUNT` (5000), `VIETQR_MIN_AMOUNT` (Q5) trong `PaymentProperties`, `application.yml`, `.env.example`.
- **P04.02** `PAYMENT_AMOUNT_BELOW_MIN("GNE-PAY-4221", 422)` ở `ErrorCode.java`; thêm `web/src/shared/api/error-codes.ts` và khóa `errors.GNE-PAY-4221` vi, en.
- **P04.03** `order` cần biết mức tối thiểu của `payment`: đặt cổng ở `BE/order/checkout/application/CheckoutPorts`, `payment` cài đặt, đúng chiều phụ thuộc hiện có (`ModuleBoundaryTest`).
- **P04.04** `CheckoutService.doPlace`: kiểm **trước** khi giữ hàng, trừ voucher, trừ Điểm. `CheckoutPaymentService.switchMethod`: kiểm trước khi hủy giao dịch đang chờ.
- **P04.05** API 6.8 trả `payment_methods[]` gồm `coin_reduction_needed`.
- **P04.06** Web: `PaymentMethodList` trong `FE/checkout/ui/CheckoutSections.tsx` (dòng 188) nhận trạng thái khóa và lý do; `CheckoutPage.tsx` (53, 309) bỏ chọn VNPay khi tụt dưới mức, không tự chuyển COD; nút "Dùng bớt X Điểm"; màn thanh toán lại dùng cùng luật.
- **P04.07 Test:** 4.999 và 5.000; gọi thẳng API không để lại phiên, giữ hàng, lượt voucher hay Điểm bị trừ; nhiều shop xét tổng; đổi phương thức; web test trạng thái khóa.

**Xong khi:** D4 câu a khóa VNPay, câu b mở lại sau khi bớt 2.000 Điểm.

### P05. Freeship Voucher theo phạm vi shop

Nhánh `feature/freeship-vendor-scope` · PR `feat(promotion): scope platform freeship vouchers by vendor`

- **P05.01 Migration `V39__voucher_vendor_scope.sql`:** `voucher_vendors(voucher_id, vendor_id, created_at)` và `voucher_excluded_vendors`, khóa chính kép, FK tới `vouchers`, `users`, index theo `vendor_id`. `vendor_id` là `users.id` của chủ shop, **không** phải `vendor_profiles.id`.
- **P05.02** Quan hệ và nạp dữ liệu: `Voucher.java`, `VoucherDraft`, `VoucherManagementService`, `CandidateLoader`, `StackingModel.Candidate`.
- **P05.03** Validator: chỉ cho `FREESHIP` của sàn; shop phải tồn tại và đang hoạt động; tối đa 200 shop mỗi danh sách; chọn và loại trùng shop thì báo lỗi ở form, còn khi tính thì loại trừ thắng.
- **P05.04** `VoucherEligibility.inScope`: xét shop trước danh mục. Lý do mới `SHOP_NOT_IN_SCOPE`.
- **P05.05** Điều kiện phạm vi dùng chung cho nhãn Freeship ở P01.05, kho voucher, trang shop. Đổi phạm vi thì xóa cache liên quan.
- **P05.06** API 11.14: `vendor_scope`, `vendor_ids`, `excluded_vendor_ids` (nhận và trả `shop_id`, đổi sang `users.id` qua `ShopFacade`).
- **P05.07** Form Admin: chọn "Toàn sàn / Chỉ một số shop / Trừ một số shop", ô tìm shop chọn nhiều, giữ được khi sửa. Mock, mapper, i18n.
- **P05.08 Test:** ba loại phạm vi; shop vừa chọn vừa loại; giỏ trộn shop hợp lệ và không hợp lệ; voucher cũ không có dòng nào vẫn là toàn sàn.

### P06. Ghi sổ phí ship

Nhánh `bugfix/shipping-ledger-entries` · PR `fix(payment): correct shipping ledger entries on cancel and return`

`shipment_trackings.shipping_fee_actual` (từ `V31`) đã lưu phí thật cho cả hai chiều, nên **không cần thêm cột phí**.

- **P06.01 Hủy trước khi giao:** `EscrowFacade.refund` (dòng 295) hiện để nguyên `SHIPPING_PAYABLE`. Thêm nhánh cho đơn chưa phát sinh vận chuyển: Debit Shipping Payable = phí ship tính cho đơn; Credit Marketing Expense gồm cả phần Freeship Voucher. Số mẫu ở bài K4 câu c.
- **P06.02** `SupportCancellationRefunds`, `RefundWorkflow`: truyền rõ loại hoàn `CANCELLED_BEFORE_SHIP`, `DELIVERY_FAILED`, `RETURN`. Không suy đoán từ chuỗi lý do.
- **P06.03 Giao thất bại, đơn trả trước:** ghi Return Fee sàn chịu (Debit Marketing Expense, Credit Shipping Payable).
- **P06.04 COD giao thất bại:** `closeUncollected` (dòng 152) đang lấy `platformShippingFee × 2`. Đơn shop tự miễn ship có số này bằng 0 nên **không ghi khoản lỗ nào**. Đổi sang tổng phí thật của các vận đơn, thiếu thì mới dùng phí lúc đặt.
- **P06.05 Phần ship vượt mức shop chịu:** `EscrowAmounts.of` cắt về `gross − commission` rồi bỏ phần dư. Lưu phần dư và ghi Debit Marketing Expense, Credit Shipping Payable khi Release. Áp cả cho `chargeShopShipping` (dòng 166).
- **P06.06 Dữ liệu cũ:** viết câu SQL chỉ đọc liệt kê đơn bị ghi thiếu. Không tự sửa sổ cũ; cần thì ghi bút toán điều chỉnh có người duyệt.
- **P06.07 Test:** K4 câu c, K6, K7, giao lại một và hai lần; mọi nhóm bút toán cân; đối chiếu Shipping Payable bằng tổng phí vận đơn.

### P07. Trả hàng và nợ shop

Tách hai PR: `feat(order): charge return shipping to the party at fault` và `feat(payment): track vendor debts and offset on release`

- **P07.01 Migration `V40__return_shipping_and_vendor_debts.sql`:**
  - `refund_requests`: `at_fault_party` (`VENDOR`, `CARRIER`, `PLATFORM`), `return_shipping_fee`, `outbound_shipping_charge`.
  - `vendor_debts`: `id, vendor_id, order_id, refund_request_id, amount, remaining, status (OPEN / SETTLED), created_at, settled_at, version`; CHECK `0 ≤ remaining ≤ amount`; UNIQUE theo `refund_request_id`.
  - Nới CHECK của `wallet_transactions` (type, reference_type) và `financial_ledger.event_type`. Cột `financial_ledger.account` không có CHECK.
- **P07.02 Xác định bên có lỗi:** hàm thuần từ `RefundReasonCode` và `DisputeOutcome`. `DAMAGED_IN_TRANSIT`, `NOT_RECEIVED` là hãng; năm lý do còn lại là shop; phán quyết của sàn ghi đè. Chụp vào yêu cầu lúc duyệt.
- **P07.03 Lỗi hãng không qua tranh chấp** (Q4): `SellerRefundService`, `RefundDeadlineJob`, `RefundWorkflow` (dòng 168). Hiện chỉ `CARRIER_FAULT` mới giữ tiền cho shop, còn shop tự đồng ý thì vẫn bị trừ.
- **P07.04 Phí lấy từ vận đơn thật:** `ReturnShipments` và `ShipmentFacade.createReturn` lưu phí về; tính Outbound Fee chỉ khi trả hết Sub-order.
- **P07.05 Thu tiền shop, một transaction:** Escrow còn lại → `WalletPoster.debit` với phần khả dụng → `vendor_debts`. Không dùng phần đang chờ rút. Khóa theo một thứ tự cố định: Escrow, ví, nợ.
- **P07.06 Trừ nợ khi Release:** `EscrowReleaser` cộng Net Amount rồi thu các khoản nợ cũ nhất trước. Hai dòng ví riêng để shop đọc được. `LedgerAccount.VENDOR_RECEIVABLE`.
- **P07.07 Refund chỉ gồm Điểm:** `RefundPaymentFacade.open` (dòng 102) ném lỗi khi số tiền bằng 0. Tiền bằng 0 thì hoàn Điểm, ghi sổ, đóng yêu cầu, không gọi VNPay. VNPay từ chối số nhỏ thì chuyển `TRRF{id}` sau khi `querydr` xác nhận chưa hoàn.
- **P07.08 API:** 11.4, 10.4, ví shop trả thêm bên có lỗi, từng khoản phí, nguồn thu, tổng nợ còn lại.
- **P07.09 Giao diện:** `FE/refunds` (khách thấy "không mất phí trả hàng"), `FE/seller-orders/ui/ReturnsPage.tsx` (báo trước shop chịu bao nhiêu, gợi ý hoàn không cần trả hàng khi phí ship lớn hơn tiền hàng), `FE/seller-wallet` (thẻ nợ, loại giao dịch mới), `FE/admin-disputes`, `FE/admin-finance`.
- **P07.10 Test:** D1b, D2b, K1b, K2b, K4a, K4b, K4d, K5, K8. Thêm: trả ba lần cộng đúng; hai yêu cầu chạy đồng thời; gọi lại sự kiện hoàn không thu ship hai lần; ví không âm; băm ví đúng.

### P08. Giao diện và nội dung chung

Nhánh `feature/policy-copy-alignment` · PR `fix(web): align policy pages and fee labels with money rules`

- **P08.01** Trang thanh toán và chi tiết đơn: tách dòng Shop Voucher, Voucher Genie, giảm phí ship, Điểm; ghi rõ ai miễn ship. Nhãn cho khách giữ tiếng Việt.
- **P08.02** Ví shop và chi tiết đơn của shop: Gross Amount, Commission, ship shop chịu, Net Amount, kèm chú thích tiếng Việt trong ngoặc.
- **P08.03** Admin tài chính: nhãn sự kiện, tài khoản mới; báo cáo sàn lãi lỗ dùng đúng công thức policy mục 7 (`AdminDashboardQueries` dòng 76).
- **P08.04** `FE/policies/infrastructure/policies.data.ts`:
  - Bài `cod` (dòng 126) nói "TUYỆT ĐỐI KHÔNG hỗ trợ COD", trái dòng 23, 133 và hệ thống. Viết lại toàn bài.
  - Bài `returns` (37): shop phản hồi 48 giờ thay vì 24; VNPay 3 đến 15 ngày làm việc thay vì 3 đến 5; thêm ai chịu ship.
  - Bài `shipping` (30): ba cách được miễn ship, khách chọn hãng. Bỏ giao hỏa tốc 2 đến 4 giờ nếu chưa có.
  - Bài `buying-guide` (23): Freeship do sàn phát hành.
  - Bài hoa hồng (194): "Doanh thu tịnh" thành Gross Amount; đối chiếu bảng tỷ lệ với danh mục thật; kiểm lại các dòng thuế, phí Flash Sale, 3 lần rút mỗi ngày có thật trong hệ thống không.
  - Bài ví (201): thêm khoản ship shop chịu và nợ.
- **P08.05** Kiểm i18n vi, en; kiểm tương phản 9 theme cho phần tử mới; nhãn khóa đọc được bằng trình đọc màn hình.

### P09. Seed

Đi cùng PR của giai đoạn tương ứng.

- **P09.01** `DB/seed/R__seed_demo_50_vouchers.sql`: bỏ `TECHSHIP25` khỏi danh sách tạo mới và tắt bản đã nạp; `GENIESOON` thành sàn tài trợ 100%.
- **P09.02** Thêm một Freeship Voucher chỉ cho một số shop và một cái trừ một số shop.
- **P09.03** `R__seed_demo_30_shops.sql`, `40_products`: đủ ca demo gồm shop có ngưỡng, sản phẩm Seller-paid, shop thường. File `95_excel` do script sinh, chỉ sửa qua `products.xlsx`.
- **P09.04** Dữ liệu cho hàng giá nhỏ (dưới 5.000đ) để thử khóa VNPay.
- **P09.05** `SeedDataIT` xanh; nạp lại hai lần không lỗi, không trùng.

### P10. Nghiệm thu

- **P10.01** Test tổng `BT/policy/PolicyScenariosIT` chạy D1 đến K8 từ xem trước tới Release hoặc Refund, so đủ ba bên với lời giải.
- **P10.02** Playwright: shop đặt ngưỡng → khách thấy miễn ship → đặt đơn; khóa VNPay; shop không còn tạo được mã freeship.
- **P10.03** Chạy tay trên hệ thống thật với VNPay sandbox: đặt, hủy, trả hàng. Ghi kết quả vào kịch bản kiểm thử.
- **P10.04** Đối chiếu sổ: tổng Debit = Credit, Escrow về 0, ví khớp Vendor Payable trừ lệnh chờ rút.
- **P10.05** Cập nhật policy mục 14, tài liệu, checklist, `CLAUDE.md`.

## 6. Thứ tự và phụ thuộc

```
P01 ─┬─ P02 ─┬─ P03 ── P04
     │       └─ P05
     └─ P06 ─── P07
P08, P09 đi theo từng giai đoạn · P10 cuối cùng
```

- P01 và P06 không cần migration, không phải chờ PR tài liệu. P06 đi sau P01 vì ca "shop tự miễn ship" chỉ thử được khi P01 xong.
- Hai nhánh P02 đến P05 và P06 đến P07 chạm module khác nhau, hai người làm song song được. Điểm chung cần báo nhau: `CheckoutPricer`, `RefundWorkflow`, `i18n/*.json`.
- P02, P05, P07 mỗi cái có một migration: người merge sau phải đổi số nếu trùng.

## 7. Bảng bài mẫu và nơi kiểm

| Bài | Kiểm điều gì | Giai đoạn |
|---|---|---|
| D1, D2 | Đơn thường, shop miễn ship, trả hết | P01, P07 |
| D3 | Ngưỡng gặp Freeship Voucher, chọn bộ mã | P01, P03 |
| D4 | VNPay tối thiểu | P04 |
| K1, K2 | Trần 85%, số lẻ, trả nhiều lần | P03, P07 |
| K3, K4 | Nhiều shop, chia dòng, hoàn và hủy | P03, P06, P07 |
| K5 | Lỗi hãng | P07 |
| K6, K7 | COD bị từ chối, ship vượt | P01, P06 |
| K8 | Thời hạn | P07 |

## 8. Cổng kiểm tra mỗi PR

```bash
cd server-spring && ./mvnw clean verify
cd web && npm run verify
```

- [ ] Test tiền cho luật vừa sửa; không sửa kỳ vọng test chỉ để xanh mà không dẫn mục policy.
- [ ] Migration chạy được trên CSDL trống và CSDL đang có dữ liệu.
- [ ] Mock và server cho cùng kết quả với cùng giỏ hàng.
- [ ] Gỡ nhãn `[Chưa làm]` tương ứng trong tài liệu, cập nhật progress.

## 9. Rủi ro

| Rủi ro | Cách tránh |
|---|---|
| Sửa sổ cái làm đơn đang chạy lệch | Chỉ áp cho sự kiện mới; test đơn tạo trước và hoàn sau khi nâng cấp |
| Thu ship hai lần khi sự kiện chạy lại | UNIQUE theo `refund_request_id`, kiểm trạng thái trong cùng khóa |
| `best()` chậm khi giỏ nhiều shop | Giới hạn ứng viên, đo thời gian trong test |
| Xung đột với người đang sửa cùng phần freeship | Báo tác giả PR #154 trước khi mở P01, dẫn mục 2 của plan này |
| Voucher cũ của khách tự nhiên biến mất | Vẫn hiện trong kho, ghi "đã ngừng áp dụng" |
| Quay lui sau migration | Migration chỉ thêm bảng, cột hoặc tắt voucher; bản code trước vẫn chạy được trên schema mới |
