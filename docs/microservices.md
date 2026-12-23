# Microservices migration status

The original Spring Boot application remains the working baseline. Code under `services/` is a gradual extraction, not yet a replacement production deployment.

## Current modules

| Module | Responsibility | State |
| --- | --- | --- |
| `talentmatch-core` | Shared recommendation engine, parsing, enums, API/auth utilities, and event records | Builds and has unit tests |
| `auth-service` | Registration, login, user identity, candidate profiles, and preferences | Builds; auth and candidate-data unit-tested; PostgreSQL and Redis required at runtime |
| `resume-service` | Resume file validation, extraction, parsing, and owned metadata lookup | Builds; document extraction and latest parsed-resume lookup tested; PostgreSQL and Redis required at runtime |
| `job-service` | Sample catalog ingestion, deduplication, searchable active jobs | Builds; provider and fingerprint tested; PostgreSQL and Redis required at runtime |
| `recommendation-service` | Scores jobs fetched from job-service using candidate data from auth- and resume-services; owns recommendations, feedback, saved jobs, and application tracking | Builds; ranking and lifecycle behavior tested with unit tests and PostgreSQL/Redis Testcontainers |
| `api-gateway` | Routes public API paths to the owning service without changing their paths; Redis-backed client-IP throttling | Builds; forwarding, Authorization propagation, and HTTP `429` rate limiting tested |

The Compose deployment now has a production-oriented single-host baseline: internal service/database ports are not published, the gateway uses a Redis-backed per-peer-IP rate limit, credentials are required and validated, actuator management ports are private, and Prometheus metrics plus OTLP traces are configured. This is not a highly available production deployment: use managed, backed-up database/Redis services, a secret manager, TLS termination, and persistent external telemetry storage before serving real users. The services share a JWT signing secret and a high-entropy `SERVICE_TOKEN`. Access-token revocation is stored in Redis and authenticated requests fail closed with `503` if Redis is unavailable.

## Build and tests

Run the services reactor from the repository root:

```powershell
mvn -f services/pom.xml test
```

GitHub Actions runs the monolith verification and, in a separate job, the service tests, clean Compose-backed gateway lifecycle, rate-limit and k6 baseline checks on pushes and pull requests. The job generates per-run credentials, uses a unique Compose project and fresh volumes, waits for service health, uploads k6 summaries for 30 days, prints recent service logs on failure, and removes only its isolated stack.

The root monolith is still built and tested separately:

```powershell
mvn test
```

Verification completed for this migration slice:

- The service reactor ran 46 tests with 0 failures and 0 skips after the production-hardening changes.
- The gateway rate-limit integration test used Redis Testcontainers and confirmed that requests beyond the burst receive `429`; differing caller-supplied `X-Forwarded-For` values do not change the rate-limit key.
- The recommendation lifecycle integration test ran against real PostgreSQL and Redis Testcontainers, covering persistence, dismissal/regeneration, user ownership, application updates, and Redis token revocation.
- The monolith suite ran 14 tests with 0 failures and 0 skips, including its Docker-backed application flow.
- The Compose stack built and all five services reported healthy. A gateway workflow registered a candidate, saved and retrieved profile/preferences, and returned 8 recommendations; a second user saw an empty profile.
- A gateway lifecycle smoke test generated/listed recommendations, saved a job, created and updated an application, dismissed a job and confirmed it disappeared after regeneration, verified duplicate saves return `409`, and confirmed another user cannot read that recommendation (`404`).
- The repeatable gateway smoke script lives at `services/scripts/Test-GatewayLifecycle.ps1`. Its workflow was exercised against the live Compose stack: 8 initial recommendations, 7 after dismissal, duplicate save `409`, and cross-user recommendation `404`.
- A temporary DOCX resume uploaded through the gateway reached `COMPLETED`. Parsed skills (`Java`, `Spring Boot`, `PostgreSQL`) were used by recommendations, whose top result matched all three. This used only the local sample catalog, not external job providers.

