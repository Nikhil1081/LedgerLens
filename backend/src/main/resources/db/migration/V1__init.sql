CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE app_users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(16)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- One row per uploaded policy PDF. The ingestion Lambda moves status PENDING -> PROCESSING -> READY/FAILED.
CREATE TABLE policy_documents (
    id          UUID PRIMARY KEY,
    filename    VARCHAR(255) NOT NULL,
    storage_key VARCHAR(512) NOT NULL UNIQUE,
    status      VARCHAR(16)  NOT NULL,
    page_count  INTEGER,
    chunk_count INTEGER,
    error       TEXT,
    uploaded_by VARCHAR(64),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Chunks never cross a page boundary, so every chunk maps to exactly one citable page.
CREATE TABLE policy_chunks (
    id          BIGSERIAL PRIMARY KEY,
    document_id UUID    NOT NULL REFERENCES policy_documents (id) ON DELETE CASCADE,
    page        INTEGER NOT NULL,
    chunk_index INTEGER NOT NULL,
    content     TEXT    NOT NULL,
    embedding   vector(1024) NOT NULL,
    UNIQUE (document_id, page, chunk_index)
);

CREATE INDEX policy_chunks_embedding_idx ON policy_chunks USING hnsw (embedding vector_cosine_ops);

CREATE TABLE transaction_batches (
    id            UUID PRIMARY KEY,
    filename      VARCHAR(255) NOT NULL,
    row_count     INTEGER      NOT NULL,
    flagged_count INTEGER      NOT NULL,
    scorer        VARCHAR(32)  NOT NULL,
    uploaded_by   VARCHAR(64),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Columns follow the PaySim schema so the same CSVs work for training and for upload.
CREATE TABLE transactions (
    id                 BIGSERIAL PRIMARY KEY,
    batch_id           UUID           NOT NULL REFERENCES transaction_batches (id) ON DELETE CASCADE,
    step               INTEGER        NOT NULL,
    type               VARCHAR(16)    NOT NULL,
    amount             NUMERIC(18, 2) NOT NULL,
    name_orig          VARCHAR(32)    NOT NULL,
    old_balance_orig   NUMERIC(18, 2) NOT NULL,
    new_balance_orig   NUMERIC(18, 2) NOT NULL,
    name_dest          VARCHAR(32)    NOT NULL,
    old_balance_dest   NUMERIC(18, 2) NOT NULL,
    new_balance_dest   NUMERIC(18, 2) NOT NULL,
    is_fraud           BOOLEAN,
    anomaly_score      DOUBLE PRECISION NOT NULL,
    flagged            BOOLEAN        NOT NULL,
    reasons            TEXT,
    explanation        TEXT
);

CREATE INDEX transactions_batch_flagged_idx ON transactions (batch_id, flagged, anomaly_score DESC);

-- Audit trail of every question asked and what the copilot answered.
CREATE TABLE chat_log (
    id         BIGSERIAL PRIMARY KEY,
    username   VARCHAR(64) NOT NULL,
    question   TEXT        NOT NULL,
    answer     TEXT        NOT NULL,
    grounded   BOOLEAN     NOT NULL,
    sources    TEXT        NOT NULL,
    latency_ms BIGINT      NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
