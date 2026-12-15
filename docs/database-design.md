# Database design

PostgreSQL is the system of record. Flyway applies `V1__init.sql` and `V2__preferred_skills.sql`. Hibernate `ddl-auto` is `validate`.

```mermaid
erDiagram
    USERS ||--o| CANDIDATE_PROFILES : owns
    USERS ||--o{ REFRESH_TOKENS : has
    CANDIDATE_PROFILES ||--o{ RESUMES : uploads
    CANDIDATE_PROFILES ||--o{ CANDIDATE_SKILLS : lists
    SKILLS ||--o{ CANDIDATE_SKILLS : classifies
    CANDIDATE_PROFILES ||--o{ CANDIDATE_EXPERIENCES : worked
    CANDIDATE_PROFILES ||--o| JOB_PREFERENCES : prefers
    JOB_PREFERENCES ||--o{ PREFERRED_LOCATIONS : located
    JOB_PREFERENCES ||--o{ PREFERRED_JOB_TITLES : targets
    JOB_PREFERENCES ||--o{ PREFERRED_SKILLS : wants
    JOB_PREFERENCES ||--o{ EXCLUDED_COMPANIES : blocks
    COMPANIES ||--o{ JOBS : posts
    JOB_SOURCES ||--o{ JOBS : supplies
    JOBS ||--o{ JOB_SKILLS : requires
    SKILLS ||--o{ JOB_SKILLS : names
    CANDIDATE_PROFILES ||--o{ RECOMMENDATIONS : receives
    JOBS ||--o{ RECOMMENDATIONS : matched
    CANDIDATE_PROFILES ||--o{ SAVED_JOBS : saves
    CANDIDATE_PROFILES ||--o{ JOB_APPLICATIONS : tracks
    CANDIDATE_PROFILES ||--o{ RECOMMENDATION_FEEDBACK : rates
```

## Constraints that matter

- One profile and one preference row per user.
- One skill row per normalized name. A candidate cannot store the same skill twice.
- One job per `(source_code, external_id)`.
- One recommendation, saved job, and application per candidate and job.
- Salary minimum cannot exceed salary maximum.
- Resume, job, application, and feedback statuses are check constraints, not free text.

## Indexes

- Refresh tokens by user.
- Resumes by candidate and created time.
- Jobs by status and posted time, by normalized URL, by content hash, and by normalized title plus location.
- Recommendations by candidate and score.
- Applications by candidate and applied time.
- Ingestion runs by source and start time.

## Fetching

`hibernate.default_batch_fetch_size` is 25. Job skill collections also use `@BatchSize`. Recommendation and saved-job reads entity-graph the job and company. Profile reads that need several child lists do not join-fetch more than one list in the same query, which avoids a multiple-bag fetch.

## Transactions

Registration writes the user, profile, and preferences together. Ingestion commits each posting in its own transaction so one bad row does not roll back the board. Recommendation generation deletes the candidate's previous rows and inserts the new ranking in one transaction. Feedback does not keep a foreign key to a recommendation row that is about to be deleted.
