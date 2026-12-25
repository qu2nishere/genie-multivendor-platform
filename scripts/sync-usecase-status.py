#!/usr/bin/env python3
"""Đồng bộ trạng thái use case từ CHECKLIST_TIEN_DO_UC.md (nguồn gốc) sang Quản Lý UseCase.xlsx, và so với Usecase.md.

    python scripts/sync-usecase-status.py           chỉ kiểm, thoát 1 khi lệch
    python scripts/sync-usecase-status.py --write   ghi lại cột Hiện trạng, Người phụ trách và ghi chú trong Excel

Chỉ dùng thư viện chuẩn: sửa thẳng XML bên trong tệp nên định dạng, công thức và danh sách chọn giữ nguyên.
Usecase.md không tự sửa: câu Hiện trạng phải viết tay.
"""
import datetime
import html
import os
import re
import sys
import zipfile
from pathlib import Path

DOCS = Path(__file__).resolve().parent.parent / "docs" / "Document"
CHECKLIST = DOCS / "CHECKLIST_TIEN_DO_UC.md"
USECASE = DOCS / "diagrams" / "UseCaseDiagram" / "Usecase.md"
XLSX = DOCS / "diagrams" / "UseCaseDiagram" / "Quản Lý UseCase.xlsx"
SHEET = "xl/worksheets/sheet2.xml"  # sheet "Use case"
STATES = ("Đã triển khai", "Đang triển khai", "Chưa triển khai")


def first_state(text):
    found = [(text.find(s), s) for s in STATES if s in text]
    return min(found)[1] if found else None


def read_checklist():
    rows = {}
    for line in CHECKLIST.read_text(encoding="utf8").splitlines():
        m = re.match(r"\| `(UC-[A-Z]+-\d+)` \|", line)
        if m:
            c = [x.strip() for x in line.split(" | ")]
            rows[m.group(1)] = {"layers": c[4:9], "state": first_state(c[9]), "owner": c[-1].rstrip(" |")}
    return rows


def expected_state(layers):
    """Đủ mọi lớp áp dụng được thì mới là "Đã triển khai" (mục 0 của checklist)."""
    used = [x for x in layers if x != "—"]
    if all(x == "☑" for x in used):
        return STATES[0]
    return STATES[1] if any(x in "☑◐" for x in layers[1:]) else STATES[2]


def read_usecase():
    parts = re.split(r"(?m)^### (UC-[A-Z]+-\d+):.*$", USECASE.read_text(encoding="utf8"))
    out = {}
    for code, body in zip(parts[1::2], parts[2::2]):
        m = re.search(r"\*Hiện trạng:\*([^\n]*)", body)
        out[code] = first_state(m.group(1)) if m else None
    return out


def cell(row, col):
    return re.search(rf'<c r="{col}\d+"[^>]*?(?:/>|>.*?</c>)', row, re.S)


def text_of(row, col):
    m = cell(row, col)
    return html.unescape("".join(re.findall(r"<t[^>]*>(.*?)</t>", m.group(0), re.S))) if m else ""


def with_text(row, col, value):
    m = cell(row, col)
    ref = re.search(r'r="([A-Z]+\d+)"', m.group(0)).group(1)
    style = re.search(r' s="\d+"', m.group(0))
    safe = html.escape(value, quote=False).encode("ascii", "xmlcharrefreplace").decode()
    new = f'<c r="{ref}"{style.group(0) if style else ""} t="inlineStr"><is><t>{safe}</t></is></c>'
    return row[: m.start()] + new + row[m.end():]


def note(old, uc):
    """Phần trong ngoặc vuông là hiện trạng; phần sau (sprint, nguồn) giữ nguyên."""
    rest = re.sub(r"^\[Hiện trạng [^\]]*\]\s*", "", old)
    names = ("Giao diện", "Backend", "Test", "Nối API", "Chạy thật")
    layers = " · ".join(f"{n} {v}" for n, v in zip(names, uc["layers"]) if v != "—")
    body = f"{uc['state']} — {layers}. Chi tiết: CHECKLIST_TIEN_DO_UC.md"
    if body in old:
        return old
    return f"[Hiện trạng {datetime.date.today()}: {body}] {rest}".strip()


def main():
    write = "--write" in sys.argv
    checklist, usecase, errors = read_checklist(), read_usecase(), []
    if set(checklist) != set(usecase):
        errors.append(f"khác danh sách use case: {sorted(set(checklist) ^ set(usecase))}")
    for code, uc in checklist.items():
        if uc["state"] != expected_state(uc["layers"]):
            errors.append(f"{code}: checklist ghi {uc['state']} nhưng các ô là {' '.join(uc['layers'])}")
        if usecase.get(code) != uc["state"]:
            errors.append(f"{code}: Usecase.md ghi {usecase.get(code)}, checklist ghi {uc['state']}")

    with zipfile.ZipFile(XLSX) as z:
        items = [(i, z.read(i.filename)) for i in z.infolist()]
    sheet = next(d for i, d in items if i.filename == SHEET).decode("utf8")
    seen, changed = set(), 0

    def fix(m):
        nonlocal changed
        row = m.group(0)
        code = text_of(row, "A")
        if code not in checklist:
            return row
        seen.add(code)
        uc = checklist[code]
        owner = "" if uc["owner"] == "—" else uc["owner"]
        new = row
        for col, value in (("S", uc["state"]), ("U", note(text_of(row, "U"), uc)), ("AA", owner)):
            if text_of(row, col) != value:
                if not write:
                    errors.append(f"{code}: Excel cột {col} lệch với checklist")
                new = with_text(new, col, value)
        changed += new != row
        return new

    sheet = re.sub(r'<row r="\d+".*?</row>', fix, sheet, flags=re.S)
    if seen != set(checklist):
        errors.append(f"Excel thiếu use case: {sorted(set(checklist) - seen)}")
    if write and changed:
        tmp = XLSX.with_suffix(".tmp")
        with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as z:
            for info, data in items:
                z.writestr(info, sheet.encode("utf8") if info.filename == SHEET else data)
        os.replace(tmp, XLSX)
        print(f"Excel: cập nhật {changed} dòng")
    for e in errors:
        print("  -", e)
    print(f"{len(checklist)} use case, {len(errors)} chỗ lệch")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf8")
    sys.exit(main())
