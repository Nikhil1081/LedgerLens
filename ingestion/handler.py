"""S3-triggered Lambda: parse a policy PDF, chunk it, embed with Bedrock, store in pgvector.

Environment:
  DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD   RDS connection
  BEDROCK_EMBEDDING_MODEL_ID                         default amazon.titan-embed-text-v2:0
"""

from __future__ import annotations

import json
import logging
import os
import posixpath
import urllib.parse

import boto3
import psycopg

from ledgerlens_ingest.embeddings import BedrockEmbedder
from ledgerlens_ingest.pipeline import ingest_document
from ledgerlens_ingest.store import PolicyStore

logging.getLogger().setLevel(logging.INFO)
log = logging.getLogger(__name__)

s3 = boto3.client("s3")
_embedder = None


def _connect():
    return psycopg.connect(
        host=os.environ["DB_HOST"],
        port=int(os.environ.get("DB_PORT", "5432")),
        dbname=os.environ.get("DB_NAME", "ledgerlens"),
        user=os.environ["DB_USER"],
        password=os.environ["DB_PASSWORD"],
        sslmode=os.environ.get("DB_SSLMODE", "require"),
        connect_timeout=10,
    )


def _get_embedder():
    global _embedder
    if _embedder is None:
        _embedder = BedrockEmbedder(os.environ.get("BEDROCK_EMBEDDING_MODEL_ID", "amazon.titan-embed-text-v2:0"))
    return _embedder


def lambda_handler(event, context):
    results = []
    with _connect() as conn:
        store = PolicyStore(conn)
        for record in event.get("Records", []):
            bucket = record["s3"]["bucket"]["name"]
            key = urllib.parse.unquote_plus(record["s3"]["object"]["key"])
            if not key.lower().endswith(".pdf"):
                log.info("Skipping non-PDF object %s", key)
                continue
            doc = store.find_or_create(key, posixpath.basename(key))
            body = s3.get_object(Bucket=bucket, Key=key)["Body"].read()
            try:
                n = ingest_document(store, _get_embedder(), doc.id, body)
                results.append({"key": key, "document_id": str(doc.id), "chunks": n})
            except Exception:
                log.exception("Failed to ingest %s", key)
                results.append({"key": key, "document_id": str(doc.id), "error": True})
    failed = [r for r in results if r.get("error")]
    return {"statusCode": 500 if failed else 200, "body": json.dumps(results)}
