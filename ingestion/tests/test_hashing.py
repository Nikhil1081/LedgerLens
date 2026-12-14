from ledgerlens_ingest import hashing

# Same expectations as backend HashingEmbeddingClientTest: the two implementations must agree.


def test_matches_java_reference_values():
    assert hashing.fnv1a32("daily") == 3929933598
    assert hashing.fnv1a32("account") == 693094236
    v = hashing.embed("What is the daily transfer limit for retail accounts?")
    nonzero = {i: round(x, 6) for i, x in enumerate(v) if x}
    assert nonzero == {162: -0.447214, 308: 0.447214, 798: -0.447214, 860: 0.447214, 902: -0.447214}


def test_tokenizer_matches_java():
    assert hashing.tokenize("What are the limits for business addresses?") == ["limit", "business", "addresse"]


def test_unit_length():
    v = hashing.embed("Suspicious activity reports must be filed within 7 days.")
    assert abs(sum(x * x for x in v) - 1.0) < 1e-9
