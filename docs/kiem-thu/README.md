# Kiểm thử thủ công

Muốn kiểm một chức năng: tìm use case ở cột giữa, mở file, làm từ trên xuống. Cột cuối là lần chạy gần nhất **ghi trong file**; "Chưa ghi" nghĩa là
file chưa có dòng kết quả nào, không có nghĩa là chức năng hỏng (test tự động vẫn chạy trong CI).

**Kiểm chuyên sâu, chéo nhiều chức năng** (nên chạy trước)

| File | Phạm vi | Kết quả gần nhất |
|---|---|---|
| [kich-ban-quet-toan-dien.md](kich-ban-quet-toan-dien.md) | Lớp nổi, hộp thoại, ngày giờ, phân trang, bộ lọc, bố cục, chữ và số; đổi email, giới hạn lượt gọi, xóa tài khoản shop, đánh giá COD | Chưa ghi |
| [kich-ban-so-cai.md](kich-ban-so-cai.md) | Sổ cái (policy 2.3): phong tỏa, khớp lại giao dịch ngân hàng, hàng thất lạc, trả trùng, tất toán, đối soát — UC-PAY-05, 06, 10; UC-SUP-04; UC-LOG-15 | Chưa ghi |
| [kich-ban-policy-2-2.md](kich-ban-policy-2-2.md) | Luật tiền: ship shop chịu, voucher, mức tối thiểu VNPay / VietQR, trả hàng, nợ shop — UC-PRO-04, 10; UC-ORD-06, 07; UC-SUP-04 | 2026-12-22: đạt 16 / 18 ca, 2 ca chờ tài khoản sandbox và ngân hàng thật |
| [kich-ban-ra-soat.md](kich-ban-ra-soat.md) | Voucher 3 cấp ngành, nhật ký danh mục, hoa hồng riêng của shop, tìm nhanh, thương hiệu, chiến dịch — UC-PRO-01, 02; UC-CAT-14; UC-ADM-04, 07 | Chưa ghi |

**Theo chuỗi chức năng**

| File | Use case | Kết quả gần nhất |
|---|---|---|
| [kich-ban-2026-11-16-chuc-nang-chung.md](kich-ban-2026-11-16-chuc-nang-chung.md) | UC-ADM-07 Nhật ký · UC-ADM-12 Banner · UC-PRO-08, 09 Điểm Genie · UC-CAT-08 Yêu thích · UC-SOC-06 Theo dõi shop | 2026-11-22, bằng API |
| [kich-ban-2026-11-16-mo-shop-kyc.md](kich-ban-2026-11-16-mo-shop-kyc.md) | UC-VND-01, 02, 03, 04, 05, 07, 21 Mở shop & KYC | 2026-11-25, có AI Worker thật |
| [kich-ban-2026-11-24-b1-b2-b3.md](kich-ban-2026-11-24-b1-b2-b3.md) | UC-ADM-03 Khóa tài khoản · UC-CAT-01, 05, 14, 15 Danh mục, thuộc tính, bộ lọc | 2026-11-24: đạt 60 / 60 |
| [kich-ban-2026-11-26-c2.md](kich-ban-2026-11-26-c2.md) | C2: UC-ORD-01, 04, 06, 07, 08 Giỏ → đặt hàng | 2026-11-28: đạt, người chạy xác nhận |
| [kich-ban-2026-11-26-voucher.md](kich-ban-2026-11-26-voucher.md) | UC-PRO-01, 02, 03 Voucher shop, voucher sàn, kho voucher | 2026-11-28 |
| [kich-ban-2026-11-26-thong-bao.md](kich-ban-2026-11-26-thong-bao.md) | UC-NOT-01, 05 Thông báo thời gian thực | 2026-11-27 |
| [kich-ban-2026-11-26-chat.md](kich-ban-2026-11-26-chat.md) | UC-SOC-01, 02 Chat · UC-VND-06 Tự trả lời | 2026-11-27 |
| [kich-ban-2026-11-28-c3.md](kich-ban-2026-11-28-c3.md) | C3: UC-PAY-01, 03, 05, 06, 07 Thanh toán, ký quỹ | 2026-11-30, cổng giả lập |
| [kich-ban-2026-11-28-c4.md](kich-ban-2026-11-28-c4.md) | C4: UC-LOG-01, 02, 03, 15, 16 Xử lý đơn, vận chuyển, đối soát COD | 2026-11-30, hãng giả lập |
| [kich-ban-2026-11-30-c5.md](kich-ban-2026-11-30-c5.md) | C5: UC-ORD-09, 10, 11, 12 Theo dõi, hủy, nhận hàng, mua lại | Chưa ghi |
| [kich-ban-2026-11-28-c6.md](kich-ban-2026-11-28-c6.md) | C6: UC-PRO-04, 05, 06, 10 Khuyến mãi khi mua, Flash Sale | Chưa ghi |
| [kich-ban-2026-11-28-c7.md](kich-ban-2026-11-28-c7.md) | C7: UC-SOC-03, 04, 05 Đánh giá · UC-AI-07 Cảm xúc | 2026-12-05, có AI Worker thật |
| [kich-ban-2026-12-04-c8.md](kich-ban-2026-12-04-c8.md) | C8: UC-SUP-01, 02, 03, 04 Trả hàng, tranh chấp, hoàn tiền | Chưa ghi |
| [kich-ban-2026-11-28-c9.md](kich-ban-2026-11-28-c9.md) | C9: UC-VND-20 Ví · UC-ADM-04, 05 Duyệt chi | Chưa ghi |
| [kich-ban-2026-11-28-c10.md](kich-ban-2026-11-28-c10.md) | C10: UC-VND-08, 19 Báo cáo shop, tạm nghỉ · UC-ADM-06 Tổng quan sàn | 2026-12-06 |
| [kich-ban-2026-12-06-c11.md](kich-ban-2026-12-06-c11.md) | C11: UC-NOT-03 Email giao dịch | Chưa ghi |

**Chưa có kịch bản riêng:** đăng nhập, đăng ký, bảo mật tài khoản (UC-AUTH), nhân viên và quyền (UC-ADM-01, 02), đăng sản phẩm và kiểm duyệt
(UC-CAT-09 → 13). Dùng danh sách ca trong plan [AUTH](../../plan/2026-11-14/auth.md), [B1](../../plan/2026-11-19/b1.md), [C1](../../plan/2026-11-26/c1.md).

Việc KYC chưa làm hoặc chưa kiểm thật: [kyc-viec-chua-lam.md](kyc-viec-chua-lam.md).

Tài liệu liên quan: [../huong-dan-chay-local.md](../huong-dan-chay-local.md) (chạy máy dev) · [../kyc-giai-thich-cho-nguoi-moi.md](../kyc-giai-thich-cho-nguoi-moi.md) (KYC từ số 0) · [../redis-local.md](../redis-local.md) (xem Redis).

Quy ước: mã `TC-…`; đạt tick `☑`, sai `☒` + ghi chú / ảnh / log. Cột **Chạy** trong `docs/Document/CHECKLIST_TIEN_DO_UC.md` chỉ tick khi chính người
kiểm đã thao tác trên giao diện với hệ thống thật.
