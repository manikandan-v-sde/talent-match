# Performance

## What was measured

One local unit test, `PerformanceBenchmarkTest`, ran on the development machine after `mvn -B test` with Java 21.0.13 and Maven 3.9.9. The process was a single test thread. The data was synthetic. This was not a warmed benchmark harness and not a load test.

From the second successful run, written to `target/benchmark-results.txt`:

| Measurement | Result |
| --- | --- |
| Resume text parses | 200 |
| Mean time per parse | 0.340 ms |
| Jobs passed to the ranker | 1000 |
| Time for one rank call, returning 50 rows | 184.916 ms |

The parse mean includes the first calls, so it is not a steady-state number. The rank time is a single call over 1000 small in-memory jobs, not a database query.

An earlier run in the same session reported 0.197 ms mean parse time and 187.666 ms for the same 1000-job rank. The two runs are the same test, not two environments.

## What was not measured

API latency, PostgreSQL query time, Redis hit time, and throughput were not measured. `ApplicationFlowTest` did start PostgreSQL 16, Redis 7, and the API together and passed. That run checks behavior. It does not record those timings, and they are not estimated here.

Micrometer timers named `talentmatch.resume.parse`, `talentmatch.ingestion`, and `talentmatch.recommendation.calculate` record live durations once the application is running. Read them from `/actuator/prometheus` instead of copying the unit-test table into a dashboard.

## How the design stays bounded

- Recommendation results are capped, default 50.
- External board reads are capped at 100 jobs per refresh.
- HTTP clients time out.
- The async pool has 2 core threads, 4 max threads, and a queue of 50. A full queue runs the task on the caller instead of growing without limit.
- Resume files are rejected above 5 MB, 20 PDF pages, or 4000 DOCX paragraphs.
- Cache keys include versions, so a stale recommendation is a miss rather than a scan of Redis.

## Complexity

Ranking is `O(J * (S + T))` time and `O(J)` extra space before the limit, as described in the recommendation document. Deduplication lookups are point queries on external id, normalized URL, and content hash, each backed by an index or a unique key.
