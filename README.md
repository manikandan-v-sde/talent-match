# TalentMatch

TalentMatch is a small job-discovery API I built to practice the unglamorous parts of the problem. Someone uploads a resume. The service reads only what is actually on the page, asks them to fix anything it got wrong, and then ranks jobs with a score you can argue with. Each result says which skills matched, which required skills are missing, and how the points were added up.

The jobs you see on a fresh install are fake on purpose. Every sample description starts with `[SAMPLE DATA]`. Greenhouse, Lever, and Adzuna stay switched off until you add their settings. This project does not crawl the web, and it does not pretend to.

## What I was trying to get right

A resume and a job posting rarely use the same words for the same thing. If the parser invents a skill that was not written down, the ranking is a story. If two imports of the same posting become two jobs, the list is noisy. If the score is a single number with no breakdown, nobody can tell whether the match is real. TalentMatch is my attempt to handle those three cases in one backend, with tests around the parts that are easy to get subtly wrong.

## Features

- Registration, login, rotating refresh tokens, and short-lived JWT access tokens
- Role-based access. Admin routes are separate from a candidate's own data
- PDF and DOCX upload with size, MIME, and magic-byte checks
- Deterministic parsing of contact details, skills, experience, education, certifications, and projects
- Editable profile, skills, experience, and preferences, including multiple locations and titles
- Sample catalog plus optional Greenhouse, Lever, and Adzuna providers
- Normalization, deduplication, and expiration of jobs that disappear from a full board snapshot
- Weighted, deterministic ranking from 0 to 100 with a written explanation
- Save, dismiss, apply, and send relevant or not-relevant feedback
- Redis cache for job details, skill and title normalization, and recommendation pages
- PostgreSQL, Flyway, Actuator, Prometheus metrics, and OpenAPI

## Technology

Java 21, Spring Boot 3.5, Maven, Spring Web, Spring Security, Spring Data JPA, Hibernate, PostgreSQL, Flyway, Redis, JJWT, Apache Tika, PDFBox, Apache POI, springdoc OpenAPI, Micrometer, JUnit 5, Mockito, Testcontainers, Docker Compose, GitHub Actions.

## Architecture

```mermaid
flowchart LR
    Client[API client] --> Api[REST controllers]
    Api --> Auth[JWT and ownership checks]
    Api --> Resume[Resume parser]
    Api --> Rank[Recommendation engine]
    Resume --> Db[(PostgreSQL)]
    Rank --> Db
    Ingest[Ingestion] --> Providers[Sample, Greenhouse, Lever, Adzuna]
    Ingest --> Db
    Api --> Cache[(Redis)]
    Rank --> Cache
```

Packages under `com.talentmatch` separate authentication, candidates, resumes, preferences, jobs, providers, ingestion, ranking, feedback, saved jobs, and applications. Controllers return DTOs. The ranker and parser do not need a database.

## Workflow

1. `POST /api/auth/register` creates a user, an empty profile, and default preferences.
2. `POST /api/resumes` stores the file outside the request path and parses it. Async parsing is on by default. Tests turn it off so the response already has a terminal status.
3. The candidate edits `PUT /api/candidate` and `PUT /api/preferences`.
4. On startup the sample provider loads `sample-jobs.json` if enabled. Each row is labeled `[SAMPLE DATA]`.
5. `POST /api/recommendations` scores active jobs and stores the breakdown.
6. The candidate can save a job, mark it applied, dismiss it, or send feedback. Dismissals hide that job. Relevant and not-relevant feedback adjusts later scores for the same title family by a fixed, documented amount.

## Database

Flyway migrations live in `src/main/resources/db/migration`. `V1__init.sql` creates users, profiles, resumes, jobs, recommendations, and tracking tables. `V2__preferred_skills.sql` adds preferred skills. Hibernate validates the schema and does not create tables. The diagram and indexes are in [docs/database-design.md](docs/database-design.md).

## Recommendation algorithm

The score is a weighted sum, then a small feedback adjustment, clamped to 0–100. Required skills and preferred skills are separate so one skill is not counted twice. Missing inputs score as neutral `0.5` and the explanation says which input was missing. Weights are in `application.yml` and must sum to 1.0:

| Component | Weight |
| --- | ---: |
| Required skill coverage | 0.25 |
| Preferred skill coverage | 0.15 |
| Title relevance | 0.20 |
| Experience | 0.15 |
| Location and work mode | 0.15 |
| Employment type and salary | 0.10 |

