# Step-by-step: build a Java-first transaction automation framework

This walkthrough complements the repository root `README.md`. Open the source files side-by-side as you work. All sample endpoints and rules are fictional.

## Step 1 — Define the system and quality risks

A simulated payment moves through:

1. `POST /api/transactions` validates request, generates UUID and persists `PENDING`.
2. Spring Kafka publishes an event keyed by the transaction UUID.
3. Kafka listener evaluates a toy threshold: amounts >= 10,000 require `REVIEW`; otherwise `COMPLETED`.
4. PostgreSQL stores current state and Elasticsearch receives a searchable copy.
5. `GET /api/transactions/{id}` returns the business state; the HTML UI displays it.

**Financial invariant**: one idempotency key must represent one logical payment with an identical payload. Other high-priority risks: loss of a Kafka event, duplicate processing, wrong amount precision, a stuck state, an unindexed transaction, or a false success signal.

Real AML/ML scoring, movement of funds, sanctions matching and ISO 20022 parsing are *out of scope for the demo SUT* but in scope for the proposed platform quality strategy.

## Step 2 — Install tooling

Install Temurin JDK 17, Maven 3.9+, Docker Desktop/Engine + Compose v2, Git, curl and an IDE. On Windows enable WSL2-backed Docker Desktop. Allocate enough RAM for Elasticsearch and Kafka.

```bash
java -version
mvn -version
docker version
docker compose version
```

Read `demo-service/pom.xml`: Spring Boot 4.1.2, `spring-boot-starter-webmvc`, JDBC, validation, Spring Kafka starter, Actuator, Prometheus and OTel exporter. `automation/pom.xml` holds JUnit, REST Assured, Playwright Java, Awaitility, Kafka clients, JDBC, Testcontainers, JSON Schema and JMeter Java DSL.

**Why split the SUT and tests?** Real QA automation often tests a separately deployed service. This keeps the test framework independent of application internals and encourages stable public/API assertions.

## Step 2b — Run a pure business-rule unit test

The sample includes a small `RiskRules` class with a boundary at 10,000. Run its Java/JUnit tests independently of Docker:

```bash
mvn -B -f demo-service/pom.xml test
```

These are genuine isolated unit tests. They do **not** demonstrate realistic AML or machine-learning fraud scoring.

## Step 3 — Bring up the application infrastructure

```bash
docker compose -f infra/docker-compose.yml up --build -d
docker compose -f infra/docker-compose.yml ps
docker compose -f infra/docker-compose.yml logs -f app
```

Services include PostgreSQL, Kafka, Elasticsearch, the Spring app, Prometheus, Grafana, and an OTLP collector that prints traces to its logs. Each financial message is simulated, not real SWIFT or ISO 20022 data.

Poll application readiness:

```bash
bash scripts/health-check.sh
```

**Debugging:** if the app cannot start, inspect `docker compose ... logs postgres kafka elasticsearch app`, confirm that local ports are free, and check Docker's memory allocation. Avoid solving dependency readiness by inserting fixed sleeps into tests.

## Step 4 — Exercise the API manually

```bash
curl -i http://localhost:8080/actuator/health
curl -i -X POST http://localhost:8080/api/transactions \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: sample-001' \
  -d '{"reference":"QA-SAMPLE-001","amount":250.00,"currency":"KES"}'
```

Capture the returned `id`, and issue `GET /api/transactions/{id}`. `PENDING` should eventually become `COMPLETED`.

Change to `12500.00` with a fresh key to reach `REVIEW`. Send an invalid negative amount and expect 400. Replay the first key with identical payload: expect the same `id`. Replay with a different amount: expect 409.

**Question to ask**: why is HTTP 202 alone inadequate as a business assertion? Because asynchronously queued processing can still fail.

## Step 5 — Create a reusable API client

In `automation/src/test/java/dev/tqel/qa/PaymentClient.java` we centralize request construction and reusable behaviour. Every transaction test uses a unique UUID-based reference and idempotency key.

```java
PaymentClient client = new PaymentClient();
String id = client.createUnique(new BigDecimal("125.50"))
    .then().statusCode(202).extract().path("id");
```

For real Vyntra integrations, extend the client layer with auth token acquisition, mTLS, headers, correlation IDs, response schema validation and guarded logging. Never log real secrets or customer payment data.

