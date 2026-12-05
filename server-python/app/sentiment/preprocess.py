"""Tiền xử lý đánh giá trước PhoBERT (UC-AI-07 b2; plan cảm xúc đánh giá N1, D1, D9).

Thứ tự: NFC → bỏ URL / email → gộp khoảng trắng → tách từ tiếng Việt (underthesea, ``format="text"`` nối âm tiết bằng
``_`` như PhoBERT cần). Tokenizer cắt 256 token ở ``model.py``.

Mô hình ``mr4/phobert-base-vi-sentiment-analysis`` fine-tune trên câu THÔ (giữ hoa / thường, giữ teencode).
Đo trên 2 tập kiểm thử công khai (``scripts/eval_sentiment.py``, 2026-12-05): tách từ tăng macro-F1 (0,597 → 0,617 và
0,583 → 0,638); thay teencode không giúp (0,617 → 0,613 và 0,638 → 0,638), viết thường cũng không → KHÔNG thay
teencode, KHÔNG viết thường (D9).
"""

import re
import unicodedata

_URL = re.compile(r"(?:https?://|www\.)\S+", re.IGNORECASE)
_EMAIL = re.compile(r"\b[\w.+-]+@[\w-]+\.[\w.-]+\b")
_SPACE = re.compile(r"\s+")
_WORD = re.compile(r"\w", re.UNICODE)


def normalize(text: str) -> str:
    """NFC, bỏ URL / email, gộp khoảng trắng."""
    t = unicodedata.normalize("NFC", text)
    t = _URL.sub(" ", t)
    t = _EMAIL.sub(" ", t)
    return _SPACE.sub(" ", t).strip()


def segment(text: str) -> str:
    """Tách từ tiếng Việt, âm tiết trong một từ nối bằng ``_`` ("sản phẩm" → "sản_phẩm")."""
    from underthesea import word_tokenize

    return word_tokenize(text, format="text")


def prepare(text: str | None) -> str | None:
    """Chuỗi đưa vào tokenizer; không còn chữ / số sau khi làm sạch → ``None`` (không gọi mô hình — D6)."""
    if text is None:
        return None
    t = normalize(text)
    if not _WORD.search(t):
        return None
    return segment(t)
