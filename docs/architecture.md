# Architecture

TalentMatch is a modular monolith. One Spring Boot process owns HTTP, persistence, parsing, ingestion, and ranking. There is no separate message broker. Resume parsing and provider refresh can run on a four-thread pool. Startup sample ingestion runs on the main thread so the catalog exists before the application accepts traffic.

```mermaid
flowchart TB
    subgraph edge [Edge]
        Filter[Rate limit and JWT filter]
        Controllers[REST controllers]
    end
    subgraph domain [Domain]
        Resume[DocumentTextExtractor and ResumeParser]
        Ingest[JobIngestionService]
        Engine[RecommendationEngine]
    end
    subgraph data [Data]
        Postgres[(PostgreSQL)]
        Redis[(Redis)]
        Files[Resume directory]
    end
    Filter --> Controllers
    Controllers --> Resume
    Controllers --> Engine
    Controllers --> Ingest
    Resume --> Files
    Resume --> Postgres
    Ingest --> Postgres
    Engine --> Postgres
    Controllers --> Redis
```

## Boundaries

- `JobSourceProvider` is the only outbound job API. Sample, Greenhouse, Lever, and Adzuna implement it.
- `RecommendationEngine` takes plain `CandidateView` and `JobView` records. Persistence mapping stays in `RecommendationService`.
- `ResumeParser` accepts a string. File type checks stay in `DocumentTextExtractor`.
- `JobFingerprint` decides whether a posting is new, the same external id, the same URL, or the same company-title-location fingerprint.
- Controllers do not assemble SQL. Repositories use entity graphs or batch fetching for job skills and company names. `open-in-view` is false, so DTOs are built inside a transaction.

## Versions used for cache keys

A recommendation cache entry includes the profile version, preference version, catalog version, feedback count, and the weight values. Editing a profile bumps its version. Ingestion bumps the catalog version. Old entries expire by TTL instead of being scanned.

## Operations

Actuator exposes health, info, metrics, and Prometheus. A Micrometer timer wraps resume parsing, ingestion, and recommendation calculation. Those timers are empty until the corresponding code runs.
