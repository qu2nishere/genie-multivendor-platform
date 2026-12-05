"""SentimentModel với phiên ONNX giả (plan cảm xúc đánh giá N6, Z03.03)."""

import numpy as np

from app.core.config import Settings
from app.sentiment import model as model_mod
from app.sentiment.model import softmax
from tests.sentiment.fakes import fake_model


def test_predicts_label_and_rounded_score_per_text():
    m = fake_model()
    out = m.predict(["hàng tệ", "rất tốt", "bình thường"])
    assert [p.label for p in out] == ["NEGATIVE", "POSITIVE", "NEUTRAL"]
    assert out[0].score == 1.0  # logits 1000 — softmax không tràn số
    assert out[1].score == round(float(np.exp(3) / (1 + np.exp(3) + np.exp(1))), 4)
    assert all(0 <= p.score <= 1 for p in out)


def test_batch_and_truncation_passed_to_tokenizer():
    m = fake_model(max_tokens=8)
    long_text = " ".join(["chữ"] * 500)
    out = m.predict([long_text, "tốt"])
    assert len(out) == 2
    call = m.tokenizer.calls[-1]
    assert call["max_length"] == 8 and call["truncation"] is True
    assert m.session.runs[-1] == [long_text, "tốt"]


def test_empty_input_does_not_run_the_model():
    m = fake_model()
    assert m.predict([]) == []
    assert m.session.runs == []


def test_softmax_is_numerically_stable():
    p = softmax(np.array([[1e4, 0.0, -1e4]]))
    assert np.isfinite(p).all()
    assert abs(p.sum() - 1) < 1e-9


def test_load_returns_none_when_files_missing(tmp_path):
    assert model_mod.load(Settings(models_dir=str(tmp_path))) is None
