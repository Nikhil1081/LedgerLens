# LedgerLens

A policy-grounded banking copilot. Bank staff upload policy PDFs and transaction CSVs, ask questions, and get answers with page citations. The system also scores transactions for anomalies and explains flags using the relevant policy text.

## Architecture

- **backend/**: Spring Boot 3 (Java 21) REST API with JWT auth, PostgreSQL (JPA), and Testcontainers tests. Owns the chat endpoint and orchestrates retrieval, generation, and anomaly scoring.
- **ingestion/**: AWS Lambda that triggers on S3 upload, parses and chunks PDFs, creates embeddings with Amazon Bedrock, and writes vectors to pgvector on RDS.
- **ml/**: Isolation Forest trained on the PaySim synthetic dataset, deployed as a SageMaker real-time endpoint.
- **infra/**: Terraform for S3, Lambda, API Gateway, EC2, RDS, SageMaker endpoint, and CloudWatch alarms.
- **eval/**: Golden question set with expected source pages; reports retrieval hit rate.

## Plan

1. Spring Boot API, PostgreSQL, auth, tests.
2. S3 and Lambda ingestion, then Bedrock RAG with citations.
3. SageMaker anomaly endpoint and Spring integration.
4. AWS deployment, evaluation report, architecture diagram, two-minute demo.

## Cost notes

Delete the SageMaker endpoint and tear down the Terraform stack after each demo. Keep Bedrock usage small.

## AI tooling log

Record which AI coding tools were used and for what (see `docs/ai-tooling-log.md`). List only tools actually used on this project.
