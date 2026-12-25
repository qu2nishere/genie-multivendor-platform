#!/usr/bin/env bash
# Bấm đúp trong Finder → hỏi mã vận đơn và kịch bản → chạy ship-sim.sh, lặp lại cho tới khi gõ q.
cd "$(dirname "$0")"
echo "=== Giả lập hãng vận chuyển (Genie, máy dev) ==="
echo "Gõ q (hoặc Ctrl+C) để thoát."
while true; do
  echo
  read -r -p "Mã vận đơn hoặc mã đơn (vd GHTK-TR-20261218-000004 / TR-20261218-000004): " T
  case "$T" in q|Q|quit|exit) break;; "") continue;; esac
  unset CARRIER
  case "$T" in [Tt][Rr]-*) read -r -p "Hãng [GHTK / GHN] (Enter = GHTK): " H; export CARRIER=$(echo "${H:-GHTK}" | tr a-z A-Z);; esac
  read -r -p "Kịch bản [giao / thatbai / hoan] (Enter = giao): " KB
  ./ship-sim.sh "$T" "${KB:-giao}"
  echo "----------------------------------------"
done
echo "Đã thoát."
