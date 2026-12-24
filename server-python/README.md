# Genie AI Worker (`server-python`)

FastAPI chạy nội bộ (chỉ backend gọi tới, header `X-Internal-Token`). Hiện có **pipeline thẩm định KYC** (UC-VND-03 — QR,
MRZ, khớp mặt) và **phân tích cảm xúc đánh giá PhoBERT** (UC-AI-07 — `app/sentiment`, mục cuối). Hợp đồng với backend: ADR 0011 mục 5 + tệp mẫu
`docs/api-tests/kyc-contract/`.

## Chạy

```bash
# Python 3.12 (dự án khóa >=3.12,<3.13) + Tesseract (đọc MRZ)
#   Debian/Ubuntu: sudo apt-get install tesseract-ocr tesseract-ocr-eng
#   macOS:         brew install tesseract
#   Windows:       bộ cài UB Mannheim (github.com/UB-Mannheim/tesseract) — thêm thư mục cài vào PATH
pip install -e ".[dev]"
../scripts/fetch-models.sh                    # YuNet + SFace (opencv_zoo) + PhoBERT cảm xúc, kiểm SHA-256
#   chỉ cần KYC → SKIP_PHOBERT=1 (worker vẫn chạy KYC, /sentiment trả 503) — xem mục Cảm xúc
cp .env.example .env                          # INTERNAL_TOKEN TRÙNG backend; BACKEND_URL; STORAGE_ALLOWED_HOSTS
uvicorn app.main:app --reload --port 8000
```

Không cài được Python 3.12 / Tesseract trên máy: dựng image và chạy test trong container, ví dụ
`docker build -t genie-ai-worker:local . && docker run --rm -p 8000:8000 --env-file .env -v "$PWD/models:/app/models" genie-ai-worker:local`.

Backend gọi worker thật: đặt `AI_WORKER_MODE=http` trong `.env` gốc (mặc định máy dev là `stub` — giả lập trong backend).

Kiểm tra trước commit: `ruff check . && ruff format --check . && pytest` (test `@pytest.mark.models` tự bỏ qua khi thiếu
`models/*.onnx`; CI chạy `pytest -m "not models"`).

## Pipeline (`app/kyc/service.py`)

```
POST /kyc/verify ──202──► nền: tải 3 ảnh song song (core/images: host cho phép, ≤ 12 MB, jpeg/png, trong bộ nhớ)
  → chất lượng (cạnh ngắn ≥ 600 px, độ nét Laplacian)       → UNREADABLE_IMAGE
  → QR mặt trước (cv2.QRCodeDetector, nhiều mức tiền xử lý)   → qr_code · LEGACY_CARD
  → MRZ mặt sau (tesseract stdin, TD1, số kiểm tra 7-3-1)     → mrz
  → luật: QR ↔ MRZ · cấu trúc số CCCD · hạn thẻ 25/40/60      → QR_MRZ_MISMATCH · ID_STRUCTURE_MISMATCH · EXPIRY_RULE_MISMATCH
  → khuôn mặt (YuNet + SFace, chỉ khi biometric_consent)      → face_match · FACE_SCORE_BORDERLINE / LOW · LIVENESS_SUSPECT
  → scoring.assemble (KHÔNG tính điểm) → PATCH {BACKEND_URL}/api/v1/internal/kyc/{id}/result (thử lại 1/2/4 s)
```

- Mỗi bước bọc `try` riêng; quá `KYC_PIPELINE_TIMEOUT_S` (20 s) → gửi phần đã có + `PIPELINE_TIMEOUT`.
- Tối đa `KYC_MAX_CONCURRENCY` (1) hồ sơ cùng lúc; phần CPU chạy trong thread pool. Đo trên thẻ mẫu: ≈ 0.4–0.8 s / hồ sơ,
  RAM ≈ 250 MiB sau khi nạp mô hình.
- **Dữ liệu cá nhân:** ảnh không ghi xuống đĩa (OCR qua `stdin`), không log số CCCD / họ tên / URL ký sẵn / vector mặt
  (`httpx` bị hạ log về WARNING vì tự ghi URL). Test `test_service.py::test_logs_contain_no_personal_data` canh việc này.

## Tín hiệu worker sinh (`app/kyc/signals.py`, ENTITY 1.6)

