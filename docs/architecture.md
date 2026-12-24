# Architecture

TalentMatch is deployed as five Spring Boot services behind an API gateway. Domain code that is safe to share across process boundaries—resume parsing, text normalization, job fingerprints, security utilities, and recommendation scoring—lives in `talentmatch-core`.

```mermaid
flowchart TB
    Client[API client] --> Gateway[API Gateway]
    Gateway --> Auth[Auth service]
    Gateway --> Resume[Resume service]
    Gateway --> Jobs[Job service]
    Gateway --> Recs[Recommendation service]
    Recs --> Auth
    Recs --> Resume
    Recs --> Jobs
    Auth --> AuthDB[(talentmatch_auth)]
    Resume --> ResumeDB[(talentmatch_resume)]
    Jobs --> JobsDB[(talentmatch_jobs)]
    Recs --> RecsDB[(talentmatch_recommendations)]
    Gateway --> Redis[(Redis rate limit)]
    Auth --> Redis
    Prometheus[Prometheus] --> Gateway
    Prometheus --> Auth
    Prometheus --> Resume
    Prometheus --> Jobs
    Prometheus --> Recs
    Gateway -. OTLP .-> Jaeger[Jaeger]
    Auth -. OTLP .-> Jaeger
    Resume -. OTLP .-> Jaeger
    Jobs -. OTLP .-> Jaeger
    Recs -. OTLP .-> Jaeger
```

Compose runs one PostgreSQL server with four separate databases, Redis, all five services, Prometheus, Grafana, and Jaeger. Separate service databases establish ownership boundaries; they are not separate Postgres clusters in the local Compose profile.

## Service responsibilities

- **API gateway:** preserves public paths, forwards requests and Authorization headers to the owning service, and applies the Redis-backed per-peer-IP token bucket.
- **Auth service:** registration, login, refresh/logout, user identity, candidate profiles, and preferences.
- **Resume service:** upload validation/storage, extraction/parsing, processing state, and internal parsed-candidate lookup.
- **Job service:** sample and optional external-provider ingestion, normalization, deduplication, and active job search.
- **Recommendation service:** loads candidate/job data over internal REST, calls the shared scorer, and owns recommendations, feedback, saved jobs, and application tracking.
- **TalentMatch core:** shared parsing, normalization, title/skill dictionaries, security types, and deterministic recommendation engine.

## Boundaries and request flow

The gateway maps path prefixes to services and does not replace downstream authentication or resource ownership checks. Each service validates signed user JWTs. Internal service APIs require `X-Service-Token`.

Recommendation generation is synchronous: recommendation-service calls auth-service and resume-service for candidate data and job-service for up to 100 active jobs, then computes and persists the ranking. There is no message broker or cross-service transaction. Failures of a dependency can prevent the request from completing; the current design favors a straightforward request/response flow over asynchronous infrastructure.

Services use their own Flyway migrations and JPA repositories. No service reads another service's tables. PostgreSQL is the source of truth for domain records; Redis supports rate-limit state and token revocation. Local Compose uses persistent volumes, but does not provide replication or managed backups.

## Security and operations

The gateway rate limiter defaults to 20 tokens per second with burst capacity 40. Its key resolver uses the TCP peer IP and ignores arbitrary `X-Forwarded-For`. Behind a reverse proxy, clients can share a bucket until a trusted-proxy-aware resolver is configured.

Health/readiness and Prometheus endpoints use private management ports. Prometheus scrapes all five services. Micrometer produces metrics; services export OpenTelemetry-compatible traces over OTLP to Jaeger. Trace sampling defaults to 10%; CI uses 100% for deterministic end-to-end trace verification.

The service Compose topology is a single-host baseline, not a high-availability deployment. Production still requires managed/high-availability databases and Redis, a secret manager, backups, TLS termination at a trusted ingress, network controls, persistent external telemetry storage, and target-environment performance validation. See [microservices.md](microservices.md) and [engineering-decisions.md](engineering-decisions.md).
