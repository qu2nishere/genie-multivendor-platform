"""POST /sentiment, /sentiment/batch, /sentiment/sync (UC-AI-07; API_SPEC 12.1; plan cảm xúc đánh giá D4, D5; Z04.01).

Token nội bộ kiểm ở ``main.py`` (``require_internal_token`` cho cả router). Mô hình chưa nạp → 503; hàng đợi đầy → 429.
``/sync`` trả kết quả ngay — chỉ để thử / đo (cùng token), không gọi lại backend.
"""

import asyncio

from fastapi import APIRouter, HTTPException, Request, status

from app.sentiment import service
from app.sentiment.queue import Job, QueueFull, SentimentQueue
from app.sentiment.schemas import Accepted, BatchRequest, SentimentRequest, SentimentResult

router = APIRouter(prefix="/sentiment", tags=["sentiment"])


def _queue(request: Request) -> SentimentQueue:
    q = getattr(request.app.state, "sentiment_queue", None)
    if q is None:
        raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE, "sentiment model not loaded")
    return q


def _submit(request: Request, items: list[SentimentRequest]) -> Accepted:
    q = _queue(request)
    try:
        q.submit([Job(i.review_id, i.text) for i in items])
    except QueueFull as e:
        raise HTTPException(status.HTTP_429_TOO_MANY_REQUESTS, "sentiment queue full") from e
    return Accepted(accepted=len(items))


@router.post("", status_code=status.HTTP_202_ACCEPTED, response_model=Accepted)
async def analyze(body: SentimentRequest, request: Request) -> Accepted:
    return _submit(request, [body])


@router.post("/batch", status_code=status.HTTP_202_ACCEPTED, response_model=Accepted)
async def analyze_batch(body: BatchRequest, request: Request) -> Accepted:
    return _submit(request, body.items)


@router.post("/sync", response_model=SentimentResult)
async def analyze_sync(body: SentimentRequest, request: Request) -> SentimentResult:
    model = _queue(request).model
    result = (await asyncio.to_thread(service.analyze, model, [body.text]))[0]
    if result is None:
        raise HTTPException(422, "text is empty after preprocessing")
    return result
