import io
import json

from ledgerlens_ingest.embeddings import BedrockEmbedder
from ledgerlens_ingest.store import vector_literal


class FakeBedrock:
    def __init__(self):
        self.calls = []

    def invoke_model(self, **kwargs):
        self.calls.append(kwargs)
        return {"body": io.BytesIO(json.dumps({"embedding": [0.1] * 1024}).encode())}


def test_bedrock_embedder_requests_1024_normalised_titan_vectors():
    fake = FakeBedrock()
    v = BedrockEmbedder(client=fake).embed("hello")
    assert len(v) == 1024
    body = json.loads(fake.calls[0]["body"])
    assert body == {"inputText": "hello", "dimensions": 1024, "normalize": True}
    assert fake.calls[0]["modelId"] == "amazon.titan-embed-text-v2:0"


def test_vector_literal_format():
    assert vector_literal([0.5, -0.25, 1e-8]) == "[0.5,-0.25,1e-08]"
