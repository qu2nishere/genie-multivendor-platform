#!/usr/bin/env bash
# Giả lập hãng vận chuyển gửi webhook cho một vận đơn (máy dev).
# Cách dùng:  ./ship-sim.sh <mã vận đơn> [kịch bản] [giây chờ]
#   kịch bản: giao (mặc định) | thatbai | hoan
#   ví dụ:    ./ship-sim.sh GHTK-TR-20261218-000004
#             ./ship-sim.sh GHN-TR-20261218-000005 hoan 3
set -u
T="${1:?Thiếu mã vận đơn, ví dụ: ./ship-sim.sh GHTK-TR-20261218-000004}"
KB="${2:-giao}"; WAIT="${3:-6}"
T=$(echo "$T" | tr 'a-z' 'A-Z' | tr -d ' ')
# Nhập mã đơn (TR-...) → ghép tiền tố hãng; mặc định GHTK, đổi bằng biến CARRIER=GHN
case "$T" in TR-*) T="${CARRIER:-GHTK}-$T"; echo "(Nhận mã đơn → dùng mã vận đơn $T)";; esac
CARRIER=$(echo "${T%%-*}" | tr 'A-Z' 'a-z')            # GHTK-... → ghtk, GHN-... → ghn
case "$CARRIER" in ghn|ghtk) ;; *) echo "Hãng '$CARRIER' không hỗ trợ — mã vận đơn phải bắt đầu bằng GHTK- hoặc GHN-"; exit 1;; esac
SECRET="local-${CARRIER}-secret"
W="http://localhost:8080/api/v1/shipping/${CARRIER}/webhook/${SECRET}"
case "$KB" in
  giao)    STEPS="picked transporting delivering delivered" ;;
  thatbai) STEPS="picked transporting delivering delivery_fail delivering delivered" ;;
  hoan)    STEPS="picked transporting delivering delivery_fail returning returned" ;;
  *) echo "Kịch bản không hợp lệ: $KB (giao | thatbai | hoan)"; exit 1 ;;
esac
echo "Vận đơn $T · hãng $CARRIER · kịch bản $KB"
for s in $STEPS; do
  code=$(curl -s -o /tmp/ship-sim.out -w "%{http_code}" -X POST "$W" -H "Content-Type: application/json" \
    -d "{\"OrderCode\":\"$T\",\"Status\":\"$s\",\"Time\":\"$(date +%Y-%m-%dT%H:%M:%S+07:00)\",\"Warehouse\":\"Kho Thủ Đức\"}")
  printf "  %-14s → %s\n" "$s" "$code"
  if [ "$code" != "200" ]; then
    echo "  Dừng lại. Phản hồi server: $(cat /tmp/ship-sim.out)"
    [ "$code" = "401" ] && echo "  401 = sai secret hoặc server chưa khởi động lại sau khi thêm *_WEBHOOK_SECRET vào .env"
    exit 1
  fi
  sleep "$WAIT"
done
echo "Xong. Tải lại trang đơn hàng để xem."
