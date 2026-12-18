"""GET /health — worker sẵn sàng sau lifespan; ``models_loaded`` cho biết bước khuôn mặt có chạy được không.

Thiếu mô hình worker vẫn phục vụ tầng 1 (QR, MRZ, luật) — bước khuôn mặt trả ``null`` (plan AI Worker Y01.05–Y01.06).
``sentiment`` = ``ready`` / ``missing`` (mô hình PhoBERT — plan cảm xúc đánh giá N4, Z03.02).
"""

from dataclasses import dataclass

from fastapi import APIRouter, Response, status

from app.core.config import get_settings


@dataclass
class _State:
    started: bool = False
    models_loaded: bool = False
    sentiment_model: str | None = None  # tên mô hình cảm xúc đã nạp; None = thiếu


state = _State()
router = APIRouter()


@router.get("/health")
def health(response: Response) -> dict:
    body = {
        "models_loaded": state.models_loaded,
        "pipeline_version": get_settings().pipeline_version,
        "sentiment": "ready" if state.sentiment_model else "missing",
        "sentiment_model": state.sentiment_model,
    }
    if not state.started:
        response.status_code = status.HTTP_503_SERVICE_UNAVAILABLE
        return {"status": "LOADING", **body}
    return {"status": "UP", **body}
