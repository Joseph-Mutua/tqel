# Transaction Quality Engineering Lab (TQEL)

**Java-first automation architecture for a simulated financial transaction system.**

This is an educational reference framework, **not Vyntra source code** and **not a production payment service**. The automation design is meant to be extended for real products. The demo application is deliberately simpler and must never process customer data or actual money. See [production hardening](docs/PRODUCTION-HARDENING.md).

## What's implemented

- Java 17, Maven, JUnit 5, REST Assured, JSON Schema and Awaitility
- Playwright **Java** UI example (opt-in)
- Spring Boot 4.1.2 sample API with payment state transitions
- PostgreSQL storage with explicit decimal semantics and idempotency keys
- Kafka event producer/consumer and message-correlation integration test
- Elasticsearch document indexing and verification test
- Isolated Testcontainers tests for PostgreSQL, Kafka and Elasticsearch
- JMeter **Java DSL** performance example (opt-in)
- Docker Compose: API, PostgreSQL, Kafka, Elasticsearch, Prometheus, Grafana, OpenTelemetry collector
- GitHub Actions pipeline with build, readiness polling, tests and failure artifacts
- Kubernetes Helm chart for the app, with **external dependencies assumed**
- OpenAPI contract reference and risk-based QA test matrix

**Not implemented as working functional scenarios:** Oracle-specific regression, AML/ML models, sanctions lists, SWIFT/ISO 20022 parsing, production authentication/RBAC, transactional outbox, failure injection, fully instrumented cross-service tracing, and real load/SLO validation. Instructions describe how to integrate them for a real SUT.

## Prerequisites

- Java 17 and Maven 3.9+
- Docker Engine/Desktop with Compose v2; allocate ~6–8 GB RAM for Elasticsearch, Kafka and the app
- Git and curl; for UI execution install Playwright's Chromium browser
- A Unix shell (Linux/macOS/WSL2/Git Bash). Windows PowerShell commands are provided below.

## Quick start — Linux, macOS or WSL2

From project root:

```bash
java -version
mvn -version
docker compose version

docker compose -f infra/docker-compose.yml up --build -d
bash scripts/health-check.sh
curl -s http://localhost:8080/actuator/health

# Unit/smoke layer; requires the app to be running
mvn -B -f demo-service/pom.xml test
mvn -B -f automation/pom.xml test

# API, Postgres, Kafka, Elasticsearch, health/metrics integration tests,
# plus isolated Testcontainers tests. UI and performance are opt-in.
mvn -B -f automation/pom.xml verify
```

The first run downloads Maven artifacts and several container images and may consume significant time.

Optional browser test:

```bash
mvn -B -f automation/pom.xml -Dexec.classpathScope=test \
 -Dexec.mainClass=com.microsoft.playwright.CLI \
 -Dexec.args='install chromium' test-compile exec:java
RUN_UI=true mvn -B -f automation/pom.xml verify
```

Optional lightweight performance example:

```bash
RUN_PERFORMANCE=true mvn -B -f automation/pom.xml verify
```

To stop and remove all demo data:

```bash
docker compose -f infra/docker-compose.yml down -v
```

## Windows PowerShell

```powershell
docker compose -f infra/docker-compose.yml up --build -d
Invoke-RestMethod http://localhost:8080/actuator/health
mvn -B -f automation/pom.xml verify
$env:RUN_UI = 'true'
mvn -B -f automation/pom.xml -Dexec.classpathScope=test '-Dexec.mainClass=com.microsoft.playwright.CLI' '-Dexec.args=install chromium' test-compile exec:java
mvn -B -f automation/pom.xml verify
Remove-Item Env:RUN_UI
```

Use JDK 17 for this lab to match the demo application's target. The framework sources are compiled for Java 17.

## Service URLs (localhost only)

| URL | Meaning |
|---|---|
| http://localhost:8080 | Simple transaction inspector UI |
| http://localhost:8080/actuator/health | Spring health |
| http://localhost:8080/actuator/prometheus | Metrics |
| http://localhost:9200 | Elasticsearch |
| http://localhost:9090 | Prometheus |
| http://localhost:3000 | Grafana (local-only admin password in compose) |
| http://localhost:4318 | OpenTelemetry OTLP HTTP collector |

**Local development security:** PostgreSQL, Kafka and Elasticsearch deliberately have test credentials/security disabled and are loopback bound for the demo. Do not expose them to a public or shared network. Grafana has a local demonstration password that must not be reused.

