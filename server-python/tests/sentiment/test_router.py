"""POST /sentiment, /sentiment/batch, /sentiment/sync + /health (plan cảm xúc đánh giá D4, D5, N2, N4; Z04.04)."""

import json

import pytest
import respx
from fastapi.testclient import TestClient

from app.core.config import get_settings
from app.main import app
from app.sentiment.queue import SentimentQueue
from tests.sentiment.fakes import fake_model

H = {"X-Internal-Token": "t0k"}
BACKEND = "http://backend:8080/api/v1/internal/reviews/{}/sentiment"


@pytest.fixture
def worker(monkeypatch, tmp_path):
    monkeypatch.setenv("INTERNAL_TOKEN", "t0k")
    monkeypatch.setenv("BACKEND_URL", "http://backend:8080")
    monkeypatch.setenv("MODELS_DIR", str(tmp_path))  # không có mô hình thật
    get_settings.cache_clear()
    with TestClient(app) as c:
        yield c
    get_settings.cache_clear()


def _with_fake_model(client, maxsize=100):
    from app.sentiment import callback

    q = SentimentQueue(fake_model(), lambda rid, res: callback.send(rid, res, get_settings()), maxsize=maxsize)
    client.app.state.sentiment_queue = q
    client.portal.call(q.start)
    return q


def test_requires_internal_token(worker):
    assert worker.post("/sentiment", json={"review_id": 1, "text": "tốt"}).status_code == 401
    assert (
        worker.post("/sentiment", json={"review_id": 1, "text": "tốt"}, headers={"X-Internal-Token": "x"}).status_code
        == 401
    )


def test_missing_model_returns_503_and_health_says_missing(worker):
    assert worker.post("/sentiment", json={"review_id": 1, "text": "tốt"}, headers=H).status_code == 503
    assert worker.post("/sentiment/sync", json={"review_id": 1, "text": "tốt"}, headers=H).status_code == 503
    body = worker.get("/health").json()
    assert body["status"] == "UP" and body["sentiment"] == "missing"


def test_sync_returns_label_score_and_model(worker):
    _with_fake_model(worker)
    r = worker.post("/sentiment/sync", json={"review_id": 1, "text": "Sp ko dc tốt"}, headers=H)
    assert r.status_code == 200
    assert r.json() == {"label": "POSITIVE", "score": r.json()["score"], "model": "phobert-test"}
    assert worker.post("/sentiment/sync", json={"review_id": 1, "text": "👍"}, headers=H).status_code == 422


@respx.mock
def test_accepts_and_calls_back_backend_not_the_given_callback_host(worker):
    q = _with_fake_model(worker)
    route = respx.patch(BACKEND.format(9001)).respond(200, json={"data": {}})
    body = {"review_id": 9001, "text": "Hàng tệ, giao chậm", "callback_url": "http://evil.example/x"}
    r = worker.post("/sentiment", json=body, headers=H)
    assert r.status_code == 202 and r.json() == {"accepted": 1}
    worker.portal.call(q.drain)
    assert route.call_count == 1
    sent = json.loads(route.calls[0].request.content)
    assert sent["label"] == "NEGATIVE" and sent["model"] == "phobert-test"


def test_validation_and_batch_limits(worker):
    _with_fake_model(worker)
    assert worker.post("/sentiment", json={"review_id": 0, "text": "a"}, headers=H).status_code == 422
    items = [{"review_id": i + 1, "text": "tốt"} for i in range(65)]
    assert worker.post("/sentiment/batch", json={"items": items}, headers=H).status_code == 422
    r = worker.post("/sentiment/batch", json={"items": items[:3]}, headers=H)
    assert r.status_code == 202 and r.json() == {"accepted": 3}


def test_full_queue_returns_429(worker):
    q = _with_fake_model(worker, maxsize=1)
    worker.portal.call(q.stop)  # dừng tiêu thụ để hàng đợi đầy
    assert worker.post("/sentiment", json={"review_id": 1, "text": "tốt"}, headers=H).status_code == 202
    assert worker.post("/sentiment", json={"review_id": 2, "text": "tốt"}, headers=H).status_code == 429
