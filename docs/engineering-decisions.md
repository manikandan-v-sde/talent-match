# Engineering decisions

These decisions describe the current five-service deployment. The intent is to explain why the implementation is shaped this way, what alternatives were considered, and what limitations remain.

## Product and domain

### Explainable deterministic ranking

The ranker is a weighted rules-based scorer, not a learned model. No labeled click, interview, or hiring outcomes are available to train or evaluate a model. Each result includes component scores, matched and missing skills, and notes for neutral or missing inputs. Required and preferred skills use separate weights to avoid counting the same match twice.

### Parse only supported evidence

Resume parsing extracts fields that appear in the document and leaves unknown values empty. This avoids inventing candidate skills or experience. The trade-off is that unusual formats and terminology can produce incomplete profiles; users can edit the profile afterward.

### Labeled sample catalog and public provider APIs

Synthetic jobs make local development and CI deterministic without credentials. Live providers are optional and use their public JSON APIs; the project does not crawl career-site HTML. Only a successful full snapshot can expire missing jobs. Adzuna is one page, so absence from that page does not mean a job has closed.

### Identity-based deduplication

Ingestion first matches a provider's external id, then a normalized application URL, then a fingerprint of company, title, and location when all are present. The description is not part of the fingerprint because boilerplate can be shared by different jobs. Requiring location avoids collapsing distinct roles at the same company.

## Runtime and data

### Five-service deployment

Authentication, resume processing, jobs, recommendations, and API routing run as five Spring Boot services. A shared core module holds domain logic that is safe to reuse, while each service owns its data and runtime configuration. This gives clear ownership boundaries; the cost is more deployment configuration, service-to-service failure modes, and operational work than a single process.

### Database per service

Auth, resume, jobs, and recommendations use separate PostgreSQL databases. Each service owns writes to its database; recommendation-service obtains candidate and job data through internal REST APIs rather than cross-service SQL. This limits data coupling, but synchronous calls add network failure modes and no cross-service transaction is available. Compose hosts these databases on one PostgreSQL instance; separate logical databases do not provide host-level isolation or high availability.

### Synchronous service calls for now

Recommendation-service calls auth-service, resume-service, and job-service synchronously. A message broker would add delivery, retry, and operational complexity without a demonstrated asynchronous ingestion or parsing requirement. If those workloads need independent retries or higher throughput, an event-driven flow can be evaluated with idempotent consumers and an outbox.

### PostgreSQL is authoritative; Redis has bounded roles

PostgreSQL persists users, resume metadata, jobs, recommendations, and lifecycle data. Redis supports gateway rate limiting and access-token revocation. Redis data is not a replacement for durable domain records. Authenticated requests fail closed if revocation storage is unavailable. This favors security over availability for those requests.

### Shared JWT verification and internal service authentication

The service deployment shares a JWT signing secret so each service can validate user tokens and apply its own ownership checks. A separate high-entropy service token protects internal APIs. This avoids sending every public request through an identity lookup, but means secret rotation must be coordinated and internal calls still need network-level protection in a real deployment.

### Path-preserving API gateway

The gateway routes public path prefixes to the owning service without rewriting URLs or taking over downstream authorization. This minimizes client-facing changes and keeps service ownership clear. It also makes gateway route configuration part of the public API contract, so route changes need integration coverage.

### Redis-backed token bucket at the gateway

The service gateway uses Spring Cloud Gateway's Redis rate limiter, with a default replenishment of 20 tokens per second and burst capacity of 40. The key resolver uses the TCP peer address and ignores arbitrary `X-Forwarded-For` values to prevent callers choosing their own bucket. Behind a reverse proxy, clients may share a bucket until a trusted-proxy-aware resolver is configured.

### Separate management plane

Health, readiness, and Prometheus endpoints use private management ports. Application ports are routed through the gateway. This reduces accidental exposure, but a production deployment still needs network policy and authenticated/authorized access to operational tooling.

## Reliability and observability

### Bounded work and explicit failure

External HTTP calls have timeouts and bounded retries. Resume uploads have format, size, extraction, and storage limits. These limits prevent uncontrolled resource growth; callers see or can inspect failures instead of receiving success-shaped fallback data.

### Metrics and traces

Micrometer/Prometheus provides service health and request metrics. OpenTelemetry-compatible OTLP traces go to Jaeger, with production sampling defaulting to 10%. CI temporarily sets sampling to 100% and verifies that all five service targets are up and that a request trace contains both gateway and auth-service spans. This proves wiring and propagation, not long-term telemetry retention.

### CI evidence is a baseline, not a capacity claim

GitHub Actions runs unit/integration tests, a clean Compose lifecycle, telemetry checks, a 100-request rate-limit burst, and a three-minute 20-VU gateway profile. The latest hosted-runner sample-catalog run measured 21.71 ms p95 gateway API duration and 0% failed HTTP requests across 3,582 requests. Hosted runner results vary and do not predict production capacity; target-hardware testing and resource measurements are still required.

### Testcontainers for integration behavior

Service integration tests use PostgreSQL and Redis containers instead of an in-memory substitute. CI runs them with Docker. When Docker is unavailable locally, Docker-dependent tests may be skipped and that is not equivalent to a passing integration run.

## Schema and API evolution

### Flyway migrations with Hibernate validation

Flyway creates and evolves schemas; Hibernate runs with validation rather than auto-update. This makes schema changes reviewable and repeatable and causes entity/schema drift to fail early.

### DTOs and user ownership at service boundaries

HTTP controllers return DTOs rather than persistence entities. Each authenticated service scopes domain queries to the user identity in the validated JWT. Cross-user lookups return not-found responses rather than confirming another user's resource exists.

## Production work still required

The current Docker Compose deployment is a single-host baseline. Before serving real users, replace single-node PostgreSQL and Redis with managed/high-availability deployments and backups, use a secret manager, terminate TLS at a trusted ingress, persist/export telemetry outside the local Jaeger setup, and benchmark on the target environment. These are deployment gaps, not features the CI run has validated.
