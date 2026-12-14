"""Deterministic feature-hashing embeddings for local development (no AWS).

Must stay identical to backend/src/main/java/com/ledgerlens/ai/{TextTokens,HashingEmbeddingClient}.java,
otherwise locally ingested chunk vectors will not match the backend's query vectors.
"""

from __future__ import annotations

import math
import re

TOKEN = re.compile(r"[a-z0-9]+")

STOPWORDS = frozenset(
    """a an and are as at be by can do does for from how i if in is it its may must of on or our shall should
    that the their this to was we what when where which who will with within you your""".split()
)


def normalize(token: str) -> str:
    if len(token) > 4 and token.endswith("s") and not token.endswith("ss"):
        return token[:-1]
    return token


def tokenize(text: str) -> list[str]:
    return [normalize(t) for t in TOKEN.findall(text.lower()) if t not in STOPWORDS]


def fnv1a32(s: str) -> int:
    h = 0x811C9DC5
    for b in s.encode("utf-8"):
        h ^= b
        h = (h * 0x01000193) & 0xFFFFFFFF
    return h


def embed(text: str, dimensions: int = 1024) -> list[float]:
    acc = [0.0] * dimensions
    for token in tokenize(text):
        h = fnv1a32(token)
        acc[h % dimensions] += -1.0 if (h >> 31) & 1 else 1.0
    norm = math.sqrt(sum(v * v for v in acc))
    if norm == 0:
        return acc
    return [v / norm for v in acc]
