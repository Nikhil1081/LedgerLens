"""The ingestion pipeline shared by the Lambda handler and the local CLI."""

from __future__ import annotations

import logging

from .chunking import chunk_pages
from .embeddings import Embedder
from .pdf_text import extract_pages
from .store import PolicyStore

log = logging.getLogger(__name__)


class IngestionError(Exception):
    pass


def ingest_document(store: PolicyStore, embedder: Embedder, doc_id, pdf_bytes: bytes) -> int:
    """Parse, chunk, embed and store one PDF. Returns the number of chunks written."""
    store.set_status(doc_id, "PROCESSING")
    try:
        pages = extract_pages(pdf_bytes)
        if not pages:
            raise IngestionError("No extractable text (scanned PDF? run OCR first)")
        chunks = chunk_pages(pages)
        vectors = [embedder.embed(c.text) for c in chunks]
        store.replace_chunks(doc_id, chunks, vectors, page_count=max(p.number for p in pages))
        log.info("Ingested %s: %d pages, %d chunks", doc_id, len(pages), len(chunks))
        return len(chunks)
    except Exception as e:
        store.conn.rollback()
        store.set_status(doc_id, "FAILED", f"{type(e).__name__}: {e}")
        raise
