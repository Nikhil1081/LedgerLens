"""Golden-question evaluation for LedgerLens.

Online (against a running API, local or AWS):
  python eval/run_eval.py --api http://localhost:8080 --username admin --password admin12345

Offline (retrieval only, no server or database; uses the same chunker and local hashing embeddings):
  python eval/run_eval.py --offline

Metrics
  hit@k         answerable questions where an expected page is among the cited (online) / top-k retrieved (offline) pages
  refusal acc.  unanswerable questions where the system said it could not find the answer
  grounded      answers that carry at least one valid citation (online only)
  contains      answers containing the expected key phrase, e.g. the exact limit (online only)
  latency       p50 / p90 of end-to-end API time (online only)

A report is written to eval/results/.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import pathlib
import statistics
import sys
import time
import urllib.request

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
GOLDEN = HERE / "golden_questions.json"
SAMPLE_PDF = HERE / "northwind_retail_policy.pdf"


def load_golden() -> list[dict]:
    return json.loads(GOLDEN.read_text())


# ---------- offline ----------

def run_offline(golden: list[dict], top_k: int, min_similarity: float) -> dict:
    sys.path.insert(0, str(ROOT / "ingestion"))
    from ledgerlens_ingest.chunking import chunk_pages
    from ledgerlens_ingest.hashing import embed
    from ledgerlens_ingest.pdf_text import extract_pages

    chunks = chunk_pages(extract_pages(SAMPLE_PDF.read_bytes()))
    vectors = [embed(c.text) for c in chunks]
    rows = []
    for g in golden:
        q = embed(g["question"])
        scored = sorted(((sum(a * b for a, b in zip(q, v)), c) for v, c in zip(vectors, chunks)), key=lambda x: -x[0])
        kept = [(s, c) for s, c in scored[:top_k] if s >= min_similarity]
        pages = [c.page for _, c in kept]
        rows.append({
            "question": g["question"],
            "answerable": bool(g["expected_pages"]),
            "expected_pages": g["expected_pages"],
            "pages": pages,
            "hit": bool(set(pages) & set(g["expected_pages"])),
            "refused": not kept,
            "top_similarity": round(scored[0][0], 3) if scored else 0.0,
        })
    return {"mode": f"offline (hashing embeddings, top-{top_k}, min similarity {min_similarity})", "rows": rows}


# ---------- online ----------

def _post(url: str, payload: dict, token: str | None = None) -> dict:
    req = urllib.request.Request(url, data=json.dumps(payload).encode(), method="POST",
                                 headers={"Content-Type": "application/json",
                                          **({"Authorization": f"Bearer {token}"} if token else {})})
    with urllib.request.urlopen(req, timeout=120) as r:
        return json.loads(r.read())


def run_online(golden: list[dict], api: str, username: str, password: str) -> dict:
    api = api.rstrip("/")
    token = _post(f"{api}/api/auth/login", {"username": username, "password": password})["token"]
    rows = []
    for g in golden:
        start = time.perf_counter()
        a = _post(f"{api}/api/chat", {"question": g["question"]}, token)
        elapsed = (time.perf_counter() - start) * 1000
        cited = [c for c in a["citations"] if not g.get("expected_document") or c["filename"] == g["expected_document"]]
        pages = [c["page"] for c in cited]
        expected_phrase = g.get("expected_answer_contains")
        rows.append({
            "question": g["question"],
            "answerable": bool(g["expected_pages"]),
            "expected_pages": g["expected_pages"],
            "pages": pages,
            "hit": a["found"] and bool(set(pages) & set(g["expected_pages"])),
            "refused": not a["found"],
            "grounded": a["grounded"],
            "contains": (expected_phrase.lower() in a["answer"].lower()) if expected_phrase else None,
            "latency_ms": round(elapsed),
            "answer": a["answer"],
        })
    return {"mode": f"online ({api})", "rows": rows}


# ---------- report ----------

def summarise(result: dict) -> dict:
    rows = result["rows"]
    answerable = [r for r in rows if r["answerable"]]
    unanswerable = [r for r in rows if not r["answerable"]]
    s = {
        "questions": len(rows),
        "hit_rate": sum(r["hit"] for r in answerable) / max(1, len(answerable)),
        "refusal_accuracy": sum(r["refused"] for r in unanswerable) / max(1, len(unanswerable)),
    }
    if "grounded" in rows[0]:
        s["grounded_rate"] = sum(r["grounded"] for r in answerable) / max(1, len(answerable))
        with_phrase = [r for r in answerable if r["contains"] is not None]
        s["contains_expected_rate"] = sum(r["contains"] for r in with_phrase) / max(1, len(with_phrase))
        lat = sorted(r["latency_ms"] for r in rows)
        s["latency_p50_ms"] = statistics.median(lat)
        s["latency_p90_ms"] = lat[min(len(lat) - 1, int(0.9 * len(lat)))]
    return s


def write_report(result: dict, summary: dict) -> pathlib.Path:
    out_dir = HERE / "results"
    out_dir.mkdir(exist_ok=True)
    stamp = dt.datetime.now().strftime("%Y%m%d-%H%M%S")
    lines = [f"# LedgerLens eval, {stamp}", "", f"Mode: {result['mode']}", "", "| Metric | Value |", "|---|---|"]
    for k, v in summary.items():
        lines.append(f"| {k} | {v:.0%} |" if isinstance(v, float) and k.endswith(("rate", "accuracy")) else f"| {k} | {v} |")
    lines += ["", "| Question | Expected pages | Got pages | Result |", "|---|---|---|---|"]
    for r in result["rows"]:
        ok = r["hit"] if r["answerable"] else r["refused"]
        lines.append(f"| {r['question']} | {r['expected_pages'] or 'refuse'} | {r['pages'] or '-'} | {'pass' if ok else 'FAIL'} |")
    path = out_dir / f"report-{stamp}.md"
    path.write_text("\n".join(lines) + "\n")
    (out_dir / f"report-{stamp}.json").write_text(json.dumps({"summary": summary, **result}, indent=2))
    return path


def main(argv=None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--offline", action="store_true")
    p.add_argument("--api", default="http://localhost:8080")
    p.add_argument("--username", default="admin")
    p.add_argument("--password", default="admin12345")
    p.add_argument("--top-k", type=int, default=5)
    p.add_argument("--min-similarity", type=float, default=0.15)
    p.add_argument("--min-hit-rate", type=float, default=0.0, help="exit non-zero below this hit rate (for CI)")
    args = p.parse_args(argv)

    golden = load_golden()
    result = run_offline(golden, args.top_k, args.min_similarity) if args.offline else \
        run_online(golden, args.api, args.username, args.password)
    summary = summarise(result)
    path = write_report(result, summary)
    print(path.read_text())
    return 1 if summary["hit_rate"] < args.min_hit_rate else 0


if __name__ == "__main__":
    sys.exit(main())
