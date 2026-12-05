"""Phiên ONNX + tokenizer giả cho test cảm xúc — không cần models/*.onnx (plan cảm xúc đánh giá N6)."""

from dataclasses import dataclass, field

import numpy as np

from app.sentiment.model import SentimentModel

LABELS = ["NEGATIVE", "POSITIVE", "NEUTRAL"]  # đúng thứ tự đầu ra của mr4/phobert-base-vi-sentiment-analysis


@dataclass
class _Input:
    name: str


class FakeTokenizer:
    """Mỗi chữ = một token; ghi lại ``max_length`` để test kiểm việc cắt."""

    def __init__(self):
        self.calls: list[dict] = []

    def __call__(self, texts, truncation, max_length, padding, return_tensors):
        self.calls.append({"texts": list(texts), "max_length": max_length, "truncation": truncation})
        lens = [min(len(t.split()) + 2, max_length) for t in texts]
        width = max(lens)
        ids = np.zeros((len(texts), width), dtype=np.int64)
        mask = np.zeros((len(texts), width), dtype=np.int64)
        for i, n in enumerate(lens):
            ids[i, :n] = 5
            mask[i, :n] = 1
        return {"input_ids": ids, "attention_mask": mask, "token_type_ids": np.zeros_like(ids)}


@dataclass
class FakeSession:
    """Câu có "tệ" → NEGATIVE, "tốt" → POSITIVE, còn lại NEUTRAL (logits lớn để thử softmax ổn định)."""

    tokenizer: FakeTokenizer
    runs: list[list[str]] = field(default_factory=list)

    def get_inputs(self):
        return [_Input("input_ids"), _Input("attention_mask")]

    def run(self, _outputs, feed):
        assert set(feed) == {"input_ids", "attention_mask"}
        assert feed["input_ids"].dtype == np.int64
        texts = self.tokenizer.calls[-1]["texts"]
        self.runs.append(texts)
        rows = []
        for t in texts:
            if "tệ" in t:
                rows.append([1000.0, 0.0, 0.0])
            elif "tốt" in t:
                rows.append([0.0, 3.0, 1.0])
            else:
                rows.append([0.0, 0.0, 2.0])
        return [np.array(rows, dtype=np.float32)]


def fake_model(max_tokens: int = 256) -> SentimentModel:
    tok = FakeTokenizer()
    return SentimentModel(FakeSession(tok), tok, LABELS, "phobert-test", max_tokens)