## Step 6 — Write API and eventual-state tests

`PaymentApiIT.java` demonstrates happy path, review path, idempotency and invalid amount. It uses Awaitility instead of arbitrary `Thread.sleep`:

```java
await().atMost(Duration.ofSeconds(40))
    .pollInterval(Duration.ofMillis(350))
    .untilAsserted(() -> api.get(id).then()
        .body("status", equalTo("COMPLETED")));
```

The timeout is a **test-environment bound**, not a payment processing SLA. Real SLOs must be agreed with product and performance engineering. Save failing response bodies and business IDs, sanitized before publishing artifacts.

## Step 7 — Validate contracts, not just HTTP codes

`contracts/openapi.yaml` documents the demo endpoints. `automation/src/test/resources/schemas/payment.json` defines required response fields and status enum. REST Assured checks the response against JSON Schema.

For a mature system: verify OpenAPI changes with a spec diff, validate every documented error case, and run consumer-driven contracts for downstream clients. Treat sample contract documents as reference material until automatically wired into CI; the included schema assertion validates response shape but is not a full OpenAPI drift gate.

## Step 8 — Validate persistence precisely

`TransactionDatabaseIT.java` queries PostgreSQL by UUID and asserts the expected persisted state. `PostgresContainerIT.java` starts an **isolated database** and verifies decimal arithmetic. Run:

```bash
mvn -B -f automation/pom.xml -Dit.test=TransactionDatabaseIT verify
mvn -B -f automation/pom.xml -Dit.test=PostgresContainerIT verify
```

When adapting to Oracle, keep a `DataSource` or JDBC-based repository interface and build a separate test matrix. Oracle's syntax, types, default transaction behaviour and migration rules can differ. Do not assume SQL that passes on PostgreSQL proves Oracle compatibility.

## Step 9 — Validate asynchronous Kafka events

`KafkaEventIT` subscribes before publishing, waits for consumer partition assignment and checks the key/value against the created UUID. `KafkaContainerIT` verifies an isolated Kafka broker can create a topic.

More important production scenarios: duplicate delivery, out-of-order events across keys/partitions, retry after consumer crash, incompatible schema, lag growth, DLQ routing and idempotent external side effects. An event seen in Kafka does **not** imply financial processing succeeded.

## Step 10 — Validate Elasticsearch indexing

`SearchIndexIT` sends a payment and polls `GET /transactions/_doc/{id}` until the expected indexed state appears. `ElasticsearchContainerIT` runs a disposable search service.

Extend with search filters, paging, sort order, mappings, exact versus analyzed fields, indexes under bulk load, access restrictions, document reconciliation and indexing lag measurements. For Vyntra-style transaction observability, also test original-message retention and correlation of late and out-of-order messages.

## Step 11 — Automate the UI in Java

`BrowserUiIT` uses Playwright **Java**, not Playwright's TypeScript test runner. Create an isolated BrowserContext, use accessibility-based selectors, close resources, and capture a screenshot on failure.

```bash
mvn -B -f automation/pom.xml -Dexec.classpathScope=test \
 -Dexec.mainClass=com.microsoft.playwright.CLI \
 -Dexec.args='install chromium' test-compile exec:java
RUN_UI=true mvn -B -f automation/pom.xml -Dit.test=BrowserUiIT verify
```

For concurrent UI tests, do not share Playwright objects across threads. Start one Playwright instance per thread/class or use appropriate test-runner isolation. Add authenticated investigator workflows, role-specific access and accessibility checks in a real product.

## Step 12 — Test observability

`MonitoringIT` verifies the app publishes Prometheus JVM metrics. Prometheus scrapes the application; Grafana is provisioned with a Prometheus datasource. The OTel collector receives demo traces over OTLP HTTP and prints them to its logs.

```bash
curl -s http://localhost:8080/actuator/prometheus | head
# Grafana: http://localhost:3000
# Prometheus: http://localhost:9090
docker compose -f infra/docker-compose.yml logs otel-collector
```

A production QA team should test correlation-ID propagation, redaction, trace sampling, alert firing and traceability from HTTP request through Kafka handling and DB/search actions. An OTel endpoint accepting data is not proof of complete end-to-end trace propagation.

