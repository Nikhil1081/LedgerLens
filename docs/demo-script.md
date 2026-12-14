# Two-minute demo script

Setup beforehand: stack deployed (or local mode running), sample policy ingested, anomaly endpoint on, logged in as admin in one tab.

| Time | Show | Say |
|---|---|---|
| 0:00 | Architecture diagram (README) | "LedgerLens answers bank staff's policy questions with page citations, and scores transactions and explains flags using the same policies. Spring Boot on EC2, Bedrock for the LLM and embeddings, pgvector on RDS, a SageMaker anomaly model, all in Terraform." |
| 0:20 | Documents tab: upload `northwind_retail_policy.pdf`, refresh until READY | "Upload lands in S3, a Lambda chunks it page by page and embeds it with Titan into pgvector." |
| 0:40 | Ask: "What is the daily transfer limit for retail savings accounts?" | Point at the citation: "Every claim cites a page. If it can't cite, it's marked unverified." |
| 0:55 | Ask: "What is the interest rate on fixed deposits?" | "Not in the policy, so it says so instead of guessing." |
| 1:05 | Transactions tab: upload `sample_transactions.csv` | "2,000 rows scored by the Isolation Forest endpoint. 40 flagged, with reason codes." |
| 1:25 | Click Explain on the top flag | "The reason codes drive a policy search, and the explanation cites the rules: hold and escalate within 24 hours, file an STR within 7 working days." |
| 1:45 | `eval/results/report-*.md` | "A golden-question set measures retrieval hit rate, refusals, grounding and latency on every change." |
| 1:55 | — | "Endpoint and stack are torn down after demos to keep cost near zero." |