| Mã | Khi nào | Điểm (backend, mặc định) |
|---|---|---:|
| `UNREADABLE_IMAGE` | ảnh tải / giải mã hỏng, quá nhỏ, quá mờ, không đọc được MRZ | 30 |
| `LEGACY_CARD` | ảnh đạt chất lượng nhưng không có QR | 30 |
| `QR_MRZ_MISMATCH` | số / ngày sinh / giới tính / họ tên QR khác MRZ | 60 |
| `ID_STRUCTURE_MISMATCH` | mã tỉnh, số giới tính – thế kỷ, 2 số năm sinh sai | 40 |
| `EXPIRY_RULE_MISMATCH` | hạn thẻ không đúng mốc 25 / 40 / 60 tuổi | 30 |
| `FACE_SCORE_BORDERLINE` | 0.25 ≤ cosine < 0.363 | 25 |
| `FACE_SCORE_LOW` | cosine < 0.25 | 60 |
| `LIVENESS_SUSPECT` | selfie không có / nhiều mặt, mờ, mặt quá nhỏ, vân moiré | 40 |

`DUPLICATE_ID`, `DECLARED_DATA_MISMATCH` do backend sinh. Worker không quyết định — backend cộng điểm (< 30 tự duyệt,
30–69 duyệt tay, ≥ 70 từ chối, lấy mẫu 5%).

## Ảnh mẫu cho test

`tests/fixtures/build_card.py` dựng thẻ CCCD **giả** (QR sinh từ chuỗi giả, 3 dòng MRZ có số kiểm tra đúng, ô ảnh xám) và
các biến thể xoay / thu nhỏ / tối / mờ. Không đưa giấy tờ thật hay ảnh mặt người thật chưa được đồng ý vào repo.

## Giới hạn đã biết

- `face_duplicate` luôn `null` (cần kho vector mặt — Y-D4); `national_emblem`, `fingerprint` luôn `null` (Y-D5).
- `liveness_score` là điểm chất lượng của một ảnh selfie (Y-D7), không chứng minh có người thật trước máy quay. Trình duyệt chỉ hướng dẫn chụp cho rõ; kiểm người thật bằng nhiều khung hình để cho DATN.
- Tỷ lệ đọc QR / MRZ 100% đo trên **thẻ mẫu tự dựng** (MRZ vẽ bằng DejaVu Sans Mono, không phải OCR-B); ảnh chụp điện thoại
  thật cần đo lại. Ngưỡng mặt SFace chưa hiệu chỉnh vì chưa có bộ ảnh mặt được phép dùng — chỉnh qua `KYC_FACE_*`.

## Cảm xúc đánh giá (`app/sentiment`, UC-AI-07)

Luồng: backend (plan C7) gửi `POST /sentiment {review_id, text, callback_url}` sau khi lưu đánh giá → worker trả `202`,
xếp vào hàng đợi trong tiến trình → gom lô 16 câu, tiền xử lý (NFC, bỏ URL / email, tách từ underthesea) → PhoBERT ONNX
→ `PATCH {BACKEND_URL}/api/v1/internal/reviews/{id}/sentiment {label, score, model}` (thử lại 1 / 4 / 16 giây). Câu không
còn chữ sau tiền xử lý → không gọi lại (backend giữ NULL). Log không chứa nội dung đánh giá.

| Endpoint (header `X-Internal-Token`) | Trả |
|---|---|
| `POST /sentiment` | `202 {accepted: 1}` · thiếu mô hình `503` · hàng đợi đầy `429` |
| `POST /sentiment/batch {items: [...] ≤ 64}` | `202 {accepted: n}` |
| `POST /sentiment/sync` (chỉ để thử / đo) | `200 {label, score, model}` · câu rỗng `422` |
| `GET /health` (không cần token) | `sentiment: ready / missing`, `sentiment_model` |

```bash
../scripts/fetch-models.sh        # ONNX từ GitHub Release models-phobert-sentiment-v1, tokenizer từ Hugging Face; kiểm SHA-256
# Không tải được từ release → tự xuất (venv riêng có torch, không phải venv của worker):
#   uv venv --python 3.12 ../.venv-export && uv pip install --python ../.venv-export torch transformers onnx onnxruntime #     onnxscript huggingface_hub safetensors underthesea --index-url https://download.pytorch.org/whl/cpu #     --extra-index-url https://pypi.org/simple
#   PYTHONPATH=. ../.venv-export/bin/python scripts/export_sentiment_onnx.py --out models
pip install -e ".[dev,eval]"
python scripts/eval_sentiment.py --dataset tgdd   # đo lại chất lượng (bảng dưới)
```