## Step 13 — Performance test with Java

`PaymentPerformanceIT` uses `jmeter-java-dsl` and asserts a sample P99 threshold against the health endpoint. Opt in:

```bash
RUN_PERFORMANCE=true mvn -B -f automation/pom.xml -Dit.test=PaymentPerformanceIT verify
```

This is **not** a transaction throughput benchmark. For legitimate capacity testing, use representative request mixtures, controlled ramp-up, realistic think times, P95/P99 latency, error budgets, Kafka consumer lag, database contention and index lag, while verifying business invariants. Never run load against production without explicit authorization.

## Step 14 — Test deployment and Kubernetes

The Helm chart in `helm/tqel` deploys only the application. It assumes externally provided database, Kafka and Elasticsearch services, a Kubernetes registry image, and a pre-created Secret holding the PostgreSQL password.

```bash
helm lint helm/tqel
helm template transaction-lab helm/tqel
# Once a real image, services, and Secret exist:
# helm upgrade --install transaction-lab helm/tqel -n qa-lab --create-namespace
```

Verify readiness and liveness probes, resource constraints, rollout behaviour and graceful Kafka consumer interruption. Do not run this demo as a real payment system; it omits production safeguards.

## Step 15 — Build CI/CD quality gates

`.github/workflows/qa.yml` starts the environment, checks readiness, installs Playwright Chromium, runs Maven verify, captures test results and prints container logs on failure. It uses GitHub Actions because one CI system is enough to demonstrate principles that also transfer to Jenkins or GitLab CI.

A mature pipeline should separate fast checks from heavy suites:

- **PR gate**: compile, unit, schema/contract, fast integration tests, security scan.
- **Post-merge**: wider API/UI suites and change-impact coverage.
- **Nightly**: cross-browser, compatibility, broker restarts, indexing reconciliation.
- **Release**: performance, resilience, upgrade/migration and rollback rehearsals.

Each suite should have named owners, budgets and documented quarantine rules. Avoid burying flakiness with unlimited reruns.

## Step 16 — Extend to actual banking scenarios

Build dedicated fixture families for:

- **Fraud:** known account takeover patterns, unusual beneficiary, false-positive acceptance, risk score stability.
- **AML:** structuring, rapid flows, related accounts, rule changes, evidence and case history.
- **Sanctions:** exact/fuzzy/transliteration matches, watchlist changes, clearance and dual-control approval.
- **Payment trace:** initiation to settlement, missing lifecycle event, out-of-order correlations, transaction merges, stale SLA thresholds.
- **ISO 20022:** schema versions, `pacs.008`, `pacs.002`, message rejections, identifiers and preserved original messages.
- **Oracle:** authorization-safe JDBC checks against a representative Oracle test database using a licensed driver.
- **Resilience:** Toxiproxy network cuts, Kafka broker failure, DB connection exhaustion, index refresh delay, concurrent idempotency requests.

None of those domain capabilities is simulated by the toy threshold rule; build each against an actual contract and controlled environment before calling the suite production-ready.

## Step 17 — Interview explanation (30 seconds)

> I designed a Java-first automation framework that isolates API, UI, persistence, messaging and search assertions. JUnit and Maven orchestrate tests, REST Assured validates contracts and business outcomes, Playwright Java covers user journeys, and Awaitility handles asynchronous state safely. Docker and Testcontainers give us reproducible dependencies, JMeter Java DSL supports performance scenarios, and CI publishes actionable failure evidence. The main principle is that an accepted request is not automatically a successful financial transaction; tests verify the entire observable business lifecycle.

## What to validate before declaring the project complete

1. Maven `verify` runs with no failures on a clean machine.
2. Docker Compose starts every service without manual timing hacks.
3. Every important test reliably fails when its targeted behavior is intentionally broken (mutation/negative testing).
4. Browser tests run on Chrome/Firefox/WebKit where required.
5. Integration tests don't depend on execution order or shared fixtures.
6. Logs and reports never contain secrets or identifying transaction data.
7. Real Oracle, Kafka error recovery, fraud rules, OpenAPI drift validation and security tests have explicit separate implementation/acceptance criteria.

**Verification note:** this reference was generated without an available Maven build/runtime environment; these steps describe intended execution, not a claim that integration execution has already passed.
