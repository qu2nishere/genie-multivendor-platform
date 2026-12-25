# DANH SÁCH NƠI DÙNG LỚP NỔI VÀ Ô NGÀY

Lập ở U00.02 bằng cách đếm trong code ngày 2026-12-24. Hai cột cuối đánh dấu khi đã kiểm ở khổ 360 và 1280 px (U01.07, U02.06, U03.03).
Ô trống là hộp thoại hoặc danh sách trong file đó chưa được mở ra xem ở khổ ấy. Trang chứa chúng đều đã mở ở cả hai khổ với backend thật
(`web/tests/e2e/screens-real.spec.ts`), không tràn ngang và không lỗi.

| File | Select | Popover | Hộp thoại | Ô ngày | `<select>` gốc | 360 | 1280 |
|---|---:|---:|---:|---:|---:|---|---|
| [app/admin/AdminAccountMenu.tsx](../../../web/src/app/admin/AdminAccountMenu.tsx) |  | 1 |  |  |  | ✔ | ✔ |
| [app/admin/AdminBell.tsx](../../../web/src/app/admin/AdminBell.tsx) |  | 1 |  |  |  | ✔ | ✔ |
| [app/admin/AdminLayout.tsx](../../../web/src/app/admin/AdminLayout.tsx) |  |  |  |  | 1 | ✔ | ✔ |
| [app/seller/HeaderParts.tsx](../../../web/src/app/seller/HeaderParts.tsx) |  | 2 | 1 |  |  | ✔ | ✔ |
| [app/seller/SellerLayout.tsx](../../../web/src/app/seller/SellerLayout.tsx) |  |  |  |  | 1 | ✔ | ✔ |
| [features/account/ui/AccountNav.tsx](../../../web/src/features/account/ui/AccountNav.tsx) |  |  | 1 |  |  |  | ✔ |
| [features/account/ui/EmailChangeModal.tsx](../../../web/src/features/account/ui/EmailChangeModal.tsx) |  |  | 1 |  |  |  |  |
| [features/account/ui/ProfilePanel.tsx](../../../web/src/features/account/ui/ProfilePanel.tsx) |  |  | 1 | 1 |  |  | ✔ |
| [features/account/ui/SecurityPanels.tsx](../../../web/src/features/account/ui/SecurityPanels.tsx) |  |  | 2 |  |  |  |  |
| [features/account/ui/address/AddressModal.tsx](../../../web/src/features/account/ui/address/AddressModal.tsx) |  |  | 1 |  |  |  |  |
| [features/account/ui/address/AddressPanel.tsx](../../../web/src/features/account/ui/address/AddressPanel.tsx) |  |  | 2 |  |  | ✔ | ✔ |
| [features/admin-catalog/ui/AttributePanel.tsx](../../../web/src/features/admin-catalog/ui/AttributePanel.tsx) | 1 |  | 1 |  |  | ✔ | ✔ |
| [features/admin-catalog/ui/CatModal.tsx](../../../web/src/features/admin-catalog/ui/CatModal.tsx) | 1 |  | 2 |  |  | ✔ | ✔ |
| [features/admin-catalog/ui/CatalogPage.tsx](../../../web/src/features/admin-catalog/ui/CatalogPage.tsx) |  |  | 1 |  |  |  | ✔ |
| [features/admin-catalog/ui/CategoryProducts.tsx](../../../web/src/features/admin-catalog/ui/CategoryProducts.tsx) | 1 |  | 1 |  |  | ✔ | ✔ |
| [features/admin-dashboard/ui/DashboardPage.tsx](../../../web/src/features/admin-dashboard/ui/DashboardPage.tsx) | 1 |  |  |  | 1 | ✔ | ✔ |
| [features/admin-disputes/ui/CarrierClaimsPage.tsx](../../../web/src/features/admin-disputes/ui/CarrierClaimsPage.tsx) |  |  | 1 |  |  |  | ✔ |
| [features/admin-disputes/ui/RefundsPage.tsx](../../../web/src/features/admin-disputes/ui/RefundsPage.tsx) | 1 |  | 3 |  |  | ✔ | ✔ |
| [features/admin-finance/ui/BankTransactionsPage.tsx](../../../web/src/features/admin-finance/ui/BankTransactionsPage.tsx) | 1 |  |  |  |  | ✔ | ✔ |
| [features/admin-finance/ui/LedgerPage.tsx](../../../web/src/features/admin-finance/ui/LedgerPage.tsx) | 2 |  |  |  |  | ✔ | ✔ |
| [features/admin-finance/ui/SettlementsPage.tsx](../../../web/src/features/admin-finance/ui/SettlementsPage.tsx) | 3 |  | 1 |  |  | ✔ | ✔ |
| [features/admin-finance/ui/ShopCommissionSection.tsx](../../../web/src/features/admin-finance/ui/ShopCommissionSection.tsx) |  |  | 1 |  |  | ✔ | ✔ |
| [features/admin-finance/ui/WithdrawalsPage.tsx](../../../web/src/features/admin-finance/ui/WithdrawalsPage.tsx) | 1 |  | 3 |  |  | ✔ | ✔ |
| [features/admin-kyc/ui/KycModals.tsx](../../../web/src/features/admin-kyc/ui/KycModals.tsx) | 1 |  | 2 |  |  |  |  |
| [features/admin-marketing/ui/BannerModal.tsx](../../../web/src/features/admin-marketing/ui/BannerModal.tsx) | 6 |  | 1 | 2 |  | ✔ | ✔ |
| [features/admin-marketing/ui/BannersPage.tsx](../../../web/src/features/admin-marketing/ui/BannersPage.tsx) |  |  | 1 |  |  | ✔ | ✔ |
| [features/admin-marketing/ui/FlashSalePage.tsx](../../../web/src/features/admin-marketing/ui/FlashSalePage.tsx) |  |  | 1 | 3 |  | ✔ | ✔ |
| [features/admin-marketing/ui/PlatformNotificationsPage.tsx](../../../web/src/features/admin-marketing/ui/PlatformNotificationsPage.tsx) | 1 |  | 4 | 1 |  | ✔ | ✔ |
| [features/admin-marketing/ui/PlatformVouchersPage.tsx](../../../web/src/features/admin-marketing/ui/PlatformVouchersPage.tsx) |  |  | 2 |  |  | ✔ | ✔ |
| [features/admin-marketing/ui/RichBox.tsx](../../../web/src/features/admin-marketing/ui/RichBox.tsx) |  |  | 1 |  |  |  |  |
| [features/admin-moderation/ui/AiScreeningCard.tsx](../../../web/src/features/admin-moderation/ui/AiScreeningCard.tsx) |  |  | 1 |  |  |  |  |
| [features/admin-moderation/ui/ProductModerationDetail.tsx](../../../web/src/features/admin-moderation/ui/ProductModerationDetail.tsx) | 1 |  | 3 |  |  |  |  |
| [features/admin-moderation/ui/ProductModerationPage.tsx](../../../web/src/features/admin-moderation/ui/ProductModerationPage.tsx) | 2 |  | 1 |  |  |  |  |
| [features/admin-system/ui/AuditLogDetail.tsx](../../../web/src/features/admin-system/ui/AuditLogDetail.tsx) |  |  | 1 |  |  |  |  |
| [features/admin-system/ui/AuditLogPage.tsx](../../../web/src/features/admin-system/ui/AuditLogPage.tsx) | 2 |  |  | 2 |  | ✔ | ✔ |
| [features/admin-system/ui/StaffModals.tsx](../../../web/src/features/admin-system/ui/StaffModals.tsx) | 2 |  | 2 |  |  | ✔ | ✔ |
| [features/admin-system/ui/StaffPage.tsx](../../../web/src/features/admin-system/ui/StaffPage.tsx) |  |  | 2 |  |  | ✔ | ✔ |
| [features/admin-system/ui/UsersPage.tsx](../../../web/src/features/admin-system/ui/UsersPage.tsx) | 2 |  | 2 |  |  | ✔ | ✔ |
| [features/auth/ui/LoginPrompt.tsx](../../../web/src/features/auth/ui/LoginPrompt.tsx) |  |  | 1 |  |  |  |  |
| [features/auth/ui/RegisterForm.tsx](../../../web/src/features/auth/ui/RegisterForm.tsx) |  |  | 1 |  |  |  |  |
| [features/auth/ui/SocialButtons.tsx](../../../web/src/features/auth/ui/SocialButtons.tsx) |  |  | 1 |  |  |  |  |
| [features/auth/ui/SocialSignup.tsx](../../../web/src/features/auth/ui/SocialSignup.tsx) |  |  | 1 |  |  |  |  |
| [features/auth/ui/UserMenu.tsx](../../../web/src/features/auth/ui/UserMenu.tsx) |  | 1 | 1 |  |  | ✔ | ✔ |
| [features/cart/ui/CartPage.tsx](../../../web/src/features/cart/ui/CartPage.tsx) |  |  | 1 |  |  |  | ✔ |
| [features/cart/ui/VariantModal.tsx](../../../web/src/features/cart/ui/VariantModal.tsx) |  |  | 1 |  |  |  | ✔ |
| [features/coins/ui/CoinsPanel.tsx](../../../web/src/features/coins/ui/CoinsPanel.tsx) |  |  | 1 |  |  |  | ✔ |
| [features/notifications/ui/NotificationsPanel.tsx](../../../web/src/features/notifications/ui/NotificationsPanel.tsx) |  |  | 1 |  |  |  |  |
| [features/orders/ui/OrderActions.tsx](../../../web/src/features/orders/ui/OrderActions.tsx) | 1 |  | 3 |  |  | ✔ | ✔ |
| [features/payment/ui/PayParts.tsx](../../../web/src/features/payment/ui/PayParts.tsx) |  |  | 2 |  |  |  | ✔ |
| [features/promotions/ui/VoucherPicker.tsx](../../../web/src/features/promotions/ui/VoucherPicker.tsx) |  |  | 1 |  |  |  | ✔ |
| [features/promotions/ui/VouchersPanel.tsx](../../../web/src/features/promotions/ui/VouchersPanel.tsx) |  |  | 2 |  |  |  |  |
| [features/refunds/ui/PaymentRefundsNotice.tsx](../../../web/src/features/refunds/ui/PaymentRefundsNotice.tsx) | 1 |  |  |  |  |  |  |
| [features/refunds/ui/ReturnModal.tsx](../../../web/src/features/refunds/ui/ReturnModal.tsx) | 2 |  | 1 |  |  | ✔ | ✔ |
| [features/reviews/ui/ReviewList.tsx](../../../web/src/features/reviews/ui/ReviewList.tsx) | 1 |  | 1 |  |  |  |  |
| [features/reviews/ui/ReviewModal.tsx](../../../web/src/features/reviews/ui/ReviewModal.tsx) |  |  | 1 |  |  | ✔ | ✔ |
| [features/seller-analytics/ui/StatsPage.tsx](../../../web/src/features/seller-analytics/ui/StatsPage.tsx) | 1 |  |  | 2 |  |  |  |
| [features/seller-onboarding/ui/BecomeSeller.tsx](../../../web/src/features/seller-onboarding/ui/BecomeSeller.tsx) | 2 |  | 1 |  |  |  |  |
| [features/seller-onboarding/ui/CameraModal.tsx](../../../web/src/features/seller-onboarding/ui/CameraModal.tsx) |  |  | 1 |  |  |  |  |
| [features/seller-onboarding/ui/KycPage.tsx](../../../web/src/features/seller-onboarding/ui/KycPage.tsx) | 1 |  |  |  |  |  |  |
| [features/seller-orders/ui/FulfillmentPage.tsx](../../../web/src/features/seller-orders/ui/FulfillmentPage.tsx) | 1 |  | 1 |  |  |  | ✔ |
| [features/seller-orders/ui/OrderModals.tsx](../../../web/src/features/seller-orders/ui/OrderModals.tsx) | 1 |  | 4 |  |  | ✔ | ✔ |
| [features/seller-orders/ui/ReturnsPage.tsx](../../../web/src/features/seller-orders/ui/ReturnsPage.tsx) |  |  | 1 |  |  | ✔ | ✔ |
| [features/seller-products/ui/ProductsPage.tsx](../../../web/src/features/seller-products/ui/ProductsPage.tsx) |  |  | 2 |  |  |  | ✔ |
| [features/seller-products/ui/VendorCatalogPage.tsx](../../../web/src/features/seller-products/ui/VendorCatalogPage.tsx) | 1 |  | 1 |  |  | ✔ | ✔ |
| [features/seller-products/ui/editor/InfoSections.tsx](../../../web/src/features/seller-products/ui/editor/InfoSections.tsx) | 1 |  | 1 |  |  | ✔ | ✔ |
| [features/seller-products/ui/editor/MediaSections.tsx](../../../web/src/features/seller-products/ui/editor/MediaSections.tsx) |  |  | 1 |  |  |  |  |
| [features/seller-products/ui/editor/ProductEditor.tsx](../../../web/src/features/seller-products/ui/editor/ProductEditor.tsx) |  |  | 3 |  |  |  |  |
| [features/seller-products/ui/editor/SaleSections.tsx](../../../web/src/features/seller-products/ui/editor/SaleSections.tsx) | 1 |  | 1 |  |  | ✔ | ✔ |
| [features/seller-promotions/ui/FlashSaleModal.tsx](../../../web/src/features/seller-promotions/ui/FlashSaleModal.tsx) | 1 |  | 1 |  |  | ✔ | ✔ |
| [features/seller-promotions/ui/PromoPage.tsx](../../../web/src/features/seller-promotions/ui/PromoPage.tsx) |  |  | 1 |  |  | ✔ | ✔ |
| [features/seller-promotions/ui/VoucherFormModal.tsx](../../../web/src/features/seller-promotions/ui/VoucherFormModal.tsx) |  |  | 1 | 2 |  | ✔ | ✔ |
| [features/seller-reviews/ui/ReviewsPage.tsx](../../../web/src/features/seller-reviews/ui/ReviewsPage.tsx) | 1 |  | 1 |  |  | ✔ | ✔ |
| [features/seller-settings/ui/SettingsPage.tsx](../../../web/src/features/seller-settings/ui/SettingsPage.tsx) | 1 |  | 3 | 1 |  | ✔ | ✔ |
| [features/seller-wallet/ui/WalletPage.tsx](../../../web/src/features/seller-wallet/ui/WalletPage.tsx) | 2 |  |  |  |  |  |  |
| [features/seller-wallet/ui/WithdrawModal.tsx](../../../web/src/features/seller-wallet/ui/WithdrawModal.tsx) |  |  | 1 |  |  | ✔ | ✔ |
| [features/shop/ui/FollowButton.tsx](../../../web/src/features/shop/ui/FollowButton.tsx) |  |  | 1 |  |  |  |  |
| [features/shop/ui/FollowsPanel.tsx](../../../web/src/features/shop/ui/FollowsPanel.tsx) |  |  | 1 |  |  |  | ✔ |
| [layouts/storefront/AuthTools.tsx](../../../web/src/layouts/storefront/AuthTools.tsx) |  |  |  |  | 1 | ✔ | ✔ |
| [layouts/storefront/Header.tsx](../../../web/src/layouts/storefront/Header.tsx) |  |  | 1 |  |  |  |  |
| [layouts/storefront/LangSelect.tsx](../../../web/src/layouts/storefront/LangSelect.tsx) |  | 1 |  |  |  | ✔ | ✔ |
| **Tổng** | **48** | **6** | **95** | **14** | **4** | | |

Ảnh trước khi sửa: 360 và 1280 px chụp ở lần quét 2026-12-23, trong đó có 34 hộp thoại và danh sách đang mở. Khổ 768 chưa chụp trước khi sửa.

## Cách kiểm

Ngày 2026-12-24 mở tự động mọi nút có hộp thoại ở khoảng 60 trang (dữ liệu giả): danh sách nào cũng nằm trọn trong màn hình, mục cuối bấm được; gõ dở rồi bấm Esc đều được hỏi lại. Các trường hợp quan trọng giữ thành test ở `web/tests/e2e/floating.spec.ts` và `dialogs.spec.ts`.

Dòng còn trống: dữ liệu giả không mở được hộp thoại đó (cần mã OTP, camera, đăng nhập lần đầu…). Chúng dùng chung `Select`, `Popover`, `Modal` đã kiểm, và sẽ được mở khi chạy thật (plan K).
