"""Xuất mô hình cảm xúc PhoBERT sang ONNX + lượng tử hóa INT8 (plan cảm xúc đánh giá D3, Z01.01).

Chạy tay, KHÔNG chạy trong CI. Mô hình gốc: ``mr4/phobert-base-vi-sentiment-analysis`` (Hugging Face, ghim commit —
D2), PhoBERT-base fine-tune trên 31.436 đánh giá sản phẩm tiếng Việt. Cần ``torch`` + ``transformers`` + ``onnx`` +
``onnxruntime`` (venv riêng, không nằm trong phụ thuộc của worker)::

    python scripts/export_sentiment_onnx.py --out models [--compare data.csv]

Tạo ``phobert-sentiment-v1.onnx`` (FP32), ``phobert-sentiment-v1-int8.onnx``, thư mục
``phobert-sentiment-v1-tokenizer/`` và ``phobert-sentiment-v1-labels.json`` (nhãn theo đúng thứ tự đầu ra).
``--compare`` (CSV cột ``text``) in tỉ lệ câu INT8 cho nhãn khác FP32 — lệch > 1 % thì dùng
bản FP32 (D3). Đo 2026-12-05 trên 5.390 câu: INT8 lệch 5,86 % (per-channel chỉ MatMul vẫn 4,3 %) → worker dùng
bản FP32 ``phobert-sentiment-v1.onnx``.
"""

import argparse
import json
import shutil
from pathlib import Path

REPO = "mr4/phobert-base-vi-sentiment-analysis"
REVISION = "e53adac646492302a44657399d2be59136327f40"
VERSION = "v1"
# id2label gốc là tiếng Việt → đổi sang nhãn API (API_SPEC 12.1)
LABEL_MAP = {"Tiêu cực": "NEGATIVE", "Tích cực": "POSITIVE", "Trung tính": "NEUTRAL"}
TOKENIZER_FILES = ["vocab.txt", "bpe.codes", "added_tokens.json", "special_tokens_map.json", "tokenizer_config.json"]


def export(out: Path) -> dict[str, Path]:
    import torch
    from huggingface_hub import snapshot_download
    from onnxruntime.quantization import QuantType, quantize_dynamic
    from transformers import AutoModelForSequenceClassification, AutoTokenizer

    patterns = ["*.json", "*.txt", "bpe.codes", "*.safetensors"]
    src = Path(snapshot_download(REPO, revision=REVISION, allow_patterns=patterns))
    tok = AutoTokenizer.from_pretrained(src)
    model = AutoModelForSequenceClassification.from_pretrained(src).eval()
    out.mkdir(parents=True, exist_ok=True)

    fp32 = out / f"phobert-sentiment-{VERSION}.onnx"
    dummy = tok(["Hàng đẹp , giao nhanh"], return_tensors="pt")
    torch.onnx.export(
        model,
        (dummy["input_ids"], dummy["attention_mask"]),
        str(fp32),
        input_names=["input_ids", "attention_mask"],
        output_names=["logits"],
        dynamic_axes={
            "input_ids": {0: "batch", 1: "sequence"},
            "attention_mask": {0: "batch", 1: "sequence"},
            "logits": {0: "batch"},
        },
        opset_version=17,
        dynamo=False,
    )
    int8 = out / f"phobert-sentiment-{VERSION}-int8.onnx"
    quantize_dynamic(str(fp32), str(int8), weight_type=QuantType.QInt8)

    tok_dir = out / f"phobert-sentiment-{VERSION}-tokenizer"
    tok_dir.mkdir(exist_ok=True)
    for name in TOKENIZER_FILES:
        shutil.copy(src / name, tok_dir / name)
    labels = [LABEL_MAP[model.config.id2label[i]] for i in range(model.config.num_labels)]
    labels_path = out / f"phobert-sentiment-{VERSION}-labels.json"
    labels_path.write_text(json.dumps(labels), encoding="utf-8")
    print("labels:", labels)
    return {"fp32": fp32, "int8": int8, "tokenizer": tok_dir}


def compare(paths: dict[str, Path], csv: Path) -> float:
    """Tỉ lệ câu mà INT8 cho nhãn khác FP32 (cùng tiền xử lý của worker)."""
    import csv as csvlib

    import numpy as np
    import onnxruntime as ort
    from transformers import AutoTokenizer

    from app.sentiment.preprocess import prepare

    tok = AutoTokenizer.from_pretrained(paths["tokenizer"])
    sessions = {k: ort.InferenceSession(str(paths[k]), providers=["CPUExecutionProvider"]) for k in ("fp32", "int8")}
    with csv.open(encoding="utf-8") as f:
        texts = [p for p in (prepare(r["text"]) for r in csvlib.DictReader(f)) if p]
    diff = 0
    for i in range(0, len(texts), 32):
        enc = tok(texts[i : i + 32], truncation=True, max_length=256, padding=True, return_tensors="np")
        feed = {k: enc[k].astype(np.int64) for k in ("input_ids", "attention_mask")}
        a = sessions["fp32"].run(None, feed)[0].argmax(-1)
        b = sessions["int8"].run(None, feed)[0].argmax(-1)
        diff += int((a != b).sum())
    rate = diff / max(1, len(texts))
    print(f"INT8 khác FP32: {diff} / {len(texts)} câu = {rate:.2%} (ngưỡng 1 %)")
    return rate


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", type=Path, default=Path("models"))
    ap.add_argument("--compare", type=Path)
    args = ap.parse_args()
    paths = export(args.out)
    for k in ("fp32", "int8"):
        print(k, paths[k], f"{paths[k].stat().st_size / 1e6:.0f} MB")
    if args.compare:
        compare(paths, args.compare)
