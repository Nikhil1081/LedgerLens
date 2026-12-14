"""Page-level text extraction. Page numbers are 1-based so they match what a reader sees in a PDF viewer."""

from __future__ import annotations

import io
import re
from dataclasses import dataclass

from pypdf import PdfReader


@dataclass(frozen=True)
class Page:
    number: int
    text: str


def extract_pages(pdf_bytes: bytes) -> list[Page]:
    reader = PdfReader(io.BytesIO(pdf_bytes))
    pages = []
    for i, page in enumerate(reader.pages, start=1):
        text = clean(page.extract_text() or "")
        if text:
            pages.append(Page(number=i, text=text))
    return pages


def clean(text: str) -> str:
    text = text.replace(" ", " ")
    text = re.sub(r"-\n(?=[a-z])", "", text)  # re-join words hyphenated across lines
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()
