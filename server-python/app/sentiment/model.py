"""PhoBERT cảm xúc (ONNX Runtime CPU) + tokenizer — nạp MỘT lần trong lifespan (plan cảm xúc đánh giá N4, D6, Z03.01).

``predict`` nhận chuỗi ĐÃ tiền xử lý (``preprocess.prepare``), cắt ``sentiment_max_tokens`` token, softmax ổn định
số học; nhãn = xác suất lớn nhất, ``score`` = xác suất đó (4 chữ số). Thiếu tệp / lỗi nạp → ``None``: worker vẫn
chạy KYC, ``/sentiment`` trả 503.
"""

import json
import logging
import os
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import numpy as np

from app.core.config import Settings

log = logging.getLogger(__name__)


@dataclass(frozen=True)
class Prediction:
    label: str
    score: float


class SentimentModel:
    def __init__(self, session: Any, tokenizer: Any, labels: list[str], name: str, max_tokens: int = 256):
        self.session = session
        self.tokenizer = tokenizer
        self.labels = labels
        self.name = name
        self.max_tokens = max_tokens
        self._inputs = [i.name for i in session.get_inputs()]

    def predict(self, texts: list[str]) -> list[Prediction]:
        if not texts:
            return []
        enc = self.tokenizer(texts, truncation=True, max_length=self.max_tokens, padding=True, return_tensors="np")
        feed = {k: np.asarray(enc[k], dtype=np.int64) for k in self._inputs if k in enc}
        logits = np.asarray(self.session.run(None, feed)[0], dtype=np.float64)
        probs = softmax(logits)
        best = probs.argmax(axis=-1)
        return [Prediction(self.labels[int(b)], round(float(p[b]), 4)) for b, p in zip(best, probs, strict=True)]


def softmax(logits: np.ndarray) -> np.ndarray:
    z = logits - logits.max(axis=-1, keepdims=True)
    e = np.exp(z)
    return e / e.sum(axis=-1, keepdims=True)


def load(settings: Settings) -> SentimentModel | None:
    d = Path(settings.models_dir)
    model_path = d / settings.sentiment_model_file
    tok_dir = d / settings.sentiment_tokenizer_dir
    labels_path = d / settings.sentiment_labels_file
    if not model_path.is_file() or not tok_dir.is_dir() or not labels_path.is_file():
        log.warning("Thiếu mô hình cảm xúc trong %s — /sentiment sẽ trả 503", d)
        return None
    try:
        import onnxruntime as ort
        from transformers import AutoTokenizer

        opts = ort.SessionOptions()
        opts.intra_op_num_threads = settings.sentiment_threads or max(1, (os.cpu_count() or 2) // 2)
        session = ort.InferenceSession(str(model_path), sess_options=opts, providers=["CPUExecutionProvider"])
        tokenizer = AutoTokenizer.from_pretrained(str(tok_dir))
        labels = json.loads(labels_path.read_text(encoding="utf-8"))
        model = SentimentModel(session, tokenizer, labels, settings.sentiment_model_name, settings.sentiment_max_tokens)
        log.info("Đã nạp mô hình cảm xúc", extra={"model": model.name, "labels": labels})
        return model
    except Exception as e:  # noqa: BLE001 — tệp hỏng không được làm sập KYC (N4)
        log.warning("Không nạp được mô hình cảm xúc: %s", e)
        return None
