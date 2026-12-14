import io
import uuid

import pytest
from reportlab.lib.pagesizes import A4
from reportlab.pdfgen import canvas

from ledgerlens_ingest.embeddings import HashingEmbedder
from ledgerlens_ingest.pdf_text import extract_pages
from ledgerlens_ingest.pipeline import IngestionError, ingest_document


def make_pdf(pages: list[str]) -> bytes:
    buf = io.BytesIO()
    c = canvas.Canvas(buf, pagesize=A4)
    for text in pages:
        y = 800
        for line in text.split("\n"):
            c.drawString(50, y, line)
            y -= 16
        c.showPage()
    c.save()
    return buf.getvalue()


class FakeConn:
    def rollback(self):
        pass


class FakeStore:
    def __init__(self):
        self.conn = FakeConn()
        self.statuses = []
        self.saved = None

    def set_status(self, doc_id, status, error=None):
        self.statuses.append((status, error))

    def replace_chunks(self, doc_id, chunks, vectors, page_count):
        self.saved = (chunks, vectors, page_count)


def test_extract_pages_is_one_based_and_skips_blank_pages():
    pdf = make_pdf(["First page text.", "", "Third page text."])
    pages = extract_pages(pdf)
    assert [p.number for p in pages] == [1, 3]
    assert "Third" in pages[1].text


def test_ingest_document_writes_chunks_with_vectors():
    store = FakeStore()
    pdf = make_pdf(["Daily transfer limit is INR 2,00,000.", "KYC must be completed before activation."])
    n = ingest_document(store, HashingEmbedder(), uuid.uuid4(), pdf)
    chunks, vectors, page_count = store.saved
    assert n == 2 and page_count == 2
    assert [c.page for c in chunks] == [1, 2]
    assert all(len(v) == 1024 for v in vectors)
    assert store.statuses == [("PROCESSING", None)]


def test_empty_pdf_marks_document_failed():
    store = FakeStore()
    with pytest.raises(IngestionError):
        ingest_document(store, HashingEmbedder(), uuid.uuid4(), make_pdf([""]))
    assert store.statuses[-1][0] == "FAILED"
