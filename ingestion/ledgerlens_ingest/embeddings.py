"""Embedding back-ends. Bedrock Titan V2 in AWS, feature hashing locally. Both produce 1024-d unit vectors."""

from __future__ import annotations

import json
from typing import Protocol

from . import hashing

DIMENSIONS = 1024


class Embedder(Protocol):
    def embed(self, text: str) -> list[float]: ...


class HashingEmbedder:
    def embed(self, text: str) -> list[float]:
        return hashing.embed(text, DIMENSIONS)


class BedrockEmbedder:
    def __init__(self, model_id: str = "amazon.titan-embed-text-v2:0", region: str | None = None, client=None):
        if client is None:
            import boto3  # available in the Lambda runtime

            client = boto3.client("bedrock-runtime", region_name=region)
        self._client = client
        self._model_id = model_id

    def embed(self, text: str) -> list[float]:
        body = json.dumps({"inputText": text, "dimensions": DIMENSIONS, "normalize": True})
        response = self._client.invoke_model(
            modelId=self._model_id, body=body, contentType="application/json", accept="application/json"
        )
        return json.loads(response["body"].read())["embedding"]
