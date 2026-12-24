# Changelog

## Unreleased

- Documented the five-service deployment, service ownership, API routing, data boundaries, security controls, and engineering trade-offs.
- Verified Prometheus scraping, gateway-to-auth trace propagation, Redis-backed rate limiting, and a 20-VU hosted-CI load profile. The run measured 21.71 ms p95 gateway API duration and 0% failed HTTP requests across 3,582 requests; see [performance.md](docs/performance.md) and [microservices.md](docs/microservices.md).
- Expanded interview preparation and resume material with accurate scope, evidence, and production-readiness caveats.

## 1.0.0

Initial backend for resume upload, deterministic parsing, job ingestion from a labeled sample set and optional public APIs, explainable ranking, saved jobs, applications, and recommendation feedback.
