"""Đo chất lượng + tốc độ mô hình cảm xúc đúng đường ống của worker (plan cảm xúc đánh giá D8, Z05.01) — chạy tay.

Dùng ``preprocess.prepare`` + ``SentimentModel`` (ONNX trong ``MODELS_DIR``) như khi chạy thật. Tập kiểm thử công khai,
KHÔNG trùng dữ liệu huấn luyện của mô hình (Kaggle linhlpv), tải thẳng từ Hugging Face (cần ``pandas`` + ``pyarrow``)::

    python scripts/eval_sentiment.py --dataset tgdd   # bình luận điện thoại, sao 1–2 NEG, 3 NEU, 4–5 POS
    python scripts/eval_sentiment.py --dataset vsfc     # UIT-VSFC (phản hồi sinh viên, 3 nhãn)
    python scripts/eval_sentiment.py --csv file.csv     # CSV cột text,label (label ∈ NEGATIVE / NEUTRAL / POSITIVE)

In accuracy, macro-F1, F1 từng nhãn, ma trận nhầm lẫn, p50 / p95 thời gian một câu (lô 1, CPU).
``--limit`` lấy N câu đầu.
"""

import argparse
import csv
import platform
import statistics
import time
from pathlib import Path

import numpy as np

from app.core.config import get_settings
from app.sentiment import model as model_mod
from app.sentiment.preprocess import prepare

LABELS = ["NEGATIVE", "NEUTRAL", "POSITIVE"]
HF = "https://huggingface.co/api/datasets/{}/parquet/default/test/0.parquet"


def load_dataset(name: str) -> list[tuple[str, str]]:
    import pandas as pd

    if name == "tgdd":
        df = pd.read_parquet(HF.format("anotherpolarbear/vietnamese-sentiment-analysis"))
        star = {1: "NEGATIVE", 2: "NEGATIVE", 3: "NEUTRAL", 4: "POSITIVE", 5: "POSITIVE"}
        return [(str(t), star[int(s)]) for t, s in zip(df["comment"], df["label"], strict=True)]
    if name == "vsfc":
        df = pd.read_parquet(HF.format("uitnlp/vietnamese_students_feedback"))
        lab = {0: "NEGATIVE", 1: "NEUTRAL", 2: "POSITIVE"}
        return [(str(t), lab[int(s)]) for t, s in zip(df["sentence"], df["sentiment"], strict=True)]
    raise SystemExit(f"dataset lạ: {name}")


def load_csv(path: Path) -> list[tuple[str, str]]:
    with path.open(encoding="utf-8") as f:
        return [(r["text"], r["label"].strip().upper()) for r in csv.DictReader(f)]


def report(gold: list[str], pred: list[str]) -> dict:
    idx = {k: i for i, k in enumerate(LABELS)}
    cm = np.zeros((3, 3), dtype=int)
    for g, p in zip(gold, pred, strict=True):
        cm[idx[g], idx[p]] += 1
    f1 = {}
    for k, i in idx.items():
        tp = cm[i, i]
        prec = tp / cm[:, i].sum() if cm[:, i].sum() else 0.0
        rec = tp / cm[i, :].sum() if cm[i, :].sum() else 0.0
        f1[k] = 2 * prec * rec / (prec + rec) if prec + rec else 0.0
    return {
        "accuracy": float(np.trace(cm) / cm.sum()),
        "macro_f1": float(np.mean(list(f1.values()))),
        "f1": f1,
        "cm": cm,
    }


def main() -> None:
    ap = argparse.ArgumentParser()
    src = ap.add_mutually_exclusive_group(required=True)
    src.add_argument("--dataset", choices=["tgdd", "vsfc"])
    src.add_argument("--csv", type=Path)
    ap.add_argument("--limit", type=int)
    ap.add_argument("--batch", type=int, default=16)
    ap.add_argument("--latency-samples", type=int, default=200)
    args = ap.parse_args()

    model = model_mod.load(get_settings())
    if model is None:
        raise SystemExit("Chưa có mô hình — chạy scripts/fetch-models.sh hoặc scripts/export_sentiment_onnx.py")
    rows = load_dataset(args.dataset) if args.dataset else load_csv(args.csv)
    rows = rows[: args.limit] if args.limit else rows

    prepared = [(prepare(t), g) for t, g in rows]
    kept = [(p, g) for p, g in prepared if p]
    pred: list[str] = []
    for i in range(0, len(kept), args.batch):
        pred += [p.label for p in model.predict([t for t, _ in kept[i : i + args.batch]])]
    r = report([g for _, g in kept], pred)

    times = []
    for t, _ in rows[: args.latency_samples]:
        t0 = time.perf_counter()
        p = prepare(t)
        if p:
            model.predict([p])
        times.append((time.perf_counter() - t0) * 1000)
    q = statistics.quantiles(times, n=20)

    print(f"Mô hình: {model.name} · tập: {args.dataset or args.csv} · {len(kept)} / {len(rows)} câu có chữ")
    print(f"accuracy {r['accuracy']:.4f} · macro-F1 {r['macro_f1']:.4f}")
    print("F1: " + ", ".join(f"{k} {v:.4f}" for k, v in r["f1"].items()))
    print("Ma trận nhầm lẫn (hàng = nhãn thật, cột = dự đoán; NEG / NEU / POS):")
    for k, row in zip(LABELS, r["cm"], strict=True):
        print(f"  {k:<8} {row.tolist()}")
    print(f"Thời gian một câu (tiền xử lý + mô hình, lô 1): p50 {statistics.median(times):.0f} ms · p95 {q[18]:.0f} ms")
    print(f"Máy đo: {platform.processor() or platform.machine()} · {platform.system()} {platform.release()}")


if __name__ == "__main__":
    main()
