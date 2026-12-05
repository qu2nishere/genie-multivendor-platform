"""Hợp đồng HTTP cảm xúc (API_SPEC 12.1; plan cảm xúc đánh giá mục 5 — chốt cùng plan C7 R00.05 / D15)."""

from typing import Literal

from pydantic import BaseModel, Field

Label = Literal["POSITIVE", "NEUTRAL", "NEGATIVE"]


class SentimentRequest(BaseModel):
    """Backend gửi ``{review_id, text, callback_url}``.

    ``callback_url`` chỉ để đối chiếu — worker luôn gọi ``BACKEND_URL`` cấu hình (N3).
    """

    review_id: int = Field(gt=0)
    text: str = Field(max_length=5000)
    callback_url: str | None = Field(default=None, max_length=500)


class BatchRequest(BaseModel):
    items: list[SentimentRequest] = Field(min_length=1, max_length=64)


class Accepted(BaseModel):
    accepted: int


class SentimentResult(BaseModel):
    """Thân gọi lại ``PATCH /api/v1/internal/reviews/{id}/sentiment`` và đầu ra ``/sentiment/sync``."""

    label: Label
    score: float = Field(ge=0, le=1)
    model: str
