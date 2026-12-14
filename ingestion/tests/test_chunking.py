import pytest

from ledgerlens_ingest.chunking import chunk_pages
from ledgerlens_ingest.pdf_text import Page, clean


def test_chunks_never_cross_pages_and_keep_page_numbers():
    pages = [Page(1, "Alpha rule one. Alpha rule two."), Page(2, "Beta rule.")]
    chunks = chunk_pages(pages, max_chars=200, overlap_chars=20)
    assert [(c.page, c.index) for c in chunks] == [(1, 0), (2, 0)]
    assert "Beta" not in chunks[0].text


def test_long_page_splits_with_overlap_and_bounded_size():
    sentences = [f"Sentence number {i} describes a control." for i in range(60)]
    chunks = chunk_pages([Page(4, " ".join(sentences))], max_chars=300, overlap_chars=80)
    assert len(chunks) > 3
    assert all(len(c.text) <= 300 for c in chunks)
    assert all(c.page == 4 for c in chunks)
    # consecutive chunks share at least one sentence
    for a, b in zip(chunks, chunks[1:]):
        assert a.text.split(". ")[-1].rstrip(".") in b.text


def test_oversized_sentence_is_hard_split():
    chunks = chunk_pages([Page(1, "word " * 500)], max_chars=200, overlap_chars=0)
    assert all(len(c.text) <= 200 for c in chunks)


def test_rejects_bad_overlap():
    with pytest.raises(ValueError):
        chunk_pages([Page(1, "x")], max_chars=100, overlap_chars=100)


def test_clean_rejoins_hyphenated_words():
    assert clean("verifi-\ncation  of identity") == "verification of identity"