The [CI end-to-end run](https://github.com/manikandanvijayakumarofficial-swe/talent-match/actions/runs/51457861997) passed the service tests and Compose lifecycle, confirmed all five Prometheus targets were up, and found gateway and auth-service spans sharing a trace in Jaeger. Its three-minute, 20-VU baseline recorded a 21.71 ms p95 gateway API duration, 0.00% failed HTTP requests across 3,582 requests, and 3,580 of 3,580 successful endpoint checks. The 100-request rate-limit burst observed both accepted traffic and HTTP `429` responses. CI uploaded sanitized JSON summaries for 30 days. These are measurements on a hosted CI runner with the sample catalog, not a production capacity guarantee.

## Local service addresses

| Component | Local port | Notes |
| --- | ---: | --- |
| API gateway | 8080 | Only application port published by the base Compose deployment |
| Auth, resume, job, recommendation | 8081-8084 | Published only by the local override |
| Management endpoints | 9080-9084 | Private in the base deployment; local override maps them for development |
| PostgreSQL / Redis | 5433 / 6379 | Published only by the local override |
| Prometheus / Grafana / Jaeger UI | 9090 / 3000 / 16686 | Published only by the local override |

Set `JWT_SECRET` and `SERVICE_TOKEN` to separate random values of at least 32 bytes, plus `DB_USERNAME`, `DB_PASSWORD`, `REDIS_PASSWORD`, `GRAFANA_ADMIN_USER`, and `GRAFANA_ADMIN_PASSWORD`. Production mode refuses missing credentials and validates the JWT and service-token lengths at startup. JWT-protected services use authenticated Redis for token revocation.

The base stack is `docker-compose.services.yml`; it publishes only gateway port 8080. For local debugging, `docker-compose.services.local.yml` additionally publishes service, data-store, management, and observability UI ports. Copy `.env.example` to `.env`, replace its local-only credentials, then run:

```powershell
docker compose -f docker-compose.services.yml -f docker-compose.services.local.yml up --build --wait
```

The base deployment initializes separate PostgreSQL databases for auth, resume, jobs, and recommendations. To start the gateway-only baseline without publishing debug ports, omit the local override. The Compose production profile enables graceful shutdown, bounded database pools, strict error responses, private health/metrics ports, and structured JSON logs.

After the gateway reports healthy, run the repeatable real-stack workflow:

```powershell
.\services\scripts\Test-GatewayLifecycle.ps1
```

It registers two local test accounts and exercises recommendations, feedback, saved jobs, applications, and user isolation through port 8080. It removes the saved-job row at the end; the test users, feedback, and application rows remain in the local databases. The script checks gateway readiness through the local management port 9080.

The gateway is a path-preserving reverse proxy; JWT authentication and authorization remain enforced by each downstream service. Each routed API path is limited per TCP peer IP to 20 requests per second with a burst of 40; rejected requests receive HTTP `429`. The resolver intentionally ignores arbitrary `X-Forwarded-For` values. If deployed behind a proxy, configure a trusted-proxy-aware client-IP resolver or enforce the per-client limit at the trusted ingress; otherwise all clients behind that proxy share a bucket.

## Metrics, traces, and load testing

Each service exports Prometheus metrics and health/readiness endpoints on its private management port. Prometheus scrapes all five services, Grafana provisions a service overview dashboard, and services export OTLP/HTTP traces to Jaeger at a configurable endpoint. Production sampling defaults to 10%; trace and span identifiers are included in structured logs. In the local override, open Grafana at `http://localhost:3000` (credentials from `.env`), Prometheus at `http://localhost:9090`, and Jaeger at `http://localhost:16686`.

The k6 scripts live under `services/load-test/`. GitHub Actions runs both and uploads their JSON summaries as a downloadable artifact. The gateway baseline uses 20 virtual users for three minutes with p95 request latency under 1.5 seconds and fewer than 1% failed requests; the separate rate-limit run sends a burst and requires both accepted traffic and an HTTP `429`. These are starter thresholds, not a capacity guarantee. To run them after the local stack is healthy:

```powershell
docker compose -f docker-compose.services.yml -f docker-compose.services.local.yml --profile load-test run --rm k6 run /scripts/gateway.js
docker compose -f docker-compose.services.yml -f docker-compose.services.local.yml --profile load-test run --rm k6 run /scripts/rate-limit.js
```

The load scripts create test accounts and recommendation data. Use a disposable Compose project/database for repeatable measurements. Repeat on target-like hardware and record resource utilization before making capacity claims.

Job-service loads the labeled sample catalog on startup. It exposes authenticated `GET /api/jobs`, `GET /api/jobs/{jobId}`, and `POST /api/jobs/refresh/sample`; refresh is restricted to `ADMIN` and `SERVICE` roles.

Greenhouse and Lever can be configured with comma-separated board/company slugs. Adzuna requires both credentials. Those providers are only fetched by `POST /api/jobs/refresh`, which tries every enabled provider and returns a per-provider `SUCCEEDED` or `FAILED` result. Greenhouse/Lever are treated as full snapshots; Adzuna is not, because the adapter only requests its first page.

## Candidate profile and preferences

Auth-service owns the candidate profile and matching preferences in its own database. These authenticated routes are available through the gateway:

- `GET` / `PUT` `http://localhost:8080/api/candidate/profile` — skills, years of experience, current title, and title history.
- `GET` / `PUT` `http://localhost:8080/api/candidate/preferences` — desired skills/titles, experience level, locations, work modes, employment types, salary range, and excluded companies.

The PUT endpoints replace the complete resource. For example:

```json
{
  "skills": ["Java", "Spring Boot"],
  "yearsOfExperience": 5,
  "currentTitle": "Backend Software Engineer",
  "historyTitles": ["Software Engineer"]
}
```

Preference updates are stored separately and do not overwrite the profile. Recommendation-service accesses these records through service-token-protected internal APIs.

## Recommendation API

Recommendation endpoints require a user JWT. Candidate profile and preferences are loaded server-side; generating recommendations only accepts a result limit:

```json
{
  "limit": 20
}
```

If the candidate has not confirmed a profile yet, the latest successfully parsed resume supplies skills, experience, and titles. A confirmed profile is authoritative, including when a candidate intentionally clears a field. Recommendation-service fetches the first 100 active jobs from job-service and candidate data from auth/resume services using `X-Service-Token`, then invokes the deterministic scoring engine shared with the monolith. The service stores the current recommendation set per user; `GET /api/recommendations` lists it and `GET /api/recommendations/{id}` enforces user ownership.

Recommendation lifecycle routes, also through the gateway:

- `POST /api/feedback` with `{ "jobId": "...", "type": "RELEVANT|NOT_RELEVANT|DISMISS", "comment": "..." }`; `POST /api/feedback/dismiss` accepts `{ "jobId": "...", "comment": "..." }`. Relevance feedback influences future ranking; dismissed jobs are excluded from subsequent generated results.
- `POST /api/saved-jobs` with `{ "jobId": "..." }`, `GET /api/saved-jobs`, and `DELETE /api/saved-jobs/{jobId}`.
- `POST /api/applications` with `{ "jobId": "...", "notes": "..." }`, `GET /api/applications`, and `PATCH /api/applications/{id}` with an optional `status` (`APPLIED`, `INTERVIEW`, `OFFER`, `REJECTED`, or `WITHDRAWN`) and/or `notes`.

Saved-job and application responses preserve the job details at the time of the action. Each route scopes reads and updates to the authenticated user; duplicate saved jobs or applications return a conflict.

## Known gaps and next migration steps

- Replace single-host PostgreSQL, Redis, and in-memory Jaeger storage with managed/high-availability services and backups for a real deployment; inject secrets through a secret manager and terminate TLS at a trusted ingress.
- Run the new k6 profiles against the updated Compose stack and retain measured latency/error-rate evidence; the configured thresholds are not yet measured capacity claims.
- Evaluate Kafka only for asynchronous ingestion/parsing events; current service calls are synchronous REST.