Details, tie-breaking, and complexity are in [docs/recommendation-engine.md](docs/recommendation-engine.md). This is not a machine-learning model.

## API examples

Register:

```http
POST /api/auth/register
Content-Type: application/json

{"email":"alex@example.com","password":"password123","fullName":"Alex Rivera"}
```

The response contains `accessToken` and `refreshToken`. Send `Authorization: Bearer <accessToken>` on later calls.

Upload:

```http
POST /api/resumes
Authorization: Bearer <accessToken>
Content-Type: multipart/form-data

file=@resume.pdf
```

Recommend:

```http
POST /api/recommendations
Authorization: Bearer <accessToken>
```

Each item has `score`, `breakdown`, `explanation`, matched skills, missing required skills, and the job's `applicationUrl`.

Swagger UI is at `http://localhost:8080/swagger-ui.html` after the app starts. The raw spec is `/v3/api-docs`.

## Setup

Requirements: Java 21, Maven 3.9, PostgreSQL 16, and Redis 7. Copy `.env.example` to `.env` and set `JWT_SECRET` to at least 32 bytes before any shared environment.

```bash
mvn -B spring-boot:run
```

The app expects `jdbc:postgresql://localhost:5432/talentmatch` with user and password `talentmatch`, and Redis on `localhost:6379`. Flyway runs on startup. The sample catalog loads automatically.

Health: `GET /actuator/health`. Metrics: `GET /actuator/prometheus` with a valid access token. Health is public. Other actuator endpoints require authentication.

## Docker

Docker Compose starts PostgreSQL, Redis, and the API.

Copy `.env.example` to `.env` and replace `JWT_SECRET` before the first start. Compose refuses to boot the API without that variable. The database password in the Compose file is the local demo password `talentmatch`, the same one documented above. It is not a credential from a real environment.

```bash
docker compose up --build
```

The API listens on port 8080. Greenhouse, Lever, and Adzuna stay off unless you set their variables.

`docker compose up --build` was run locally. PostgreSQL and Redis became healthy, the API container started, and `GET /actuator/health` returned status `UP`.

## Testing

```bash
mvn -B test
```

Unit tests cover parsing, invalid files, title synonyms, deduplication, ranking, missing skills, experience and location behavior, expired jobs, retries, and the in-memory rate limit. `ApplicationFlowTest` starts PostgreSQL 16 and Redis 7 with Testcontainers and walks registration, upload, preferences, recommendations, saves, applications, feedback, and cross-user access.

`ApplicationFlowTest` was run with Docker and passed: 1 test, 0 failures, about 53 seconds, including image startup. An earlier `mvn -B test` without the Docker daemon reported 12 passed, 0 failed, and that same test skipped.

## Performance

The only timings recorded so far are in-process and synthetic. See [docs/performance.md](docs/performance.md). The Docker-backed flow test checks behavior, not latency. API, database, Redis, and throughput numbers were not collected.

## Limitations

- The sample catalog is fictional. External boards are searched only when configured, and only through their public JSON APIs.
- Adzuna returns one search page. Jobs missing from that page are not marked expired. Greenhouse, Lever, and the sample set are treated as full snapshots.
- Parsing is rule-based. It misses unusual layouts and never fills a blank field with a guess.
- Re-uploading a resume replaces extracted experience, education, projects, and certifications. Manually added skills are kept.
- Logout revokes the refresh token and denylists the access token until it expires. A stolen access token is unusable after logout only while Redis is up.
- Rate limits are per process, keyed by the direct client address. They are not shared across instances.
- Ranking loads active jobs into memory. That is appropriate for the sample catalog, not for a multi-million-row index.

## Further reading

- [Architecture](docs/architecture.md)
- [Microservices migration status](docs/microservices.md)
- [Database design](docs/database-design.md)
- [Recommendation engine](docs/recommendation-engine.md)
- [Resume processing](docs/resume-processing.md)
- [Job ingestion](docs/job-ingestion.md)
- [API design](docs/api-design.md)
- [Security](docs/security.md)
- [Performance](docs/performance.md)
- [Engineering decisions](docs/engineering-decisions.md)
- [Interview preparation](docs/interview-preparation.md)
- [GitHub and resume text](docs/github-and-resume.md)
