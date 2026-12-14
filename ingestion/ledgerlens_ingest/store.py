"""Writes documents and chunks to PostgreSQL/pgvector (schema owned by the backend's Flyway migrations)."""

from __future__ import annotations

import uuid
from dataclasses import dataclass


def vector_literal(v: list[float]) -> str:
    return "[" + ",".join(f"{x:.7g}" for x in v) + "]"


@dataclass
class DocumentRow:
    id: uuid.UUID
    filename: str
    storage_key: str
    status: str


class PolicyStore:
    def __init__(self, conn):
        self.conn = conn  # psycopg connection

    def find_or_create(self, storage_key: str, filename: str) -> DocumentRow:
        with self.conn.cursor() as cur:
            cur.execute(
                "SELECT id, filename, storage_key, status FROM policy_documents WHERE storage_key = %s",
                (storage_key,),
            )
            row = cur.fetchone()
            if row:
                return DocumentRow(*row)
            # Object uploaded straight to S3 (not through the API): register it.
            doc_id = uuid.uuid4()
            cur.execute(
                """INSERT INTO policy_documents (id, filename, storage_key, status, uploaded_by)
                   VALUES (%s, %s, %s, 'PENDING', 's3')""",
                (doc_id, filename, storage_key),
            )
        self.conn.commit()
        return DocumentRow(doc_id, filename, storage_key, "PENDING")

    def pending(self) -> list[DocumentRow]:
        with self.conn.cursor() as cur:
            cur.execute(
                "SELECT id, filename, storage_key, status FROM policy_documents "
                "WHERE status IN ('PENDING', 'FAILED') ORDER BY created_at"
            )
            return [DocumentRow(*r) for r in cur.fetchall()]

    def set_status(self, doc_id, status: str, error: str | None = None) -> None:
        with self.conn.cursor() as cur:
            cur.execute(
                "UPDATE policy_documents SET status = %s, error = %s, updated_at = now() WHERE id = %s",
                (status, error[:2000] if error else None, doc_id),
            )
        self.conn.commit()

    def replace_chunks(self, doc_id, chunks, vectors, page_count: int) -> None:
        """Atomically swap a document's chunks, so re-ingesting never leaves a half-indexed document."""
        with self.conn.transaction():
            with self.conn.cursor() as cur:
                cur.execute("DELETE FROM policy_chunks WHERE document_id = %s", (doc_id,))
                cur.executemany(
                    """INSERT INTO policy_chunks (document_id, page, chunk_index, content, embedding)
                       VALUES (%s, %s, %s, %s, CAST(%s AS vector))""",
                    [(doc_id, c.page, c.index, c.text, vector_literal(v)) for c, v in zip(chunks, vectors)],
                )
                cur.execute(
                    """UPDATE policy_documents SET status = 'READY', error = NULL, page_count = %s,
                       chunk_count = %s, updated_at = now() WHERE id = %s""",
                    (page_count, len(chunks), doc_id),
                )
