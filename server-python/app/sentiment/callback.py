"""Gọi lại backend ``PATCH /api/v1/internal/reviews/{id}/sentiment`` (plan cảm xúc đánh giá D7, N2, N3; Z04.03).

Luôn gọi ``BACKEND_URL`` cấu hình (bỏ qua host trong ``callback_url``). Lỗi mạng / 5xx → thử lại sau 1 / 4 / 16 giây
(``SENTIMENT_CALLBACK_RETRIES``); 4xx (vd. đánh giá đã bị xóa 404, dữ liệu sai 422) không thử lại. Vẫn lỗi → log
WARN và bỏ — backend có ``SentimentRescanJob`` quét lại 15 phút. Log chỉ ghi ``review_id`` / mã HTTP, KHÔNG ghi nội
dung (N3).
"""

import asyncio
import logging
from collections.abc import Awaitable, Callable

import httpx

from app.core.config import Settings
from app.sentiment.schemas import SentimentResult

log = logging.getLogger(__name__)


async def send(
    review_id: int,
    result: SentimentResult,
    settings: Settings,
    client: httpx.AsyncClient | None = None,
    sleep: Callable[[float], Awaitable[None]] = asyncio.sleep,
) -> bool:
    url = f"{settings.backend_url.rstrip('/')}/api/v1/internal/reviews/{review_id}/sentiment"
    headers = {"X-Internal-Token": settings.internal_token}
    own = client is None
    client = client or httpx.AsyncClient(timeout=settings.callback_timeout_s)
    reason = ""
    try:
        for attempt in range(settings.sentiment_callback_retries + 1):
            try:
                r = await client.patch(
                    url, json=result.model_dump(), headers=headers, timeout=settings.callback_timeout_s
                )
                if r.status_code < 400:
                    log.info("sentiment callback ok", extra={"review_id": review_id, "attempt": attempt + 1})
                    return True
                if r.status_code < 500:
                    extra = {"review_id": review_id, "status": r.status_code}
                    log.warning("sentiment callback bị từ chối", extra=extra)
                    return False
                reason = f"HTTP_{r.status_code}"
            except httpx.HTTPError as e:
                reason = type(e).__name__
            if attempt < settings.sentiment_callback_retries:
                await sleep(4**attempt)
        log.warning("sentiment callback thất bại sau khi thử lại", extra={"review_id": review_id, "reason": reason})
        return False
    finally:
        if own:
            await client.aclose()
