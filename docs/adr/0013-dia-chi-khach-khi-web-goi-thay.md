# 0013 — Web gửi tiếp địa chỉ của khách, backend quyết định có tin hay không

- **Trạng thái:** Chấp nhận (plan `plan/2026-12-23/quet-toan-dien/plan_backend.md`, N01)
- **Phạm vi:** `web/src/middleware.ts`, `web/src/shared/api/{server-context,server-http}.ts`; `common/security/ClientInfoResolver`

## Bối cảnh

Trang công khai được dựng ở máy chủ web, nên backend thấy mọi lượt gọi đến từ một địa chỉ: địa chỉ của máy chủ web. Giới hạn
lượt gọi tính theo địa chỉ, vì vậy mọi khách dùng chung 60 lượt tìm kiếm mỗi phút. Đo thật: mở `/c/dien-tu` 30 lần thì 10 lần
cuối báo lỗi. Nhật ký và danh sách thiết bị đăng nhập cũng ghi sai địa chỉ nếu lấy từ kết nối.

## Quyết định

1. Khi dựng trang, web gửi tiếp **nguyên chuỗi** `X-Forwarded-For` nhận từ nginx. Không có nginx (máy dev) thì gửi địa chỉ
   của kết nối. Địa chỉ giữ theo từng request bằng `AsyncLocalStorage`, hai khách mở trang cùng lúc không lẫn nhau.
2. Web **không** chọn địa chỉ nào là thật. Backend đọc chuỗi từ phải sang, bỏ các máy trong `genie.security.trusted-proxies`,
   lấy địa chỉ đầu tiên còn lại.
3. Backend chỉ đọc chuỗi này khi chính kết nối đến từ máy trong `trusted-proxies` (mặc định: localhost và các dải mạng nội bộ).
   Kết nối từ nơi khác thì dùng thẳng địa chỉ kết nối.
4. Trình duyệt không bao giờ tự gắn header này; chỉ mã chạy ở máy chủ web gắn.

## Phương án đã bỏ

| Phương án | Vì sao bỏ |
|---|---|
| Không giới hạn các lượt gọi từ máy chủ web | Ai gọi qua trang web cũng né được giới hạn |
| Thêm token nội bộ để chứng minh "tôi là web" | Thêm một khóa phải giữ và thay; mạng nội bộ đã đủ để phân biệt |
| Web tự chọn địa chỉ thật rồi gửi một giá trị | Hai nơi cùng chứa luật "proxy nào đáng tin", dễ lệch nhau |

## Hệ quả

- Gọi API ở phía máy chủ phải đi qua `server-http.ts`. Tự gọi `fetch` thì mọi khách lại bị tính chung một người.
- Đổi hạ tầng (thêm CDN, cân bằng tải có địa chỉ công khai) thì phải thêm dải địa chỉ của nó vào `trusted-proxies`, nếu không
  địa chỉ của CDN bị coi là khách.
- Cổng 8080 của backend không được mở ra Internet: máy trong mạng nội bộ có quyền khai địa chỉ thay người khác.
- Khách tự gửi `X-Forwarded-For` giả thì phần giả nằm bên trái chuỗi và bị bỏ qua; có test cho trường hợp này.
