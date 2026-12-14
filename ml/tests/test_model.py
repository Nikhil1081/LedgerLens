import json
import pathlib
import sys
import tarfile

HERE = pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE / "serving"))

import inference  # noqa: E402
import train_anomaly  # noqa: E402
from generate_synthetic import generate  # noqa: E402


def test_train_package_and_serve_roundtrip(tmp_path):
    df = generate(3000, fraud_rate=0.01)
    csv = tmp_path / "tx.csv"
    df.to_csv(csv, index=False)
    out = tmp_path / "artifacts"
    assert train_anomaly.main(["--data", str(csv), "--sample", "0", "--out", str(out)]) == 0

    metrics = json.loads((out / "metrics.json").read_text())
    # The injected pattern (account drained to an empty mule) should be easy for the model on synthetic data.
    assert metrics["roc_auc"] > 0.9

    with tarfile.open(out / "model.tar.gz") as tar:
        assert set(tar.getnames()) == {"model.joblib", "metadata.json", "inference.py", "features.py"}

    artifacts = inference.model_fn(str(out))
    body = json.dumps({"instances": [
        {"step": 5, "type": "TRANSFER", "amount": 900000.0, "oldbalanceOrg": 900000.0, "newbalanceOrig": 0.0,
         "oldbalanceDest": 0.0, "newbalanceDest": 0.0},
        {"step": 5, "type": "PAYMENT", "amount": 1200.0, "oldbalanceOrg": 50000.0, "newbalanceOrig": 48800.0,
         "oldbalanceDest": 0.0, "newbalanceDest": 0.0},
    ]})
    preds = inference.predict_fn(inference.input_fn(body, "application/json"), artifacts)
    payload, content_type = inference.output_fn(preds, "application/json")
    result = json.loads(payload)["predictions"]
    assert content_type == "application/json"
    assert result[0]["flagged"] and result[0]["score"] > result[1]["score"]
    assert "ACCOUNT_DRAINED" in result[0]["reasons"]
    assert not result[1]["flagged"]
    assert all(0.0 <= p["score"] <= 1.0 for p in result)


def test_input_fn_rejects_missing_fields():
    try:
        inference.input_fn(json.dumps({"instances": [{"type": "PAYMENT"}]}), "application/json")
    except ValueError as e:
        assert "amount" in str(e)
    else:
        raise AssertionError("expected ValueError")