## First manual API request

```bash
curl -i -X POST http://localhost:8080/api/transactions \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: walkthrough-001' \
  -d '{"reference":"QA-DEMO-001","amount":125.50,"currency":"KES"}'
```

Expected `202 Accepted` with a UUID `id` and initial `PENDING`. Fetch that ID using `GET /api/transactions/{id}`; it should transition to `COMPLETED`. Try amount `12500.00` to see `REVIEW`.

Each payment is written to PostgreSQL; a Kafka event triggers a consumer to update its state and index a document in Elasticsearch. This **is not** an atomic financial transaction: see `docs/PRODUCTION-HARDENING.md`.

## Where things live

```text
transaction-quality-engineering-lab/
├── demo-service/             Spring Boot system under test
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main/
├── automation/               Separate QA automation Maven project
│   ├── pom.xml
│   └── src/test/java/dev/tqel/qa/
│       ├── PaymentApiIT.java
│       ├── TransactionDatabaseIT.java
│       ├── KafkaEventIT.java
│       ├── SearchIndexIT.java
│       ├── BrowserUiIT.java
│       ├── MonitoringIT.java
│       ├── PaymentPerformanceIT.java
│       ├── PostgresContainerIT.java
│       ├── KafkaContainerIT.java
│       └── ElasticsearchContainerIT.java
├── contracts/openapi.yaml    Documented API contract
├── infra/                    Docker, Prometheus, Grafana, OTLP
├── helm/tqel/                Reference Kubernetes chart
├── .github/workflows/qa.yml  Pull-request pipeline
├── docs/                     Tutorial, test matrix, hardening
└── scripts/health-check.sh
```

## Maven lifecycle

- `mvn -f demo-service/pom.xml test`: runs isolated unit tests for the toy fraud threshold rule.

- `mvn -f automation/pom.xml test`: runs classes suffixed `Test` (fast smoke in this reference). This still requires an already running sample API.
- `mvn -f automation/pom.xml verify`: also runs classes suffixed `IT` through Failsafe; all integration tests and standalone Testcontainers examples. UI and load are opt-in via `RUN_UI` and `RUN_PERFORMANCE`.
- `mvn -f automation/pom.xml -Dit.test=PaymentApiIT verify`: target the API integration class.
- `mvn -f automation/pom.xml -Dit.test=KafkaEventIT verify`: target Kafka event verification.
- `mvn -f automation/pom.xml -Dit.test=PostgresContainerIT verify`: verify isolated disposable PostgreSQL. This class uses Docker but not the running demo application.

If you want **completely standalone** tests without prestarted infrastructure, extend the system-under-test bootstrap with full multi-container Testcontainers orchestration and dynamically inject the broker/database/search URLs into the app. The current reference deliberately demonstrates both Compose-backed end-to-end tests and isolated dependency tests.

## Real-world adaptation roadmap

1. Replace `PaymentClient` endpoints with actual product APIs and authentication.
2. Add namespaced test tenants, synthetic transaction event builders, secure configuration and cleanup.
3. Version payment message fixtures, including ISO 20022/SWIFT parsing assertions.
4. Add fraud/AML scenarios using deterministic model/rule fixtures and expected decision records.
5. Implement negative RBAC/data-scope testing for all search and reporting surfaces.
6. Add OpenAPI breaking-change checks and consumer-driven contracts to CI.
7. Add Toxiproxy/Kubernetes fault-injection tests and define recovery invariants.
8. Test against Oracle with a dedicated licensed driver and vendor-specific suite.
9. Introduce image SBOM, dependency scanning, secure secrets and signed artifacts.

Read [the full step-by-step tutorial](docs/TUTORIAL.md), [the test matrix](docs/QA-TEST-MATRIX.md) and [the production hardening checklist](docs/PRODUCTION-HARDENING.md).

## Verification disclosure

The source files have been generated and structurally checked, but Maven dependency resolution, Docker boot, full Java compilation, and runtime integration execution could **not** be performed in the authoring environment because Maven, Docker and outbound Maven Central access were unavailable. Treat this as an executable starter intended for local validation, **not** a certified passing repository. If a version-specific API mismatch appears on your machine, resolve it via the linked upstream documentation and keep the regression test demonstrating the corrected behaviour.
