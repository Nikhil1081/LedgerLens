"""SageMaker scikit-learn container entry point for the LedgerLens anomaly endpoint.

Request  (application/json): {"instances": [{"step": 1, "type": "TRANSFER", "amount": 181.0,
          "oldbalanceOrg": 181.0, "newbalanceOrig": 0.0, "oldbalanceDest": 0.0, "newbalanceDest": 0.0}, ...]}
Response (application/json): {"predictions": [{"score": 0.91, "flagged": true, "reasons": ["ACCOUNT_DRAINED", ...]}]}
"""

from __future__ import annotations

import json
import os

import joblib
import pandas as pd

from features import RAW_COLUMNS, calibrate, engineer, reason_codes


def model_fn(model_dir):
    model = joblib.load(os.path.join(model_dir, "model.joblib"))
    with open(os.path.join(model_dir, "metadata.json")) as f:
        meta = json.load(f)
    return {"model": model, "meta": meta}


def input_fn(body, content_type="application/json"):
    if content_type != "application/json":
        raise ValueError(f"Unsupported content type {content_type}")
    payload = json.loads(body)
    instances = payload["instances"] if isinstance(payload, dict) else payload
    if not instances:
        raise ValueError("instances is empty")
    df = pd.DataFrame(instances)
    missing = [c for c in RAW_COLUMNS if c not in df.columns]
    if missing:
        raise ValueError(f"instances missing fields: {missing}")
    return df


def predict_fn(df, artifacts):
    model, meta = artifacts["model"], artifacts["meta"]
    raw = -model.score_samples(engineer(df))  # higher = more anomalous
    c = meta["calibration"]
    scores = calibrate(raw, c["low"], c["flag"], c["high"])
    predictions = []
    for i, (_, row) in enumerate(df.iterrows()):
        score = float(round(scores[i], 4))
        reasons = reason_codes(row, meta["amount_p99"])
        if score >= 0.5 and not [r for r in reasons if r != "HIGH_RISK_TYPE"]:
            reasons.append("MODEL_OUTLIER")
        predictions.append({"score": score, "flagged": score >= 0.5, "reasons": reasons})
    return predictions


def output_fn(predictions, accept="application/json"):
    return json.dumps({"predictions": predictions}), "application/json"
