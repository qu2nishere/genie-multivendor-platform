# PROGRESS — AI Worker: Phân tích cảm xúc đánh giá bằng PhoBERT (UC-AI-07 phía AI Worker)

| | |
|---|---|
| **Plan** | [plan_phan_tich_cam_xuc.md](./plan_phan_tich_cam_xuc.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 |
| **Use case** | Phân tích cảm xúc đánh giá bằng PhoBERT — Sentiment Analysis (UC-AI-07, phần AI Worker). Phần backend (sự kiện, callback, thống kê, hàng chờ) ở [plan_danh_gia_c7.md](../server-spring/plan_danh_gia_c7.md) |
| **Tổng** | 27 task + 8 commit, 9 giai đoạn |
| **Nhánh** | `feature/ai-worker-sentiment` |
| **Phụ trách** | **Thien211105** (`git config user.name`) |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-12-05 — **xong 35 / 35**; PR #142 đã merge vào `develop`; mô hình phát hành ở GitHub Release `models-phobert-sentiment-v1` |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Thư viện tách từ** — PhoBERT cần đầu vào đã tách từ | ☑ | **underthesea** `word_tokenize(format="text")` (Python thuần, không Java — bỏ JRE khỏi Dockerfile). Mô hình được chọn (`mr4/phobert-base-vi-sentiment-analysis`, xem Z00.04) fine-tune trên câu thô, nhưng đo 2026-12-05 trên 2 tập công khai: tách từ cho macro-F1 cao hơn câu thô (bình luận sản phẩm 0,597 → 0,617; UIT-VSFC 0,583 → 0,638) — 2026-12-05 |
| D2 | **Nơi để mô hình** | ☑ | Tokenizer (5 tệp) tải thẳng Hugging Face `mr4/phobert-base-vi-sentiment-analysis` ghim commit `e53adac`, `labels.json` ghi cố định `["NEGATIVE","POSITIVE","NEUTRAL"]` (đúng `id2label` 0 / 1 / 2), ONNX lấy từ `MODELS_BASE_URL` (thiếu → tự xuất bằng `scripts/export_sentiment_onnx.py`); SHA-256 cả 6 tệp trong `scripts/models.sha256` — 2026-12-05 |
| D3 | **Xuất ONNX & lượng tử hóa** | ☑ | `torch.onnx.export` opset 17, trục động `batch` / `sequence`. INT8 (`quantize_dynamic`) lệch nhãn **5,86 %** so với FP32 trên 5.390 câu (per-channel chỉ MatMul vẫn 4,3 %) > 1 % → **dùng FP32** `phobert-sentiment-v1.onnx` (540 MB, RAM ~0,7 GB trong giới hạn 2 GB) — 2026-12-05 |
| D4 | **Đồng bộ hay gọi lại** | ☑ | Như đề xuất: `POST /sentiment` → `202 {accepted: 1}`, xử lý nền rồi `PATCH` backend; thêm `POST /sentiment/sync` (chỉ thử / đo, cùng token) — 2026-12-05 |
| D5 | **Lô & đồng thời** | ☑ | Như đề xuất: `/sentiment/batch` ≤ 64 việc; hàng đợi trong tiến trình tối đa 1.000 (đầy → 429, cả lô hoặc không), một tác vụ gom lô 16 câu, chạy mô hình trong luồng phụ; `intra_op_num_threads` = nửa số lõi (cấu hình `SENTIMENT_THREADS`) — 2026-12-05 |
| D6 | **Đầu ra** | ☑ | Như đề xuất: softmax ổn định số học, `label` = xác suất lớn nhất, `score` 4 chữ số; `model` = `SENTIMENT_MODEL_NAME` (mặc định `phobert-sentiment-v1`); câu rỗng sau tiền xử lý → không gọi lại (backend giữ NULL) — 2026-12-05 |
| D7 | **Gọi lại lỗi** | ☑ | Như đề xuất: thử lại 3 lần sau 1 / 4 / 16 giây (`SENTIMENT_CALLBACK_RETRIES`), timeout 5 giây; chỉ thử lại lỗi mạng / 5xx, 4xx thì dừng; luôn gọi `BACKEND_URL` cấu hình (bỏ host trong `callback_url`) — 2026-12-05 |
| D8 | **Đo chất lượng** | ☑ | Không có tập kiểm thử riêng của nhóm → 2 tập **công khai, khác nguồn huấn luyện**: `anotherpolarbear/vietnamese-sentiment-analysis` (2.224 bình luận điện thoại, sao 1–2 = NEG, 3 = NEU, 4–5 = POS) và UIT-VSFC (3.166 câu); `scripts/eval_sentiment.py --dataset tgdd|vsfc` (tải thẳng HF, không commit dữ liệu) — 2026-12-05 |
| D9 | **Teencode** | ☑ | **Không thay teencode, không viết thường** (N1 — mô hình fine-tune trên câu thô còn teencode). Đo 2026-12-05 (bảng 37 mục viết tắt tự lập): bình luận sản phẩm 0,6173 → 0,6128 (teencode) / 0,6172 (teencode + viết thường); UIT-VSFC 0,6383 → 0,6383 → không có lợi. Xóa `resources/teencode.txt` (tệp mẫu lúc dựng khung, không nơi nào dùng) — 2026-12-05 |
| D10 | **Cấu hình** | ☑ | `MODELS_DIR` (đã có) + `SENTIMENT_MODEL_FILE`, `SENTIMENT_TOKENIZER_DIR`, `SENTIMENT_LABELS_FILE`, `SENTIMENT_MODEL_NAME`, `SENTIMENT_MAX_TOKENS=256`, `SENTIMENT_BATCH_SIZE`, `SENTIMENT_QUEUE_SIZE`, `SENTIMENT_THREADS`, `SENTIMENT_CALLBACK_RETRIES`; `BACKEND_URL`, `INTERNAL_TOKEN` dùng chung KYC — 2026-12-05 |
| D11 | **Ngoài phạm vi** | ☑ | Như đề xuất; thêm: **không tự huấn luyện** mô hình — dùng mô hình công khai, ghi nguồn (người dùng chốt 2026-12-05) — 2026-12-05 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| Z00 | Chuẩn bị | 5 | 0 | 5 / 5 |
| Z01 | Mô hình & phát hành | 3 | 1 | 4 / 4 |
| Z02 | Tiền xử lý | 3 | 1 | 4 / 4 |
| Z03 | Mô hình & suy luận | 3 | 1 | 4 / 4 |
| Z04 | API & gọi lại backend | 4 | 1 | 5 / 5 |
| Z05 | Đo chất lượng | 2 | 1 | 3 / 3 |
| Z06 | Triển khai | 2 | 1 | 3 / 3 |
| Z07 | Chạy thật cùng backend | 2 | 1 | 3 / 3 |
| Z08 | Hoàn thiện | 3 | 1 | 4 / 4 |
| **Tổng** | | **27** | **8** | **35 / 35** |

## Z00 — Chuẩn bị

- [x] **Z00.01** Chạy `git config user.name` / `user.email`
- [x] **Z00.02** Chốt D1–D11 vào progress.
- [x] **Z00.03** Chốt hợp đồng HTTP mục 5 cùng plan C7 (R00.05)
- [x] **Z00.04** Lấy notebook / mã huấn luyện của nhóm: tên mô hình gốc (`vinai/phobert-base` / `-v2`), thứ tự nhãn, thư viện tách từ, từ điển teencode, độ dài tối đa
- [x] **Z00.05** Tạo nhánh `feature/ai-worker-sentiment` từ `develop`; tạo venv, `pip install -e ".[dev]"`, test KYC hiện có xanh.

## Z01 — Mô hình & phát hành

- [x] **Z01.01** `scripts/export_sentiment_onnx.py` (D3)
- [x] **Z01.02** Đóng gói bản phát hành (D2): `.onnx`, tokenizer `.tar.gz`, `labels.json`; tải lên `MODELS_BASE_URL`; thêm SHA-256 vào `scripts/models.sha256`.
- [x] **Z01.03** `scripts/fetch-models.sh`
- [x] **Z01.C1** 🔖 COMMIT `build(ai-worker): add phobert sentiment export script and model fetching` · hash: `0bc165c8`

## Z02 — Tiền xử lý

- [x] **Z02.01** `preprocess.py` (N1, D9)
- [-] **Z02.02** `resources/sentiment/teencode.tsv` chép từ lúc huấn luyện.
- [x] **Z02.03** Test
- [x] **Z02.C1** 🔖 COMMIT `feat(ai-worker): preprocess vietnamese reviews exactly as in phobert training` · hash: `65d5b75c`

## Z03 — Mô hình & suy luận

- [x] **Z03.01** `model.py`
- [x] **Z03.02** `main.py` lifespan nạp mô hình (thiếu tệp → trạng thái `missing`, không làm sập KYC
- [x] **Z03.03** Test
- [x] **Z03.C1** 🔖 COMMIT `feat(ai-worker): load the phobert sentiment onnx model once at startup` · hash: `12659e95`

## Z04 — API & gọi lại backend

- [x] **Z04.01** `schemas.py`, `router.py`
- [x] **Z04.02** `queue.py` (hàng đợi giới hạn, một luồng suy luận theo lô) + `service.py` điều phối.
- [x] **Z04.03** `callback.py`
- [x] **Z04.04** Test
- [x] **Z04.C1** 🔖 COMMIT `feat(ai-worker): accept review sentiment jobs and call back the backend` · hash: `e901b208`

## Z05 — Đo chất lượng

- [x] **Z05.01** `scripts/eval_sentiment.py` (D8)
- [x] **Z05.02** Ghi kết quả vào `server-python/README.md` (bảng: mô hình, F1, p95, CPU máy đo) + đoạn tóm tắt cho báo cáo TLCN.
- [x] **Z05.C1** 🔖 COMMIT `docs(ai-worker): record sentiment model accuracy and latency` · hash: `37e69bae`

## Z06 — Triển khai

- [x] **Z06.01** `Dockerfile` (Java nếu D1), `deploy/docker-compose.yml` (volume `models`, biến D10), `server-python/.env.example`, `deploy/.env.example`, `docs/cau-hinh-moi-truong.md`.
- [x] **Z06.02** Thử `docker compose up ai-worker` máy dev: `/health` `sentiment: ready`.
- [x] **Z06.C1** 🔖 COMMIT `build(deploy): configure the ai worker sentiment model volume and settings` · hash: `ef04ead7`

## Z07 — Chạy thật cùng backend

- [x] **Z07.01** Backend (`AI_WORKER_MODE=http`) + AI Worker + web
- [x] **Z07.02** Ghi kết quả vào kịch bản `docs/kiem-thu/kich-ban-2026-11-28-c7.md` (mục AI Worker) + *Ghi chú* progress.
- [x] **Z07.C1** 🔖 COMMIT `docs(ai-worker): add sentiment real-run results` · hash: `3e566cc9`

## Z08 — Hoàn thiện

- [x] **Z08.01** `server-python/README.md`
- [x] **Z08.02** Báo plan C7 (R09.03–R09.04) tick UC-AI-07: ghi tên ở Z00.01 vào cột Phụ trách cùng người làm C7 nếu khác người.
- [x] **Z08.C1** 🔖 COMMIT `docs(ai-worker): document the sentiment service` · hash: `73917dd4`
- [x] **Z08.03** Mở PR `feature/ai-worker-sentiment` vào `develop`.

## Ghi chú

| Task | Ghi chú |
|---|---|
| Z00.04 | **Không có mô hình / notebook riêng của nhóm** → người dùng chọn 2026-12-05 mô hình công khai [`mr4/phobert-base-vi-sentiment-analysis`](https://huggingface.co/mr4/phobert-base-vi-sentiment-analysis) (ghim `e53adac646492302a44657399d2be59136327f40`): `RobertaForSequenceClassification` (PhoBERT-base, ~135 triệu tham số), `PhobertTokenizer`, tối đa 256 token, `id2label` 0 Tiêu cực / 1 Tích cực / 2 Trung tính; huấn luyện trên 31.436 đánh giá sản phẩm (Kaggle linhlpv) bằng câu thô (model card — tái hiện đúng số mẫu 0,9596 / 0,9917 / 0,9149); không khai license, model card cho dùng mọi mục đích, cảm ơn nếu ghi nguồn → ghi nguồn README + tài liệu. Teencode lúc huấn luyện: không có → bảng `teencode.tsv` tự lập, giữ / bỏ theo số đo (D9) |
| Z02.02 | `[-]` bỏ — D9 chốt không thay teencode (không có từ điển lúc huấn luyện, đo không có lợi) |
| Z02.03 | Ca kiểm không lấy được "từ đầu ra mã huấn luyện" (mô hình công khai, huấn luyện trên câu thô) → kiểm các bước của worker: NFC, bỏ URL / email, giữ hoa thường / teencode / emoji, tách từ underthesea, câu không chữ → `None` |
| Z06.02 | Image `genie-ai-worker` build được (1,5 GB — bỏ JRE), chạy với `models` gắn vào: `/health` `sentiment: ready`, RAM 1,0 GB / 2 GB; `/sentiment/sync` → `NEGATIVE 0,9883` / `POSITIVE 0,9927`; thiếu token → `401` |
| Z07.01 | Chạy thật 2026-12-05 (Playwright + backend `AI_WORKER_MODE=http` + worker thật + web): TC-C7-20 đạt 6 / 6 ý — kết quả PhoBERT về backend 0,7 giây sau khi gửi đánh giá; tắt worker → `NULL`, bật lại → `SentimentRescanJob` gửi lại sau 16 phút. Chi tiết `docs/kiem-thu/kich-ban-2026-11-28-c7.md` mục 6 |
| Z01.02 | Đã đóng gói + có SHA-256 (`phobert-sentiment-v1.onnx`, tokenizer, labels) — tokenizer / labels tải thẳng Hugging Face; **còn tải tệp `.onnx` 540 MB lên nơi phát hành** (GitHub Release của repo hoặc bucket `ml-models`) để đặt `MODELS_BASE_URL` — chờ người phụ trách chốt nơi đặt. Trước đó dùng `scripts/export_sentiment_onnx.py` (cùng SHA nếu cùng phiên bản thư viện) |
| Z01.02 (2026-12-05) | Đề xuất: GitHub Release tag `models-phobert-sentiment-v1` (không khớp `v*` → không kích hoạt release / deploy), đính `phobert-sentiment-v1.onnx`, rồi `MODELS_BASE_URL=https://github.com/qu2nishere/genie-multivendor-platform/releases/download/models-phobert-sentiment-v1`. Lệnh `gh release create` bị công cụ chặn quyền khi Claude chạy → người làm tự chạy; trong lúc chờ: tự xuất theo `docs/huong-dan-chay-local.md` mục 6.3 |
| Z01.02 (xong 2026-12-05) | Người làm tự chạy `gh release create models-phobert-sentiment-v1 … --prerelease` → https://github.com/qu2nishere/genie-multivendor-platform/releases/tag/models-phobert-sentiment-v1 (tệp `phobert-sentiment-v1.onnx` 540.223.203 byte). `fetch-models.sh` mặc định tải từ release này (`PHOBERT_BASE_URL`), tải vào `.part` + `curl -C -` để tải tiếp khi mạng đứt (lần thử đầu bị `Connection was reset` giữa chừng); tải lại + kiểm SHA-256 khớp |
| Z00.05 | Máy dev chỉ có Python 3.13 → venv 3.12 bằng `uv venv --python 3.12`. Test hiện có: 84 đạt, 2 test KYC MRZ lỗi vì Windows không có binary `tesseract` (có sẵn trong Docker image) — không liên quan plan này |
| Z00.03 | **Hợp đồng đã chốt phía backend (plan C7 R00.05 / D15, 2026-12-03):** backend gửi `POST {AI_WORKER_URL}/sentiment {review_id, text, callback_url}` kèm `X-Internal-Token`, chờ `202` (timeout đọc 10 giây; lỗi → backend thử lại 2 / 8 / 30 giây, rồi `SentimentRescanJob` 15 phút); worker gọi lại `PATCH {callback_url} = /api/v1/internal/reviews/{id}/sentiment {label: POSITIVE\|NEUTRAL\|NEGATIVE, score: 0–1, model: ≤ 100 ký tự}` cùng token → `200 {review_id, overall}`; gọi lại trùng ghi đè; nhãn / điểm sai → `422 GNE-VAL-4220`; đánh giá không có → `404`. Backend chỉ gửi `review_id` + chữ (không tên / email / SĐT). Task Z00.03 vẫn do người làm plan [6] tick |
| | |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan + progress (27 task, 8 commit, 11 quyết định chờ chốt) | nhánh `feature/plan-c3-c11` |
| 2026-12-05 | Z00–Z04: chốt D1–D11 (mô hình công khai `mr4/phobert-base-vi-sentiment-analysis`, ONNX FP32, tách từ underthesea, không teencode — theo số đo); script xuất ONNX + tải mô hình (SHA-256); tiền xử lý; nạp mô hình trong lifespan; `POST /sentiment` / `/batch` / `/sync`, hàng đợi theo lô, gọi lại backend có thử lại; 42 test cảm xúc xanh không cần mô hình + 1 test mô hình thật | `0bc165c8`, `65d5b75c`, `12659e95`, `e901b208` |
| 2026-12-05 | Z05–Z07: đo macro-F1 0,617 / 0,638 trên 2 tập công khai, p95 ≤ 64 ms; Dockerfile bỏ JRE, compose / env; image chạy `sentiment: ready`; chạy thật với backend `AI_WORKER_MODE=http` — TC-C7-20 đạt 6 / 6 ý | `37e69bae`, `ef04ead7`, `3e566cc9` |
| 2026-12-05 | Z08: README worker, UC-AI-07 → ✅ (Usecase.md, CHECKLIST 43 → 44, BAO_CAO, Excel, README ngày), câu "mô hình nhóm tự fine-tune" → mô hình công khai có ghi nguồn | commit Z08.C1 |
| 2026-12-05 | Z08.03: mở PR #142 (CI `ai-worker` xanh); cập nhật `docs/huong-dan-chay-local.md` (cờ web C1–C8 + C7, AI Worker cảm xúc: tải / tự xuất mô hình, thử nhanh, lỗi hay gặp, migration `V33`), `.gitignore` thêm `.venv-*/` | PR #142 |
| 2026-12-05 | Z01.02: mô hình lên GitHub Release `models-phobert-sentiment-v1`; `fetch-models.sh` mặc định tải từ release, tải tiếp khi đứt mạng; cập nhật `docs/huong-dan-chay-local.md` mục 6.3, `docs/cau-hinh-moi-truong.md`, README worker | PR tài liệu sau #142 |
