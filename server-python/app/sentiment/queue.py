"""Hàng đợi việc cảm xúc trong tiến trình (plan cảm xúc đánh giá D4, D5; Z04.02).

``POST /sentiment`` chỉ xếp việc rồi trả 202; MỘT tác vụ nền gom tối đa ``SENTIMENT_BATCH_SIZE`` việc đang chờ, chạy
mô hình trong luồng phụ (không chặn event loop), rồi gọi lại backend cho từng đánh giá. Đầy ``SENTIMENT_QUEUE_SIZE``
→ ``QueueFull`` (router trả 429). Mất việc khi worker khởi động lại là chấp nhận được: backend quét lại 15 phút.
"""

import asyncio
import logging
from collections.abc import Awaitable, Callable
from dataclasses import dataclass

from app.sentiment import service
from app.sentiment.model import SentimentModel
from app.sentiment.schemas import SentimentResult

log = logging.getLogger(__name__)

Callback = Callable[[int, SentimentResult], Awaitable[bool]]


class QueueFull(Exception):
    pass


@dataclass(frozen=True)
class Job:
    review_id: int
    text: str


class SentimentQueue:
    def __init__(self, model: SentimentModel, callback: Callback, maxsize: int = 1000, batch_size: int = 16):
        self.model = model
        self.callback = callback
        self.batch_size = batch_size
        self._queue: asyncio.Queue[Job] = asyncio.Queue(maxsize=maxsize)
        self._task: asyncio.Task | None = None

    def submit(self, jobs: list[Job]) -> None:
        """Xếp cả lô hoặc không xếp gì (đủ chỗ mới nhận)."""
        if self._queue.maxsize and self._queue.qsize() + len(jobs) > self._queue.maxsize:
            raise QueueFull
        for j in jobs:
            self._queue.put_nowait(j)

    def pending(self) -> int:
        return self._queue.qsize()

    def start(self) -> None:
        if self._task is None:
            self._task = asyncio.create_task(self._run(), name="sentiment-queue")

    async def stop(self) -> None:
        if self._task is not None:
            self._task.cancel()
            try:
                await self._task
            except asyncio.CancelledError:
                pass
            self._task = None

    async def drain(self) -> None:
        """Chờ xử lý hết việc đang có (dùng trong test)."""
        await self._queue.join()

    async def _run(self) -> None:
        while True:
            batch = [await self._queue.get()]
            while len(batch) < self.batch_size and not self._queue.empty():
                batch.append(self._queue.get_nowait())
            try:
                await self._process(batch)
            except Exception:  # noqa: BLE001 — một lô lỗi không được giết vòng lặp
                log.exception("sentiment batch lỗi", extra={"review_ids": [j.review_id for j in batch]})
            finally:
                for _ in batch:
                    self._queue.task_done()

    async def _process(self, batch: list[Job]) -> None:
        results = await asyncio.to_thread(service.analyze, self.model, [j.text for j in batch])
        sends = []
        for job, res in zip(batch, results, strict=True):
            if res is None:
                log.info("bỏ qua đánh giá không có chữ sau tiền xử lý", extra={"review_id": job.review_id})
                continue
            log.info("sentiment", extra={"review_id": job.review_id, "label": res.label, "length": len(job.text)})
            sends.append(self.callback(job.review_id, res))
        await asyncio.gather(*sends)
