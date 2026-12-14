"""Train an Isolation Forest on PaySim transactions for anomaly scoring and package it for SageMaker.

Dataset: PaySim (synthetic mobile-money transactions, Kaggle "ealaxi/paysim1", ~6.3M rows, file
PS_20174392719_1491204439457_log.csv). The model is unsupervised: isFraud is used ONLY to evaluate it.

  python ml/train_anomaly.py --data PS_2017...log.csv --sample 1000000 --out ml/artifacts
  python ml/train_anomaly.py --data ... --upload s3://<artifacts-bucket>/models/anomaly/model.tar.gz

Outputs in --out: model.joblib, metadata.json, metrics.json, model.tar.gz (model + serving code).
"""

from __future__ import annotations

import argparse
import json
import pathlib
import shutil
import sys
import tarfile
import time

import joblib
import numpy as np
import pandas as pd
from sklearn.ensemble import IsolationForest
from sklearn.metrics import average_precision_score, precision_score, recall_score, roc_auc_score
from sklearn.model_selection import train_test_split

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE / "serving"))

from features import FEATURES, RAW_COLUMNS, calibrate, engineer  # noqa: E402

USECOLS = RAW_COLUMNS + ["isFraud"]


def load(path: pathlib.Path, sample: int | None, seed: int) -> pd.DataFrame:
    df = pd.read_csv(path, usecols=lambda c: c in USECOLS)
    if sample and sample < len(df):
        df = df.sample(n=sample, random_state=seed)
    return df.reset_index(drop=True)


def train(df: pd.DataFrame, contamination: float, seed: int, n_estimators: int = 200):
    has_labels = "isFraud" in df.columns
    train_df, test_df = train_test_split(
        df, test_size=0.2, random_state=seed, stratify=df["isFraud"] if has_labels and df["isFraud"].sum() >= 2 else None
    )
    x_train = engineer(train_df)
    model = IsolationForest(
        n_estimators=n_estimators, max_samples=min(256 * 4, len(x_train)), contamination="auto",
        random_state=seed, n_jobs=-1,
    ).fit(x_train)

    raw_train = -model.score_samples(x_train)
    meta = {
        "features": FEATURES,
        "contamination": contamination,
        "calibration": {
            "low": float(np.quantile(raw_train, 0.01)),
            "flag": float(np.quantile(raw_train, 1 - contamination)),
            "high": float(np.quantile(raw_train, 0.9999)),
        },
        "amount_p99": float(np.quantile(train_df["amount"], 0.99)),
        "train_rows": int(len(train_df)),
        "trained_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
    }

    metrics = {"test_rows": int(len(test_df))}
    if has_labels and test_df["isFraud"].nunique() == 2:
        c = meta["calibration"]
        scores = calibrate(-model.score_samples(engineer(test_df)), c["low"], c["flag"], c["high"])
        y = test_df["isFraud"].to_numpy()
        flagged = scores >= 0.5
        top = np.argsort(-scores)[: max(1, len(scores) // 100)]
        metrics.update({
            "fraud_rate": float(y.mean()),
            "roc_auc": float(roc_auc_score(y, scores)),
            "pr_auc": float(average_precision_score(y, scores)),
            "flag_rate": float(flagged.mean()),
            "precision_at_flag": float(precision_score(y, flagged, zero_division=0)),
            "recall_at_flag": float(recall_score(y, flagged, zero_division=0)),
            "precision_at_top_1pct": float(y[top].mean()),
        })
    return model, meta, metrics


def package(out: pathlib.Path) -> pathlib.Path:
    """model.tar.gz with the model AND the serving code at the root, as the SageMaker sklearn container expects."""
    tar_path = out / "model.tar.gz"
    with tarfile.open(tar_path, "w:gz") as tar:
        for name in ("model.joblib", "metadata.json"):
            tar.add(out / name, arcname=name)
        for name in ("inference.py", "features.py"):
            tar.add(HERE / "serving" / name, arcname=name)
    return tar_path


def upload(tar_path: pathlib.Path, s3_uri: str) -> None:
    import boto3

    bucket, _, key = s3_uri.removeprefix("s3://").partition("/")
    boto3.client("s3").upload_file(str(tar_path), bucket, key)
    print(f"Uploaded {tar_path} -> {s3_uri}")


def main(argv=None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--data", type=pathlib.Path, required=True, help="PaySim CSV")
    p.add_argument("--sample", type=int, default=1_000_000, help="rows to sample (0 = all)")
    p.add_argument("--contamination", type=float, default=0.01, help="share of transactions to flag")
    p.add_argument("--out", type=pathlib.Path, default=HERE / "artifacts")
    p.add_argument("--seed", type=int, default=42)
    p.add_argument("--upload", metavar="S3_URI", help="upload model.tar.gz to this S3 URI")
    args = p.parse_args(argv)

    args.out.mkdir(parents=True, exist_ok=True)
    df = load(args.data, args.sample or None, args.seed)
    print(f"Loaded {len(df):,} rows")
    model, meta, metrics = train(df, args.contamination, args.seed)
    joblib.dump(model, args.out / "model.joblib")
    (args.out / "metadata.json").write_text(json.dumps(meta, indent=2))
    (args.out / "metrics.json").write_text(json.dumps(metrics, indent=2))
    tar_path = package(args.out)
    print(json.dumps(metrics, indent=2))
    print(f"Packaged {tar_path}")
    if args.upload:
        upload(tar_path, args.upload)
    return 0


if __name__ == "__main__":
    sys.exit(main())
