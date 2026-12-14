"""Feature engineering shared by training and the SageMaker endpoint (one definition, no train/serve skew).

Input columns use PaySim names: step, type, amount, oldbalanceOrg, newbalanceOrig, oldbalanceDest, newbalanceDest.
"""

from __future__ import annotations

import numpy as np
import pandas as pd

TYPES = ["CASH_IN", "CASH_OUT", "DEBIT", "PAYMENT", "TRANSFER"]
OUTGOING = {"TRANSFER", "CASH_OUT"}
DEBIT_TYPES = {"TRANSFER", "CASH_OUT", "PAYMENT", "DEBIT"}
RAW_COLUMNS = ["step", "type", "amount", "oldbalanceOrg", "newbalanceOrig", "oldbalanceDest", "newbalanceDest"]

FEATURES = [
    "log_amount",
    "orig_error",
    "dest_error",
    "orig_drained",
    "dest_zero",
    "amount_to_balance",
    "hour_sin",
    "hour_cos",
] + [f"type_{t}" for t in TYPES]


def _signed_log(x: pd.Series) -> pd.Series:
    return np.sign(x) * np.log1p(np.abs(x))


def engineer(df: pd.DataFrame) -> pd.DataFrame:
    missing = [c for c in RAW_COLUMNS if c not in df.columns]
    if missing:
        raise ValueError(f"missing columns: {missing}")
    t = df["type"].astype(str).str.upper()
    amount = df["amount"].astype(float)
    old_o, new_o = df["oldbalanceOrg"].astype(float), df["newbalanceOrig"].astype(float)
    old_d, new_d = df["oldbalanceDest"].astype(float), df["newbalanceDest"].astype(float)
    debit = t.isin(DEBIT_TYPES)
    outgoing = t.isin(OUTGOING)

    out = pd.DataFrame(index=df.index)
    out["log_amount"] = np.log1p(amount)
    # How far the originator's balance movement is from the amount (0 for a clean ledger entry).
    out["orig_error"] = _signed_log(np.where(debit, old_o - amount - new_o, new_o - old_o - amount))
    out["dest_error"] = _signed_log(np.where(outgoing, old_d + amount - new_d, 0.0))
    out["orig_drained"] = ((old_o > 0) & (new_o == 0) & outgoing).astype(float)
    out["dest_zero"] = ((old_d == 0) & (new_d == 0) & outgoing).astype(float)
    out["amount_to_balance"] = np.log1p(np.clip(amount / (old_o + 1.0), 0, 1e3))
    hour = df["step"].astype(int) % 24
    out["hour_sin"] = np.sin(2 * np.pi * hour / 24)
    out["hour_cos"] = np.cos(2 * np.pi * hour / 24)
    for typ in TYPES:
        out[f"type_{typ}"] = (t == typ).astype(float)
    return out[FEATURES]


def reason_codes(row: pd.Series, amount_p99: float) -> list[str]:
    """Human-readable signals; same codes as backend ReasonCode.java."""
    t = str(row["type"]).upper()
    amount, old_o, new_o = float(row["amount"]), float(row["oldbalanceOrg"]), float(row["newbalanceOrig"])
    old_d, new_d = float(row["oldbalanceDest"]), float(row["newbalanceDest"])
    outgoing = t in OUTGOING
    reasons = []
    if outgoing and old_o > 0 and new_o == 0 and amount >= 0.99 * old_o:
        reasons.append("ACCOUNT_DRAINED")
    if amount > amount_p99:
        reasons.append("LARGE_AMOUNT")
    if outgoing and old_d == 0 and new_d == 0 and amount > 0:
        reasons.append("DEST_BALANCE_UNCHANGED")
    expected = old_o - amount
    if t in DEBIT_TYPES and expected >= 0 and abs(expected - new_o) > 1:
        reasons.append("BALANCE_MISMATCH")
    if outgoing:
        reasons.append("HIGH_RISK_TYPE")
    return reasons


def calibrate(raw: np.ndarray, low: float, flag: float, high: float) -> np.ndarray:
    """Map raw anomaly scores to [0, 1] so that the training flag quantile lands exactly on 0.5."""
    below = 0.5 * (raw - low) / max(flag - low, 1e-12)
    above = 0.5 + 0.5 * (raw - flag) / max(high - flag, 1e-12)
    return np.clip(np.where(raw <= flag, below, above), 0.0, 1.0)
