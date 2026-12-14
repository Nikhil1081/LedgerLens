# AI tooling log

Record each AI coding tool you use on LedgerLens, what it helped with, and the date. List only tools you actually used.

| Date | Tool | Task | Notes |
|------|------|------|-------|
| 2026-12-14 | Claude (Anthropic) | Implemented the scaffold end to end: Spring Boot API (auth, RAG chat with citations, transaction scoring and explanations, UI), ingestion Lambda, Isolation Forest training and SageMaker serving code, Terraform, CI, sample policy, golden set and eval runner, docs. | Unit tests run during the session (Java and Python); the Testcontainers integration test and `terraform validate` run in CI only. |
