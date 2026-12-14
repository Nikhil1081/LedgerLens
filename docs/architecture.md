# Architecture

## Components

```mermaid
flowchart TB
    subgraph Client
        UI[Web UI<br/>static/index.html]
    end
    subgraph AWS
        APIGW[API Gateway HTTP API<br/>throttling, access logs]
        subgraph VPC[Default VPC]
            EC2[EC2: Spring Boot API<br/>IAM instance role]
            RDS[(RDS PostgreSQL 16<br/>pgvector, HNSW index)]
            LBD[Lambda: ingestion]
            VPCE[VPC endpoints<br/>S3 gateway, Bedrock interface]
        end
        S3[(S3 policy bucket<br/>SSE, versioned, private)]
        BR[Bedrock<br/>Claude via Converse, Titan Embeddings V2]
        SM[SageMaker endpoint<br/>Isolation Forest]
        CW[CloudWatch logs + alarms → SNS]
    end
    UI --> APIGW --> EC2
    EC2 --> RDS
    EC2 --> S3
    EC2 --> BR
    EC2 --> SM
    S3 -- ObjectCreated policies/*.pdf --> LBD
    LBD --> VPCE --> BR
    LBD --> RDS
```

## Request flows

### Uploading a policy

1. An admin uploads a PDF. The API checks the `%PDF-` magic bytes, sanitises the filename, writes a `policy_documents` row (`PENDING`), then puts the object at `policies/{uuid}/{file}.pdf`. The row is written first so the Lambda can find it when the S3 event fires.
2. S3 triggers the Lambda. It sets `PROCESSING`, extracts text page by page (1-based, as a reader sees them), and chunks each page separately (~900 characters, 150 overlap, sentence-aligned). Because chunks never cross pages, every chunk maps to one citable page.
3. Each chunk is embedded with Titan Text Embeddings V2 (1024 dimensions, normalised). Old chunks are deleted and new ones inserted in one transaction, and the document moves to `READY`. On error it becomes `FAILED` with the message, which the UI shows on hover.

### Asking a question

1. The question is embedded with the same Titan model.
2. pgvector returns the top 5 chunks by cosine distance from `READY` documents (HNSW index). Chunks below a similarity cutoff are dropped. If none remain, the API answers "not found" without calling the LLM.
3. The surviving chunks are labelled `S1..S5` with file and page, and sent with a system prompt that requires a citation on every factual sentence and the exact sentinel `NOT_FOUND` when the excerpts don't answer the question (temperature 0).
4. The API parses `[S1]` / `[S1, S3]` citations, discards labels that weren't provided, and maps the rest back to file and page. If nothing valid was cited, the answer is returned with `grounded: false` and the UI labels it unverified.
5. The question, answer, grounding flag, sources and latency are written to `chat_log`.

### Scoring and explaining transactions

1. A PaySim-format CSV is parsed (header-driven, validated, row limit) and sent to the SageMaker endpoint in batches of 500.
2. The endpoint computes features with `ml/serving/features.py` (the same module used in training), scores with the Isolation Forest, calibrates the score so the training flag quantile maps to 0.5, and attaches reason codes.
3. Rows at or above 0.5 are flagged. **Explain** turns the reason codes into a policy search (for example, `ACCOUNT_DRAINED` searches for rules about emptied accounts), then asks the model which rules apply to this transaction and what steps they require, with citations. The explanation is cached on the row.

## Design decisions

| Decision | Why |
|---|---|
| pgvector in the existing PostgreSQL instead of a separate vector database | One store for relational data and vectors, transactional re-indexing, fewer moving parts and lower cost at this scale. |
| Page-bounded chunks | Citations must point to one page a reviewer can open. Overlap is kept within the page. |
| Refuse before calling the LLM when retrieval is empty | Cheaper, faster, and removes the main path to hallucinated answers. |
| `NOT_FOUND` sentinel plus citation verification | Lets the API tell "not covered" apart from an uncited answer, and catches invented source labels. |
| Bedrock Converse API | Model-agnostic: switching the chat model is a configuration change. |
| Unsupervised Isolation Forest | Real fraud labels are rare and late. PaySim's `isFraud` is used only to measure the model. |
| Shared feature module for training and serving | Prevents train/serve skew, a common source of silent ML bugs. |
| Score calibration to 0.5 | The API threshold stays fixed while the flag rate is chosen at training time (`--contamination`). |
| Lambda in VPC with VPC endpoints, no NAT | Reaches RDS privately; a NAT gateway would be the largest line item on a demo bill. |
| SageMaker endpoint behind a Terraform toggle | Real-time endpoints bill per hour; one variable creates or removes it. |
| `local` mode with stand-ins for each AWS call | The full app, tests and eval run without an AWS account; integration tests run in CI against real pgvector. |
| Admin-created accounts, no self-registration | Fits an internal bank tool. |

## Data model

`app_users`, `policy_documents`, `policy_chunks (embedding vector(1024))`, `transaction_batches`, `transactions`, `chat_log`. See `backend/src/main/resources/db/migration/V1__init.sql`.
