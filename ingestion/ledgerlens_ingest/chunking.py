"""Split pages into overlapping chunks that never cross a page boundary, so each chunk cites one page."""

from __future__ import annotations

import re
from dataclasses import dataclass

from .pdf_text import Page

SENTENCE_END = re.compile(r"(?<=[.!?;:])\s+|\n+")


@dataclass(frozen=True)
class Chunk:
    page: int
    index: int  # position within the page
    text: str


def chunk_pages(pages: list[Page], max_chars: int = 900, overlap_chars: int = 150) -> list[Chunk]:
    if overlap_chars >= max_chars:
        raise ValueError("overlap_chars must be smaller than max_chars")
    chunks: list[Chunk] = []
    for page in pages:
        for i, text in enumerate(_chunk_text(page.text, max_chars, overlap_chars)):
            chunks.append(Chunk(page=page.number, index=i, text=text))
    return chunks


def _chunk_text(text: str, max_chars: int, overlap_chars: int) -> list[str]:
    sentences = [s.strip() for s in SENTENCE_END.split(text) if s and s.strip()]
    pieces: list[str] = []
    for s in sentences:  # hard-split any single sentence longer than max_chars
        while len(s) > max_chars:
            cut = s.rfind(" ", 0, max_chars)
            cut = cut if cut > max_chars // 2 else max_chars
            pieces.append(s[:cut].strip())
            s = s[cut:].strip()
        if s:
            pieces.append(s)

    chunks: list[str] = []
    current: list[str] = []
    length = 0
    for piece in pieces:
        if current and length + 1 + len(piece) > max_chars:
            chunks.append(" ".join(current))
            # carry trailing sentences forward as overlap
            carry: list[str] = []
            carried = 0
            for prev in reversed(current):
                if carried + len(prev) > overlap_chars:
                    break
                carry.insert(0, prev)
                carried += len(prev) + 1
            current, length = carry, carried
        current.append(piece)
        length += len(piece) + 1
    if current:
        chunks.append(" ".join(current))
    return chunks
