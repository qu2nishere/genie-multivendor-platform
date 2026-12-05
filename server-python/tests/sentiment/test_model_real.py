"""Mô hình PhoBERT thật (``@pytest.mark.models`` — tự bỏ qua khi thiếu tệp, CI không tải mô hình — N6).

Ba câu mẫu của model card ``mr4/phobert-base-vi-sentiment-analysis`` phải ra đúng nhãn qua đường ống của worker.
"""

from pathlib import Path

import pytest

from app.core.config import Settings
from app.sentiment import model as model_mod
from app.sentiment.preprocess import prepare

MODELS = Path(__file__).resolve().parents[2] / "models"
S = Settings(models_dir=str(MODELS))
has_model = (MODELS / S.sentiment_model_file).is_file() and (MODELS / S.sentiment_tokenizer_dir).is_dir()


@pytest.mark.models
@pytest.mark.skipif(not has_model, reason="thiếu mô hình cảm xúc — chạy scripts/fetch-models.sh")
def test_real_model_matches_model_card_examples():
    m = model_mod.load(S)
    assert m is not None and m.labels == ["NEGATIVE", "POSITIVE", "NEUTRAL"]
    texts = [
        "Thời tiết hôm nay không được đẹp, trời mưa và lạnh.",
        "Hôm nay đi làm thật vui, ăn uống thật ngon.",
        "Bình thường. Không có gì đặc biệt.",
        "Hàng tệ, giao chậm, hộp bị móp",
    ]
    out = m.predict([prepare(t) for t in texts])
    assert [p.label for p in out] == ["NEGATIVE", "POSITIVE", "NEUTRAL", "NEGATIVE"]
    assert all(p.score > 0.6 for p in out)
