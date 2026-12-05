#!/usr/bin/env bash
# Tải mô hình ONNX KYC (YuNet, SFace) + PhoBERT đúng phiên bản vào server-python/models/ và KIỂM SHA-256
# (scripts/models.sha256 — plan AI Worker Y08.01). *.onnx KHÔNG commit (TECH_STACK mục 2.2).
#
#   MODELS_BASE_URL   bản phát hành nội bộ (GitHub Release / Silo ml-models) chứa các tệp .onnx — ưu tiên nếu đặt
#   KYC_MODELS_BASE_URL nguồn mặc định của YuNet / SFace khi không đặt MODELS_BASE_URL: opencv_zoo (Apache-2.0)
#   SKIP_PHOBERT=1    bỏ qua mô hình cảm xúc PhoBERT
#
# PhoBERT cảm xúc (plan cảm xúc đánh giá D2): mô hình công khai mr4/phobert-base-vi-sentiment-analysis, ghim commit
# PHOBERT_REVISION. Tokenizer tải thẳng từ Hugging Face; nhãn (labels.json) ghi cố định theo thứ tự đầu ra của mô hình;
# tệp phobert-sentiment-v1.onnx (FP32 — INT8 lệch nhãn > 1 %, D3) lấy từ GitHub Release của repo (PHOBERT_BASE_URL, mặc định
# tag models-phobert-sentiment-v1) hoặc MODELS_BASE_URL nếu đặt; không tải được thì tự xuất:
#   python server-python/scripts/export_sentiment_onnx.py --out server-python/models   (venv có torch, xem README)
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
DEST=${MODELS_DIR:-$ROOT/server-python/models}
MODEL_VERSION=${MODEL_VERSION:-v1}
SUMS="$ROOT/scripts/models.sha256"
HF_REPO=${PHOBERT_REPO:-mr4/phobert-base-vi-sentiment-analysis}
# Bản phát hành ONNX của nhóm (GitHub Release, tag models-phobert-sentiment-v1 — plan cảm xúc đánh giá Z01.02)
PHOBERT_BASE_URL=${PHOBERT_BASE_URL:-https://github.com/qu2nishere/genie-multivendor-platform/releases/download/models-phobert-sentiment-$MODEL_VERSION}
PHOBERT_REVISION=${PHOBERT_REVISION:-e53adac646492302a44657399d2be59136327f40}
TOK_DIR="phobert-sentiment-$MODEL_VERSION-tokenizer"
TOK_FILES=("vocab.txt" "bpe.codes" "added_tokens.json" "special_tokens_map.json" "tokenizer_config.json")
ZOO=${KYC_MODELS_BASE_URL:-https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models}

declare -A ZOO_PATH=(
  ["face_detection_yunet_2023mar.onnx"]="face_detection_yunet"
  ["face_recognition_sface_2021dec.onnx"]="face_recognition_sface"
)
FILES=("face_detection_yunet_2023mar.onnx" "face_recognition_sface_2021dec.onnx")
if [ "${SKIP_PHOBERT:-0}" != "1" ]; then
  FILES+=("phobert-sentiment-$MODEL_VERSION.onnx")
fi

# Tải vào <tệp>.part rồi mới đổi tên: mạng đứt giữa chừng thì lần sau tải TIẾP (-C -), không phải tải lại 540 MB
download() {
  local url=$1 out=$2
  curl -fL --retry 5 --retry-all-errors --retry-delay 3 -C - -o "$out.part" "$url"
  mv "$out.part" "$out"
}

sha256() { if command -v sha256sum >/dev/null; then sha256sum "$1" | cut -d' ' -f1; else shasum -a 256 "$1" | cut -d' ' -f1; fi; }

verify() {
  local f=$1 expected
  expected=$(awk -v n="$f" '$2 == n { print $1 }' "$SUMS")
  if [ -z "$expected" ]; then
    echo "⚠ $f chưa có trong models.sha256 — bỏ qua kiểm" >&2
    return 0
  fi
  if [ "$(sha256 "$DEST/$f")" != "$expected" ]; then
    echo "✗ SHA-256 của $f không khớp — xóa tệp" >&2
    rm -f "$DEST/$f"
    exit 1
  fi
  echo "✓ $f"
}

mkdir -p "$DEST"
for f in "${FILES[@]}"; do
  if [ ! -f "$DEST/$f" ]; then
    if [ -n "${MODELS_BASE_URL:-}" ]; then
      url="$MODELS_BASE_URL/$f"
    elif [[ "$f" == phobert-sentiment-* ]]; then
      url="$PHOBERT_BASE_URL/$f"
    elif [ -n "${ZOO_PATH[$f]:-}" ]; then
      url="$ZOO/${ZOO_PATH[$f]}/$f"
    else
      echo "Đặt MODELS_BASE_URL để tải $f, hoặc tự xuất bằng server-python/scripts/export_sentiment_onnx.py" >&2
      echo "(hoặc SKIP_PHOBERT=1)" >&2
      exit 1
    fi
    echo "Tải $f ..."
    download "$url" "$DEST/$f"
  fi
  verify "$f"
done
if [ "${SKIP_PHOBERT:-0}" != "1" ]; then
  mkdir -p "$DEST/$TOK_DIR"
  for t in "${TOK_FILES[@]}"; do
    if [ ! -f "$DEST/$TOK_DIR/$t" ]; then
      echo "Tải $TOK_DIR/$t ..."
      download "https://huggingface.co/$HF_REPO/resolve/$PHOBERT_REVISION/$t" "$DEST/$TOK_DIR/$t"
    fi
    verify "$TOK_DIR/$t"
  done
  # Thứ tự đầu ra của mô hình: 0 Tiêu cực, 1 Tích cực, 2 Trung tính (config.json id2label)
  printf '%s' '["NEGATIVE", "POSITIVE", "NEUTRAL"]' > "$DEST/phobert-sentiment-$MODEL_VERSION-labels.json"
  echo "✓ phobert-sentiment-$MODEL_VERSION-labels.json"
fi
echo "Xong → $DEST"