Biến môi trường `SENTIMENT_*`: `.env.example` và `docs/cau-hinh-moi-truong.md` mục 6.8. Chạy cùng backend: đặt
`AI_WORKER_MODE=http`, `AI_WORKER_URL=http://localhost:8000` ở `.env` gốc; `INTERNAL_TOKEN` hai bên phải trùng.

## Cảm xúc đánh giá — chất lượng mô hình (UC-AI-07; plan cảm xúc đánh giá D8, Z05)

**Mô hình:** [`mr4/phobert-base-vi-sentiment-analysis`](https://huggingface.co/mr4/phobert-base-vi-sentiment-analysis)
(commit `e53adac`) — PhoBERT-base (VinAI) fine-tune 3 nhãn trên 31.436 đánh giá sản phẩm tiếng Việt (bộ Kaggle linhlpv).
Mô hình công khai, nhóm không tự huấn luyện; model card cho dùng mọi mục đích và đề nghị ghi nguồn — ghi nguồn ở đây và
trong báo cáo. Xuất ONNX FP32 (`scripts/export_sentiment_onnx.py`): bản INT8 lệch nhãn 5,86 % so với FP32 (> 1 %) nên
không dùng (D3).

**Cách đo:** `python scripts/eval_sentiment.py --dataset tgdd|vsfc` — đúng đường ống của worker (NFC, bỏ URL / email, tách
từ underthesea, ONNX Runtime CPU), trên 2 tập **công khai, khác nguồn huấn luyện**, tải thẳng từ Hugging Face:

| Tập kiểm thử | Câu | Accuracy | Macro-F1 | F1 Tiêu cực | F1 Trung tính | F1 Tích cực | p50 / p95 một câu |
|---|---:|---:|---:|---:|---:|---:|---:|
| Bình luận điện thoại (`anotherpolarbear/vietnamese-sentiment-analysis`, sao 1–2 = Tiêu cực, 3 = Trung tính, 4–5 = Tích cực) | 2.224 | 0,757 | 0,617 | 0,736 | 0,253 | 0,863 | 28 / 64 ms |
| UIT-VSFC (`uitnlp/vietnamese_students_feedback`, phản hồi sinh viên) | 3.166 | 0,766 | 0,638 | 0,735 | 0,272 | 0,908 | 15 / 27 ms |

Máy đo: Intel Core thế hệ 12 (Family 6 Model 154), Windows 11, ONNX Runtime CPU, nửa số lõi; thời gian gồm tiền xử lý.
Container `genie-ai-worker` dùng khoảng 1,0 GB RAM khi đã nạp cả mô hình KYC và cảm xúc (giới hạn Compose 2 GB).

**Lựa chọn tiền xử lý (D1, D9)** — macro-F1 cùng mô hình:

| Tiền xử lý | Bình luận điện thoại | UIT-VSFC |
|---|---:|---:|
| Câu thô (như model card) | 0,597 | 0,583 |
| **Tách từ underthesea (đang dùng)** | **0,617** | **0,638** |
| Tách từ + thay teencode | 0,613 | 0,638 |
| Tách từ + teencode + viết thường | 0,617 | — |

**Tóm tắt cho báo cáo TLCN:** mô hình phân loại tốt hai cực Tích cực / Tiêu cực (F1 0,74–0,91) nhưng yếu ở Trung tính
(F1 ≈ 0,25–0,27) — một phần do nhãn tham chiếu suy từ số sao (đánh giá 3★ thường lẫn khen chê). Vì vậy hệ thống chỉ
dùng kết quả làm **tham khảo**: thống kê của shop chỉ tính `score ≥ 0,6`, hàng chờ kiểm duyệt chỉ ưu tiên `NEGATIVE` với
`score ≥ 0,85`, không tự ẩn đánh giá (UC-AI-07 ràng buộc). Tự fine-tune trên dữ liệu của sàn (cảm xúc theo khía cạnh) để
DATN.
