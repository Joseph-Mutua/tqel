# Risk-based QA matrix for a transaction intelligence platform

| Domain | High-value tests | Tools | Owner / cadence |
|---|---|---|---|
| Payment API | schema validation, idempotency replay/conflict, invalid amounts, auth failures | REST Assured, JUnit | API QA, every PR |
| Payment lifecycle | accepted, completed, review, rejection, settled or reversed (real SUT only) | REST Assured, Awaitility | Integration QA, every PR |
| Kafka | payload contracts, same-key ordering, duplicate delivery, crash/replay, DLQ | Kafka clients, Testcontainers | Integration QA, every PR / nightly |
| Database | NUMERIC precision, concurrent writes, transaction isolation, rollback and dedup | JDBC, PostgreSQL TC, Oracle matrix | Data QA, nightly |
| Elasticsearch | indexing completeness, read-your-writes expectations, original message integrity, filters, RBAC | Java client or HTTP API | Search QA, every PR |
| Fraud | review/accept boundary, controlled FP/FN fixtures, rule versions and audit | API + synthetic deterministic fixtures | Financial crime QA, nightly |
| AML | structuring, velocity, sanctions screening, cases and false-positive clearance | domain fixtures and API tests | Financial crime QA, nightly |
| Transaction track/trace | event correlation, duplicates, late events, SLAs, wrong merges, search/visibility | API, Kafka, DB, Elasticsearch | Integrations QA, nightly |
| UI | case review, search, accessibility, RBAC, download permissions | Playwright Java | UI QA, selected CI |
| Security | authentication, cross-tenant access, sensitive logs, token expiration | RestAssured and security scanners | AppSec, CI + dedicated |
| Resilience | rolling restart, broker unavailable, consumer crash, retries, duplicate effects | Toxiproxy, Kubernetes, Testcontainers | SRE + QA, scheduled |
| Load | realistic RPS/think time, P95/P99, error % and business correctness | JMeter Java DSL, metrics | Performance QA, pre-release |
| Operability | readiness, metrics, tracing propagation and dashboards | Prometheus/Grafana/OTel | SRE + QA, CI/nightly |

The included demo **only implements** a subset. Fraud scoring is a fixed amount threshold, *not* a real ML/AML engine. There is no ISO 20022 parser, sanctions-screening logic, Oracle runtime, authorization, or chaos injection. These are integration-extension tracks for a real SUT and are not claimed as passing tests.
