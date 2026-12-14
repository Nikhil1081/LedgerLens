# LedgerLens

A policy-grounded banking copilot. Bank staff upload policy PDFs and transaction CSVs, ask questions, and get answers with page citations. The system also scores transactions for anomalies and explains each flag using the relevant policy text.

```
Q: What should staff do when a transfer empties the originating account?
A: Staff must place the transaction on hold and escalate it to the AML desk within 24 hours [S1].
   [S1] northwind_retail_policy.pdf, page 5
```

## What it does

- **Ask the policies.** Answers come only from uploaded documents. Every claim cites a numbered source that maps to a file and page. If the documents don't cover the question, the copilot says so instead of guessing. Answers that come back without a valid citation are marked *unverified* in the UI.
- **Score transactions.** Upload a PaySim-format CSV. Each row is scored by an Isolation Forest on a SageMaker endpoint and gets reason codes (`ACCOUNT_DRAINED`, `LARGE_AMOUNT`, `DEST_BALANCE_UNCHANGED`, `BALANCE_MISMATCH`, …).
- **Explain flags.** For a flagged transaction, the reason codes drive a policy search, and the model links the transaction to the rules that apply (hold, escalate, file an STR) with page citations.
- **Audit and access control.** JWT auth with `ADMIN` and `ANALYST` roles. Only admins upload policies or create users. Every question and answer is written to `chat_log`.

## Architecture

```mermaid
flowchart LR
    U[Bank staff<br/>browser UI] -->|HTTPS| APIGW[API Gateway<br/>HTTP API]
    APIGW --> API[Spring Boot API<br/>EC2]
    API -->|PDF upload| S3[(S3<br/>policy docs)]
    S3 -->|ObjectCreated| L[Ingestion Lambda<br/>pypdf, chunking]
    L -->|Titan embeddings| BR[Amazon Bedrock]
    L -->|chunks + vectors| DB[(RDS PostgreSQL<br/>pgvector)]
    API -->|similarity search| DB
    API -->|question embedding,<br/>cited answer| BR
    API -->|score rows| SM[SageMaker endpoint<br/>Isolation Forest]
    API & L & SM --> CW[CloudWatch<br/>logs + alarms]
```

More detail, including request flows and design decisions, is in [`docs/architecture.md`](docs/architecture.md).

| Folder | What's in it |
|---|---|
| `backend/` | Spring Boot 3 (Java 21) API: JWT auth, Flyway schema, pgvector retrieval, Bedrock Converse with a citation-required prompt, CSV scoring, flag explanations, and a small web UI in `src/main/resources/static`. |
| `ingestion/` | S3-triggered Lambda: page-level text extraction, page-bounded overlapping chunks, Titan V2 embeddings (1024-d), atomic upsert into pgvector. Also `local_ingest.py` for local mode. |
| `ml/` | Isolation Forest trained on PaySim. `serving/features.py` is shared by training and the endpoint, so the features can't drift apart. Calibrated so a score of 0.5 sits exactly at the chosen flag rate. |
| `infra/` | Terraform: S3, RDS (pgvector), EC2 + IAM role, API Gateway, Lambda in VPC with S3/Bedrock VPC endpoints (no NAT), SageMaker endpoint behind a cost toggle, CloudWatch alarms + SNS. |
| `eval/` | Fictional sample policy, 19 golden questions with expected pages, and a runner that reports hit rate, refusal accuracy, grounding and latency. |

## Run locally (no AWS account needed)

Local mode swaps each AWS dependency for a stand-in: feature-hashing embeddings instead of Titan, an extractive answerer instead of the LLM, rule-based scoring instead of SageMaker, and disk instead of S3. Answers are cruder, but every other part of the pipeline is the same code.

Prerequisites: Java 21, Python 3.10+, Docker. Maven is not needed: `backend/mvnw` (`mvnw.cmd` on Windows) downloads it on first run.

```bash
docker compose up -d db                                   # PostgreSQL 16 + pgvector

cd backend
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run          # http://localhost:8090, login admin / admin12345
cd ..

pip install -r ingestion/requirements-dev.txt
python ingestion/local_ingest.py --file eval/northwind_retail_policy.pdf   # index the sample policy
```

Then open http://localhost:8090 (set `PORT` to use another port):

1. **Ask policies:** try "What is the daily transfer limit for retail savings accounts?"
2. **Transactions:** upload `eval/sample_transactions.csv` (synthetic), then click **Explain** on a flagged row.
3. **Documents:** PDFs uploaded through the UI in local mode are saved to `backend/data/`; index them with `python ingestion/local_ingest.py --pending --storage-dir backend/data`.

Run the evaluation against the running app:

```bash
python eval/run_eval.py --api http://localhost:8090
```

## Deploy to AWS

