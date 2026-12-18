# Python 3.12 slim — TECH_STACK mục 2.5. Tách từ cảm xúc dùng underthesea (Python thuần — plan cảm xúc D1): không JRE
FROM python:3.12-slim

# tesseract-ocr + dữ liệu eng: đọc MRZ của KYC (plan AI Worker Y-D2, Y04.01)
RUN apt-get update \
    && apt-get install -y --no-install-recommends libgl1 libglib2.0-0 \
       tesseract-ocr tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY pyproject.toml ./
COPY app/ app/
COPY resources/ resources/
RUN pip install --no-cache-dir .

# Mô hình *.onnx + tokenizer PhoBERT: mount vào /app/models hoặc tải bằng scripts/fetch-models.sh — không commit
# Không gọi mạng Hugging Face lúc chạy (tokenizer đọc từ /app/models)
ENV HF_HUB_OFFLINE=1 TRANSFORMERS_OFFLINE=1
RUN useradd --create-home worker && mkdir -p models && chown worker models
USER worker
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "1"]
