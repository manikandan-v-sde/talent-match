# Job ingestion

Job-service owns the catalog. The startup sample provider is enabled by default, while the external providers are opt-in.

`JobSourceProvider` has four implementations.

| Code | When it runs | Snapshot |
| --- | --- | --- |
| `SAMPLE` | Enabled by default. Reads `sample-jobs.json` | Full. Missing ids are expired |
| `GREENHOUSE` | `GREENHOUSE_BOARDS` is a comma-separated list of public board tokens | Full, capped at 100 jobs |
| `LEVER` | `LEVER_COMPANIES` is a comma-separated list of public company sites | Full, capped at 100 jobs |
| `ADZUNA` | Both `ADZUNA_APP_ID` and `ADZUNA_APP_KEY` are set | One search page. Missing ids are not expired |

Greenhouse uses `https://boards-api.greenhouse.io/v1/boards/{board}/jobs?content=true`. Lever uses `https://api.lever.co/v0/postings/{company}?mode=json`. Adzuna uses its documented search endpoint. The client sets a 3 second connect timeout, a 5 second read timeout, and the user agent `TalentMatch/1.0`. Calls retry up to three times with exponential backoff starting at 200 ms. Failures are stored on `job_sources.last_error` and on the ingestion run. They are not hidden.

The client does not fetch HTML pages, solve challenges, or reuse session cookies.

## Normalization

Company suffixes such as `Inc` and `LLC` are removed before the company key is stored. Titles and locations are lowercased and stripped of punctuation. URLs drop the query string and a trailing slash. Skills named in provider payloads are passed through `SkillDictionary`. Description text is split on phrases such as "nice to have" so later skills are preferred rather than required. HTML from Greenhouse is reduced to plain text before that split.

## Deduplication

1. The same source and external id updates the existing row.
2. Otherwise the same normalized URL is a duplicate. The existing row's `last_seen_at` is touched and no second row is inserted.
3. Otherwise, when company, title, and location are all present, the same SHA-256 fingerprint is a duplicate.
4. A different company, title, or location is a different job even when the description looks similar.

The sample file contains a second Northwind backend row with the same application URL as the first. Ingestion counts it as a duplicate.

## Scheduling

`INGESTION_SCHEDULED` defaults to false. The cron default is every six hours and does nothing until the flag is true. `POST /api/admin/ingestion/refresh` runs the enabled providers and requires role `ADMIN`. Provider status is `GET /api/admin/ingestion/providers`.

A successful run bumps `catalog_state.version`, which invalidates recommendation cache keys.
