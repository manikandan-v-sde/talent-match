# Database design

The service deployment uses PostgreSQL as the system of record. Docker Compose starts one PostgreSQL server and initializes four separate databases; separate databases enforce logical ownership but do not provide separate database hosts or high availability.

| Database | Owner | Data |
| --- | --- | --- |
| `talentmatch_auth` | auth-service | Users, refresh-token state, candidate profiles, skills, and preferences |
| `talentmatch_resume` | resume-service | Resume metadata, parse state, and parsed-resume fields |
| `talentmatch_jobs` | job-service | Companies, job records, normalized skills, source/configuration state |
| `talentmatch_recommendations` | recommendation-service | Recommendation snapshots, feedback, saved jobs, and applications |

Resume file bytes are stored in the mounted resume-storage volume, not in PostgreSQL. Each service applies its own Flyway migrations from `services/<service>/src/main/resources/db/migration`; JPA validates the resulting schema rather than creating or updating it.

## Data ownership and service boundaries

- Each service is the only writer to its database.
- Cross-service reads use authenticated internal HTTP APIs. Recommendation-service asks auth-service/resume-service for candidate data and job-service for active jobs.
- There are no foreign keys across databases and no distributed transaction. Lifecycle operations that span a service boundary must handle HTTP failures and partial progress explicitly.
- Redis stores rate-limit and token-revocation state; it is not the durable source of domain records.

## Constraints and indexes

Each service's migrations define its own uniqueness, check constraints, foreign keys, and indexes. Job deduplication uses provider identity and normalized job fields; candidate lifecycle data is constrained within recommendation-service's database. Review the service migration files when changing a persisted contract:

- `services/auth-service/src/main/resources/db/migration/`
- `services/resume-service/src/main/resources/db/migration/`
- `services/job-service/src/main/resources/db/migration/`
- `services/recommendation-service/src/main/resources/db/migration/`

Schema changes should be additive and deployed with the owning service. Do not query another service's tables to avoid implementing or calling its API.

## Deployment limitation

Local Compose stores all four logical databases on one PostgreSQL instance with local volumes. A production deployment still needs managed/high-availability database infrastructure, backups, restore drills, monitoring, and per-service credentials/network policy. The current CI run validates migrations and service behavior; it does not validate production backup or failover behavior.
