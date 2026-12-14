"""Generate a small PaySim-shaped CSV for smoke tests and demos. NOT real data and NOT PaySim.

Normal rows follow clean ledger arithmetic. A small share of rows copy the fraud pattern described in the
PaySim paper (a TRANSFER that empties an account, followed by a CASH_OUT), and are labelled isFraud=1.

  python ml/generate_synthetic.py --rows 2000 --out eval/sample_transactions.csv
"""

from __future__ import annotations

import argparse
import pathlib

import numpy as np
import pandas as pd


def generate(rows: int, fraud_rate: float = 0.01, seed: int = 7) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    types = rng.choice(["PAYMENT", "CASH_IN", "CASH_OUT", "TRANSFER", "DEBIT"], size=rows, p=[0.34, 0.22, 0.35, 0.08, 0.01])
    records = []
    for i, t in enumerate(types):
        step = int(rng.integers(1, 744))
        old_o = float(round(rng.lognormal(10, 1.5), 2))
        amount = float(round(min(rng.lognormal(9, 1.2), old_o if t != "CASH_IN" else 1e9), 2))
        if t == "CASH_IN":
            new_o = old_o + amount
        else:
            new_o = round(old_o - amount, 2)
        old_d = float(round(rng.lognormal(11, 1.5), 2)) if t != "PAYMENT" else 0.0
        new_d = round(old_d + amount, 2) if t in ("TRANSFER", "CASH_OUT") else old_d
        dest = f"M{rng.integers(1e8, 2e9)}" if t == "PAYMENT" else f"C{rng.integers(1e8, 2e9)}"
        records.append([step, t, amount, f"C{rng.integers(1e8, 2e9)}", old_o, new_o, dest, old_d, new_d, 0, 0])

    n_fraud = max(1, int(rows * fraud_rate))
    for _ in range(n_fraud):
        step = int(rng.integers(1, 744))
        bal = float(round(rng.lognormal(12.5, 1.0), 2))
        victim, mule = f"C{rng.integers(1e8, 2e9)}", f"C{rng.integers(1e8, 2e9)}"
        records.append([step, "TRANSFER", bal, victim, bal, 0.0, mule, 0.0, 0.0, 1, int(bal > 200000)])
        records.append([step, "CASH_OUT", bal, mule, bal, 0.0, f"C{rng.integers(1e8, 2e9)}", 0.0, 0.0, 1, 0])

    cols = ["step", "type", "amount", "nameOrig", "oldbalanceOrg", "newbalanceOrig", "nameDest",
            "oldbalanceDest", "newbalanceDest", "isFraud", "isFlaggedFraud"]
    df = pd.DataFrame(records, columns=cols)
    return df.sample(frac=1, random_state=seed).sort_values("step", kind="stable").reset_index(drop=True)


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--rows", type=int, default=2000)
    p.add_argument("--fraud-rate", type=float, default=0.01)
    p.add_argument("--out", type=pathlib.Path, required=True)
    a = p.parse_args()
    a.out.parent.mkdir(parents=True, exist_ok=True)
    generate(a.rows, a.fraud_rate).to_csv(a.out, index=False)
    print(f"Wrote {a.out}")
