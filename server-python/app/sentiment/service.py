"""Điều phối phân tích cảm xúc: tiền xử lý → mô hình → kết quả (plan cảm xúc đánh giá D6, Z04.02).

Chuỗi rỗng sau tiền xử lý (chỉ emoji / URL…) → không chạy mô hình, không gọi lại: backend giữ NULL (UC-AI-07 ngoại lệ).
"""

from app.sentiment.model import SentimentModel
from app.sentiment.preprocess import prepare
from app.sentiment.schemas import SentimentResult


def analyze(model: SentimentModel, texts: list[str]) -> list[SentimentResult | None]:
    """Một kết quả cho mỗi câu (cùng thứ tự); câu rỗng → ``None``. Chạy đồng bộ — gọi trong luồng phụ."""
    prepared = [prepare(t) for t in texts]
    idx = [i for i, p in enumerate(prepared) if p]
    preds = model.predict([prepared[i] for i in idx])
    out: list[SentimentResult | None] = [None] * len(texts)
    for i, p in zip(idx, preds, strict=True):
        out[i] = SentimentResult(label=p.label, score=p.score, model=model.name)
    return out
