# TalentMatch

TalentMatch is a Java job-matching backend. It parses supported PDF and DOCX resumes without inventing missing facts, lets candidates maintain their profiles and preferences, and returns deterministic job recommendations with a breakdown of matched and missing skills.

The backend runs as five Spring Boot services behind an API gateway. Sample jobs are labeled `[SAMPLE DATA]`. Greenhouse, Lever, and Adzuna integrations are optional and use their public APIs; this project does not crawl job sites.

## Features

- JWT registration, login, refresh, and logout with Redis-backed access-token revocation
- Candidate profiles, preferences, resume upload and parsing
- Job ingestion, normalization, deduplication, and optional external providers
- Explainable job ranking, feedback, saved jobs, and application tracking
- Path-preserving API gateway with Redis-backed per-peer-IP rate limiting
- Separate PostgreSQL databases for auth, resumes, jobs, and recommendations
- Prometheus metrics, Grafana dashboard provisioning, and OTLP traces to Jaeger
- Docker Compose deployment and GitHub Actions service/integration/load checks

## Architecture

```mermaid
flowchart LR
    Client --> Gateway[API Gateway]
    Gateway --> Auth[Auth service]
    Gateway --> Resume[Resume service]
    Gateway --> Jobs[Job service]
    Gateway --> Recommendations[Recommendation service]
    Recommendations --> Auth
    Recommendations --> Resume
    Recommendations --> Jobs
    Auth --> AuthDB[(Auth DB)]
    Resume --> ResumeDB[(Resume DB)]
    Jobs --> JobsDB[(Jobs DB)]
    Recommendations --> RecDB[(Recommendations DB)]
    Gateway --> Redis[(Redis)]
    Prometheus --> Gateway
    Prometheus --> Auth
    Prometheus --> Resume
    Prometheus --> Jobs
    Prometheus --> Recommendations
    Gateway -. OTLP traces .-> Jaeger[Jaeger]
    Auth -. OTLP traces .-> Jaeger
    Resume -. OTLP traces .-> Jaeger
    Jobs -. OTLP traces .-> Jaeger
    Recommendations -. OTLP traces .-> Jaeger
```

Services own their data and migrations. Internal candidate/job lookups use service-token-protected REST APIs; recommendation-service calls the shared ranking engine in `talentmatch-core`. The services use synchronous calls and the current Compose deployment is a single-host baseline, not a highly available production environment. See [architecture](docs/architecture.md), [engineering decisions](docs/engineering-decisions.md), and [service status](docs/microservices.md).

## Technology

Java 21, Spring Boot 3.5, Maven, Spring Cloud Gateway, Spring Data JPA, PostgreSQL, Flyway, Redis, JWT, Apache Tika, PDFBox, Apache POI, Micrometer, Prometheus, Grafana, Jaeger, JUnit 5, Mockito, Testcontainers, Docker Compose, k6, and GitHub Actions.

## Run locally

Requirements: Docker with Compose. Copy `.env.example` to `.env`, then replace the local database, Redis, Grafana, JWT, and service-token credentials with separate random values. Do not commit `.env`.

```powershell
docker compose -f docker-compose.services.yml -f docker-compose.services.local.yml up --build --wait
```

The gateway listens on `http://localhost:8080`. The local override publishes service, data-store, management, and observability ports for development. To use the base deployment without those debug ports, omit `docker-compose.services.local.yml`.

The base Compose file requires `DB_USERNAME`, `DB_PASSWORD`, `REDIS_PASSWORD`, `JWT_SECRET`, `SERVICE_TOKEN`, `GRAFANA_ADMIN_USER`, and `GRAFANA_ADMIN_PASSWORD`. JWT and service-token secrets must be separate and at least 32 bytes. Further configuration and lifecycle checks are in [microservices.md](docs/microservices.md).

## Test and verify

Java 21 and Maven 3.9 are needed for tests:

```powershell
mvn -B -f services/pom.xml test
```

Docker is required for Testcontainers integration tests. CI runs service tests and an isolated Compose flow, validates Prometheus scraping and Jaeger trace propagation, checks rate limiting, and executes the k6 baseline. See [contributing](CONTRIBUTING.md) for change guidelines.

## Verified performance and observability

The latest [CI end-to-end run](https://github.com/manikandanvijayakumarofficial-swe/talent-match/actions/runs/51457861997) found all five Prometheus targets up and a trace shared by gateway and auth-service spans. Its three-minute, 20-VU gateway profile recorded **21.71 ms p95 API duration**, **0% failed HTTP requests across 3,582 requests**, and **3,580/3,580 passing endpoint checks**. The 100-request burst test observed accepted traffic and HTTP `429` responses.

These are hosted-CI measurements with the sample catalog, not production capacity claims. See [performance.md](docs/performance.md) and the sanitized CI summaries linked from [github-and-resume.md](docs/github-and-resume.md).

## Known limitations

- The Compose deployment is single-host. Use managed/high-availability PostgreSQL and Redis, backups, a secret manager, TLS at a trusted ingress, and durable external telemetry storage before real production use.
- CI performance results do not replace a load test on target-like hardware with resource utilization recorded.
- Recommendation-service currently fetches up to 100 active jobs synchronously from job-service.
- Trace sampling defaults to 10%; CI temporarily uses 100% to verify trace propagation.
- Optional external providers require their own configuration. Adzuna reads one page and is not treated as a full-board snapshot.

## Documentation

- [Architecture](docs/architecture.md)
- [API design](docs/api-design.md)
- [Database design](docs/database-design.md)
- [Engineering decisions](docs/engineering-decisions.md)
- [Job ingestion](docs/job-ingestion.md)
- [Recommendation engine](docs/recommendation-engine.md)
- [Resume processing](docs/resume-processing.md)
- [Security](docs/security.md)
- [Performance](docs/performance.md)
- [Interview preparation](docs/interview-preparation.md)
- [GitHub and resume material](docs/github-and-resume.md)
