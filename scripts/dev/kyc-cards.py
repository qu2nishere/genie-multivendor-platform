"""Dựng bốn ảnh CCCD GIẢ cho luồng KYC của real-run.mjs (scripts/dev/e2e-stack.md mục 4). Không dùng giấy tờ thật.

Chạy trong server-python: PYTHONPATH=. python ../scripts/dev/kyc-cards.py <thư mục ra>
"""

import sys
from pathlib import Path

import numpy as np

from tests.fixtures import build_card as card

out = Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
other = {**card.SAMPLE, "identity_number": "079190000099", "full_name": "Trần Văn Khác"}
# Ảnh trắng có nhiễu nhẹ để không bị chặn vì tệp quá nhỏ (dưới 20 KB).
blank = np.random.default_rng(1).integers(235, 256, (638, 1012, 3), np.uint8)
images = {
    "front": card.front(),
    "back": card.back(),
    "back-khac": card.back(card.mrz_lines(other)),
    "trang": blank,
}
for name, image in images.items():
    (out / f"{name}.jpg").write_bytes(card.jpeg(image))
print(", ".join(f"{name}.jpg" for name in images), "→", out)
