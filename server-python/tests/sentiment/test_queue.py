"""Hàng đợi việc cảm xúc (plan cảm xúc đánh giá D4, D5; Z04.04)."""

import pytest

from app.sentiment.queue import Job, QueueFull, SentimentQueue
from tests.sentiment.fakes import fake_model


class Calls:
    def __init__(self, fail_ids=()):
        self.got: list[tuple[int, str]] = []
        self.fail_ids = set(fail_ids)

    async def __call__(self, review_id, result):
        self.got.append((review_id, result.label))
        return True


async def test_batches_jobs_and_calls_back_each_review():
    model = fake_model()
    calls = Calls()
    q = SentimentQueue(model, calls, maxsize=10, batch_size=2)
    q.submit([Job(1, "hàng tệ"), Job(2, "rất tốt"), Job(3, "bình thường")])
    q.start()
    await q.drain()
    await q.stop()
    assert sorted(calls.got) == [(1, "NEGATIVE"), (2, "POSITIVE"), (3, "NEUTRAL")]
    assert [len(r) for r in model.session.runs] == [2, 1]


async def test_text_empty_after_preprocessing_is_skipped():
    calls = Calls()
    q = SentimentQueue(fake_model(), calls, maxsize=10)
    q.submit([Job(1, "👍👍"), Job(2, "tệ")])
    q.start()
    await q.drain()
    await q.stop()
    assert calls.got == [(2, "NEGATIVE")]


async def test_full_queue_rejects_the_whole_batch():
    q = SentimentQueue(fake_model(), Calls(), maxsize=2)
    q.submit([Job(1, "a")])
    with pytest.raises(QueueFull):
        q.submit([Job(2, "b"), Job(3, "c")])
    assert q.pending() == 1


async def test_a_crashing_batch_does_not_stop_the_loop():
    model = fake_model()
    calls = Calls()
    q = SentimentQueue(model, calls, maxsize=10, batch_size=1)
    original = model.predict
    state = {"first": True}

    def flaky(texts):
        if state["first"]:
            state["first"] = False
            raise RuntimeError("boom")
        return original(texts)

    model.predict = flaky
    q.submit([Job(1, "tệ"), Job(2, "tốt")])
    q.start()
    await q.drain()
    await q.stop()
    assert calls.got == [(2, "POSITIVE")]
