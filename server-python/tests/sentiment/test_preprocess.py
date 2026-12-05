"""Tiền xử lý trước PhoBERT (plan cảm xúc đánh giá N1, D1, D9; Z02.03)."""

import unicodedata

import pytest

from app.sentiment.preprocess import normalize, prepare, segment


@pytest.mark.parametrize(
    ("raw", "expected"),
    [
        ("xem https://shop.vn/a?b=1 nhé", "xem nhé"),
        ("www.abc.com hàng tốt", "hàng tốt"),
        ("liên hệ a.b@gmail.com", "liên hệ"),
        ("  nhiều    khoảng\ttrắng \n", "nhiều khoảng trắng"),
        ("emoji giữ nguyên 👍", "emoji giữ nguyên 👍"),
        ("Giữ HOA thường", "Giữ HOA thường"),
        ("sp ko dc", "sp ko dc"),  # không thay teencode (D9)
    ],
)
def test_normalize_drops_urls_emails_and_extra_spaces(raw, expected):
    assert normalize(raw) == expected


def test_normalize_composes_unicode():
    decomposed = unicodedata.normalize("NFD", "Sản phẩm tốt")
    assert decomposed != "Sản phẩm tốt"
    assert normalize(decomposed) == "Sản phẩm tốt"


@pytest.mark.parametrize(
    ("raw", "word"),
    [
        ("sản phẩm rất tốt", "sản_phẩm"),
        ("đóng gói cẩn thận", "đóng_gói"),
        ("điện thoại pin trâu", "điện_thoại"),
        ("chất lượng kém", "chất_lượng"),
    ],
)
def test_segment_joins_multi_syllable_words(raw, word):
    out = segment(raw)
    assert word in out.split()
    assert out.replace("_", " ") == raw


def test_prepare_keeps_case_teencode_and_punctuation():
    out = prepare("Sản phẩm ko tốt, giao hàng chậm!")
    assert out is not None
    assert out.startswith("Sản_phẩm ko tốt")
    assert out.replace("_", " ").replace(" ,", ",").replace(" !", "!") == "Sản phẩm ko tốt, giao hàng chậm!"


@pytest.mark.parametrize("raw", [None, "", "   ", "👍👍", "https://x.vn", "!!! ...", "a@b.com"])
def test_prepare_returns_none_without_words(raw):
    assert prepare(raw) is None
