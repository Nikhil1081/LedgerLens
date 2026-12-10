"""S3-triggered Lambda: parse a policy PDF, chunk it, embed with Bedrock, store in pgvector.

TODO:
- Extract text per page (pypdf) and keep page numbers for citations.
- Chunk with overlap; keep (document_id, page, chunk_index).
- Call Bedrock embeddings model (e.g. amazon.titan-embed-text-v2:0).
- Upsert into pgvector table `policy_chunks`.
"""

import json


def lambda_handler(event, context):
    records = event.get("Records", [])
    keys = [r["s3"]["object"]["key"] for r in records]
    # Placeholder until ingestion is implemented.
    return {"statusCode": 200, "body": json.dumps({"queued": keys})}
