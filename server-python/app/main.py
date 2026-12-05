"""FastAPI AI Worker — lifespan nạp mô hình một lần khi khởi động (plan AI Worker N6, Y01.05; plan cảm xúc Z03.02)."""

from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI

from app import health
from app.core.config import get_settings
from app.core.logging import configure_logging
from app.core.security import require_internal_token
from app.kyc import models as kyc_models
from app.kyc import router as kyc_router
from app.sentiment import callback as sentiment_callback
from app.sentiment import model as sentiment_model
from app.sentiment import router as sentiment_router
from app.sentiment.queue import SentimentQueue


@asynccontextmanager
async def lifespan(app: FastAPI):
    configure_logging()
    settings = get_settings()
    app.state.face_models = kyc_models.load(settings.models_dir)
    health.state.models_loaded = app.state.face_models is not None
    model = sentiment_model.load(settings)
    app.state.sentiment_queue = None
    if model is not None:
        queue = SentimentQueue(
            model,
            lambda review_id, result: sentiment_callback.send(review_id, result, get_settings()),
            maxsize=settings.sentiment_queue_size,
            batch_size=settings.sentiment_batch_size,
        )
        queue.start()
        app.state.sentiment_queue = queue
    health.state.sentiment_model = model.name if model else None
    health.state.started = True
    yield
    health.state.started = False
    if app.state.sentiment_queue is not None:
        await app.state.sentiment_queue.stop()


app = FastAPI(title="Genie AI Worker", lifespan=lifespan)

app.include_router(health.router)
for module in (kyc_router, sentiment_router):
    if hasattr(module, "router"):
        app.include_router(module.router, dependencies=[Depends(require_internal_token)])
