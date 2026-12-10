# Production hardening: test framework versus educational SUT

The **automation framework** is meant to illustrate production testing practices. The bundled **demo application is intentionally not a production-grade banking platform**. Never deploy the sample with real funds or personal data.

## Required changes before any real institutional usage

1. **Authentication/authorization**: OAuth2/OIDC, RBAC + ABAC/data scopes, negative-authorization tests, separation of duties. The demo has no authentication and exposes local endpoints.
2. **Reliable event publication**: replace DB-write-then-Kafka-send with an atomic transactional outbox and a locking/outbox publisher, or a tested CDC pipeline. The demo can lose publication after a DB commit.
3. **Kafka reliability**: explicit retry/backoff, DLQ, poison event handling, consumer idempotency, schema registry and versioned events.
4. **Money movement**: ledger invariants, rounding, currency-specific minor units, double-entry consistency, concurrency correctness and audit trails. The demo does not move money.
5. **Elasticsearch**: TLS/authentication, index mapping, ILM and retention, refresh policy, redaction, backpressure and reindexing.
6. **Data privacy**: entirely synthetic fixtures; no production PII in logs, screenshots, reports or Kafka topics; short-lived secrets and test credentials.
7. **Deployments**: immutable image digests, image signing, SCA/SAST, Kubernetes NetworkPolicies, pod security, secret management, encrypted disks and TLS.
8. **Resilience**: chaos tests, controlled degradation, tested recovery objectives and dead-letter processing; use Toxiproxy or targeted infrastructure fault injection.
9. **Observability**: set up OpenTelemetry tracing/export and secure collectors with sampling, redaction and bounded cardinality; the sample exposes Prometheus metrics but does not configure a trace collector.
10. **Performance**: dedicated representative environment, agreed SLOs and capacity model. Included JMeter test only checks a toy health endpoint.
11. **Schema evolution**: OpenAPI contract diff checks and consumer-driven contracts, versioned SWIFT/ISO 20022 message fixtures.
12. **Persistence**: use Flyway or Liquibase migrations instead of automatic schema.sql for real services; backup and restore testing.
13. **Oracle**: parameterize the datasource; add a licensed Oracle JDBC driver and an explicit Oracle test matrix for SQL and isolation differences.
14. **Platform**: Helm deployment requires externally provisioned PostgreSQL, Kafka, and Elasticsearch and a pre-created Secret named in values.yaml. Multi-replica safe Kafka/DB design must be reviewed before scaling.
15. **CI/CD**: pin GitHub Actions by SHA for high-assurance builds, attach SBOMs, avoid plain CI secrets, check dependency vulnerability reports.

## Test framework quality gates

- Every new critical transaction behaviour has API/integration coverage and clear ownership.
- Each test uses unique synthetic identifiers; never depends on execution order.
- No arbitrary sleeps for eventual business state; use bounded polling.
- Avoid global mutable test fixtures and shared Playwright objects across threads.
- Each failure publishes a unique correlation ID, assertion context and sanitized logs.
- Tests can run at least locally in Docker and in a clean CI environment.
- Explicit ownership of flaky failures; quarantines have expiry and a linked issue.
- Nightly resilience/load suites run only against pre-approved test infrastructure.
