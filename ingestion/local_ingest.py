"""Local ingestion CLI (no AWS): processes PDFs uploaded through the UI in local mode, or a PDF you point at.

  python ingestion/local_ingest.py --pending                 # everything uploaded via the UI
  python ingestion/local_ingest.py --file eval/sample_policy.pdf

Uses the same hashing embeddings as the backend's local mode. Pass --bedrock to use Titan instead
(needs AWS credentials, and the backend must then run in aws mode too).
"""

from __future__ import annotations

import argparse
import logging
import os
import pathlib
import sys

import psycopg

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

from ledgerlens_ingest.embeddings import BedrockEmbedder, HashingEmbedder  # noqa: E402
from ledgerlens_ingest.pipeline import ingest_document  # noqa: E402
from ledgerlens_ingest.store import PolicyStore  # noqa: E402


def main(argv=None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    g = p.add_mutually_exclusive_group(required=True)
    g.add_argument("--pending", action="store_true", help="ingest documents uploaded via the UI in local mode")
    g.add_argument("--file", type=pathlib.Path, help="ingest a PDF from disk")
    p.add_argument("--storage-dir", default=os.environ.get("LOCAL_STORAGE_DIR", "backend/data"))
    p.add_argument("--dsn", default=os.environ.get("DB_DSN", "postgresql://ledgerlens:change-me@localhost:5432/ledgerlens"))
    p.add_argument("--bedrock", action="store_true", help="use Bedrock Titan embeddings instead of hashing")
    args = p.parse_args(argv)
    logging.basicConfig(level=logging.INFO, format="%(message)s")

    embedder = BedrockEmbedder() if args.bedrock else HashingEmbedder()
    with psycopg.connect(args.dsn) as conn:
        store = PolicyStore(conn)
        if args.file:
            doc = store.find_or_create(f"local/{args.file.name}", args.file.name)
            n = ingest_document(store, embedder, doc.id, args.file.read_bytes())
            print(f"{args.file.name}: {n} chunks (document {doc.id})")
            return 0

        docs = store.pending()
        if not docs:
            print("Nothing pending.")
        failures = 0
        for doc in docs:
            path = pathlib.Path(args.storage_dir) / doc.storage_key
            if not path.exists():
                print(f"{doc.filename}: file not found at {path} (is --storage-dir right?)")
                failures += 1
                continue
            try:
                n = ingest_document(store, embedder, doc.id, path.read_bytes())
                print(f"{doc.filename}: {n} chunks")
            except Exception as e:  # keep going; the error is stored on the document row
                print(f"{doc.filename}: FAILED ({e})")
                failures += 1
        return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
