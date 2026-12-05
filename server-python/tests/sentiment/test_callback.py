"""Gọi lại backend có thử lại 1 / 4 / 16 giây (plan cảm xúc đánh giá D7; Z04.04)."""

import json

import httpx
import respx

from app.core.config import Settings
from app.sentiment.callback import send
from app.sentiment.schemas import SentimentResult

S = Settings(backend_url="http://backend:8080/", internal_token="t0k", sentiment_callback_retries=3)
URL = "http://backend:8080/api/v1/internal/reviews/9001/sentiment"
R = SentimentResult(label="NEGATIVE", score=0.91, model="phobert-sentiment-v1")


async def _no_sleep(_: float) -> None:
    return None


@respx.mock
async def test_sends_contract_body_with_token():
    route = respx.patch(URL).respond(200, json={"data": {"review_id": 9001, "overall": "NEGATIVE"}})
    assert await send(9001, R, S, sleep=_no_sleep)
    req = route.calls[0].request
    assert req.headers["X-Internal-Token"] == "t0k"
    assert json.loads(req.content) == {"label": "NEGATIVE", "score": 0.91, "model": "phobert-sentiment-v1"}


@respx.mock
async def test_retries_on_5xx_and_network_errors_then_succeeds():
    route = respx.patch(URL).mock(side_effect=[httpx.Response(503), httpx.ConnectError("down"), httpx.Response(200)])
    waits: list[float] = []

    async def sleep(s: float) -> None:
        waits.append(s)

    assert await send(9001, R, S, sleep=sleep)
    assert route.call_count == 3
    assert waits == [1, 4]


@respx.mock
async def test_gives_up_after_retries():
    route = respx.patch(URL).respond(500)
    assert not await send(9001, R, S, sleep=_no_sleep)
    assert route.call_count == 4  # lần đầu + 3 lần thử lại


@respx.mock
async def test_does_not_retry_client_errors():
    route = respx.patch(URL).respond(404)
    assert not await send(9001, R, S, sleep=_no_sleep)
    assert route.call_count == 1