1. In the Bedrock console, enable access to the chat model you'll use and to `amazon.titan-embed-text-v2:0` in your region (default `ap-south-1`). Set `bedrock_model_id` to a model or inference profile your account can call there.
2. Build the artifacts:
   ```bash
   mvn -f backend/pom.xml package -DskipTests      # backend/target/ledgerlens.jar
   ./ingestion/build_lambda.sh                     # ingestion/dist/ingestion.zip
   ```
3. Create the stack:
   ```bash
   cd infra
   cp terraform.tfvars.example terraform.tfvars    # fill in passwords and the JWT secret
   terraform init && terraform apply
   ```
   `api_url` in the output is the app.
4. Train and deploy the anomaly model (download PaySim from Kaggle first; use Python 3.9/3.10 so `scikit-learn==1.2.1` matches the SageMaker container):
   ```bash
   pip install -r ml/requirements.txt
   python ml/train_anomaly.py --data PS_20174392719_1491204439457_log.csv \
       --upload s3://$(terraform -chdir=infra output -raw artifacts_bucket)/models/anomaly/model.tar.gz
   terraform -chdir=infra apply -var enable_anomaly_endpoint=true
   ```
5. Run the evaluation against `api_url`, record the numbers below, then tear down (see cost notes).

## Evaluation

`eval/golden_questions.json` holds 16 answerable questions (each with the page that answers it and a key phrase the answer must contain) and 3 questions the policy doesn't cover, which the system must refuse.

| Run | Hit rate | Refusal accuracy | Grounded | Contains expected phrase | p50 latency |
|---|---|---|---|---|---|
| Offline retrieval, hashing embeddings (`--offline`, runs in CI) | 16/16 | 3/3 | n/a | n/a | n/a |
| Local mode, full API (2026-12-14) | 16/16 | 3/3 | 16/16 | 15/16 | 12 ms |
| AWS (Bedrock + Titan) | _run it_ | | | | |

In local mode no LLM is called, so latency is only retrieval plus the extractive stand-in, and is not comparable to the AWS run. The one local miss ("When is the Cash Transaction Report filed?") cited the right page but quoted the wrong sentence from it.

The golden set was written against a short, purpose-built policy, so a perfect offline score is expected and is not evidence of production quality. It's a regression check. The useful numbers are the AWS run, and a run against real, longer policies with questions written by someone else.

Anomaly model metrics (ROC AUC, PR AUC, precision/recall at the flag threshold, precision in the top 1%) are written to `ml/artifacts/metrics.json` when you train on PaySim. `isFraud` is used only for evaluation; the model never sees labels.

## Tests

```bash
mvn -f backend/pom.xml test          # unit tests
mvn -f backend/pom.xml verify        # + end-to-end integration test against pgvector (needs Docker)
pytest ingestion/tests ml/tests
```

CI (`.github/workflows/ci.yml`) runs all of the above, the offline eval, and `terraform fmt`/`validate`.

## API

| Method | Path | Role | Purpose |
|---|---|---|---|
| POST | `/api/auth/login` | public | `{username, password}` → `{token, expiresAt, role}` |
| POST | `/api/auth/users` | ADMIN | create a user `{username, password, role}` |
| POST | `/api/chat` | any | `{question}` → `{answer, found, grounded, citations[], latencyMs}` |
| GET | `/api/chat/history` | any | your last 20 questions |
| GET / POST | `/api/documents` | any / ADMIN | list / upload a policy PDF (multipart `file`) |
| DELETE | `/api/documents/{id}` | ADMIN | remove a document and its chunks |
| POST | `/api/transactions` | any | upload a PaySim CSV (multipart `file`) → batch summary |
| GET | `/api/transactions/batches[/{id}]` | any | batches / flagged rows of a batch |
| POST | `/api/transactions/{id}/explain` | any | policy-cited explanation of a flag |

## Cost notes

- The SageMaker endpoint bills per hour while it exists. It is off by default; turn it on for a demo with `-var enable_anomaly_endpoint=true` and back off right after.
- The Bedrock interface VPC endpoint and RDS also bill hourly. Run `terraform destroy` after each demo.
- Keep Bedrock usage small: answers are capped at 800 output tokens and retrieval sends at most 5 chunks.

## Known limitations

- Scanned PDFs without a text layer are marked `FAILED`; there is no OCR step.
- Secrets (DB password, JWT secret) are passed through Terraform variables into instance and Lambda environment variables. Use Secrets Manager for anything beyond a demo.
- The EC2 instance listens on port 8080 publicly so API Gateway can reach it. A production setup would use a private integration (VPC link + internal load balancer).
- Local-mode answers are extractive (they quote the best-matching sentences) and are only a stand-in for the LLM.

## AI tooling log

Record which AI coding tools were used and for what (see `docs/ai-tooling-log.md`). List only tools actually used on this project.
