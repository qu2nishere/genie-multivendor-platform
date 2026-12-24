# 0012 — Lớp nổi vẽ vào `<body>` và thứ tự các lớp

- **Trạng thái:** Chấp nhận (plan `plan/2026-12-23/quet-toan-dien/plan_giao_dien.md`, QU1, QU4)
- **Phạm vi:** `web/` — `shared/ui/Select`, `shared/ui/Popover`, `shared/ui/Modal`, `shared/hooks/useFloating`

## Bối cảnh

`Select` và `Popover` vẽ danh sách ngay trong khung chứa nút bấm. Khung nào có `overflow` (hộp thoại, thẻ chứa bảng)
sẽ cắt phần thò ra, và danh sách sát đáy màn hình không tự mở lên trên. Đưa ra ngoài mà giữ lớp `z-dropdown` (400) thì
lại nằm dưới hộp thoại (900). Ngoài ra bấm Esc để đóng danh sách cũng đóng luôn hộp thoại đang chứa nó, làm mất dữ liệu
đang nhập.

## Quyết định

1. Danh sách và bảng nhỏ vẽ vào cuối `<body>` qua `createPortal`, định vị `fixed` theo nút bấm bằng hook `useFloating`.
2. Phần tính vị trí là hàm thuần (`shared/lib/floating.ts`), có test: thiếu chỗ bên dưới thì mở lên trên, cả hai phía
   đều chật thì chọn phía rộng hơn và giới hạn chiều cao, không tràn khỏi hai mép màn hình.
3. Thứ tự lớp, từ dưới lên: `sticky` 100, `dropdown` 400, `overlay` 800, `modal` 900, **`popover` 950**, `toast` 1000.
   `popover` nằm trên hộp thoại vì danh sách mở từ trong hộp thoại phải thấy được.
4. Các lớp đang mở nằm trong một ngăn xếp chung (`shared/lib/layers.ts`). Esc chỉ tới lớp trên cùng.
5. Không thêm thư viện định vị. Nhu cầu chỉ là "dưới hoặc trên nút, không tràn màn hình"; phần tự viết nhỏ và kiểm được.

## Hệ quả

- Nơi đang dùng `Select`, `Popover` không phải đổi: thuộc tính giữ nguyên.
- Màu theo theme vẫn đúng vì theme gắn ở thẻ `<html>`. Màu đặt riêng trong một khung con (`.genie-admin`…) thì không
  theo ra ngoài, nên lớp nổi chỉ dùng token chung.
- Test hay CSS tìm danh sách bên trong khung chứa nút sẽ không thấy nữa; tìm theo `role="listbox"` hoặc `aria-controls`.
- Hộp thoại bẫy con trỏ phải coi lớp nổi mở từ nó là vùng bên trong.
