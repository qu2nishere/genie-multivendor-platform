"""FastAPI AI Worker — lifespan nạp mô hình một lần khi khởi động (plan AI Worker N6, Y01.05; plan cảm xúc Z03.02)."""

from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI

from app import health
from app.core.config import get_settings
from app.core.logging import configure_logging
from app.core.security import require_internal_token
from app.kyc import models as kyc_models
from app.kyc import router as kyc_router
from app.sentiment import model as sentiment_model
from app.sentiment import router as sentiment_router


@asynccontextmanager
async def lifespan(app: FastAPI):
    configure_logging()
    settings = get_settings()
    app.state.face_models = kyc_models.load(settings.models_dir)
    health.state.models_loaded = app.state.face_models is not None
    app.state.sentiment_model = sentiment_model.load(settings)
    health.state.sentiment_model = app.state.sentiment_model.name if app.state.sentiment_model else None
    health.state.started = True
    yield
    health.state.started = False


app = FastAPI(title="Genie AI Worker", lifespan=lifespan)

app.include_router(health.router)
for module in (kyc_router, sentiment_router):
    if hasattr(module, "router"):
        app.include_router(module.router, dependencies=[Depends(require_internal_token)])
