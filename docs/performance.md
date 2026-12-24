# Performance

## Hosted Compose load profile

The latest [CI end-to-end run](https://github.com/manikandanvijayakumarofficial-swe/talent-match/actions/runs/51457861997) ran the service deployment with the sample catalog for three minutes at 20 virtual users.

| Measurement | Result |
| --- | ---: |
| Gateway API duration, p95 | 21.71 ms |
| HTTP requests | 3,582 |
| Failed HTTP requests | 0 (0%) |
| Endpoint checks | 3,580 / 3,580 passed |
| Observability checks | 5 Prometheus targets up; shared gateway/auth trace found |
| Rate-limit burst check | Accepted traffic and HTTP `429` both observed |

This is one measurement on a GitHub-hosted CI runner. It uses the sample catalog and is not a production capacity claim or a target-hardware benchmark. The sanitized summaries are downloadable from the CI run for 30 days.

## Local isolated Compose proof (2026-12-24)

The service-only stack was started in a clean Compose project with all five services healthy. The gateway lifecycle passed, Prometheus reported all five services up, Jaeger found a shared gateway/auth trace, and the 100-request rate-limit burst observed both accepted requests and HTTP `429`.

| Measurement | Result |
| --- | ---: |
| Gateway API duration, p95 | 77.02 ms |
| HTTP request duration, p95 | 79.48 ms |
| Load profile | 20 virtual users for 3 minutes |
| HTTP requests | 3,454 |
| Failed HTTP requests | 0 (0%) |
| Endpoint checks | 3,452 / 3,452 passed |

The service reactor also passed all 46 tests with 0 failures and 0 skips. This isolated local run used the sample catalog on a 2-GB Docker host; the existing Compose stack was paused during validation to avoid resource contention. It is reproducible local evidence, not a hosted-CI run or a production capacity claim.

## What this profile does not measure

It does not establish a production SLO or capacity limit. PostgreSQL query time, Redis latency under production load, multi-instance behavior, resource utilization, and target deployment networking were not isolated as benchmarks. The CI stack validates end-to-end behavior and provides a repeatable comparison point, not a hardware-independent performance guarantee.

## Bounded work and current scaling boundary

- The service gateway rate limiter uses a shared Redis token bucket, configured by default for 20 requests per second and burst capacity 40.
- External HTTP clients have timeouts and bounded retries.
- Resume parsing enforces file, page/paragraph, and extraction limits.
- Recommendation-service currently fetches up to 100 active jobs synchronously from job-service before scoring.
- CI tests 20 virtual users for three minutes; this is a starter profile rather than a maximum-capacity test.

Ranking is `O(J * (S + T))` time and `O(J)` extra space before the result limit, as described in [recommendation-engine.md](recommendation-engine.md). If catalog growth makes the current fetch-and-score path costly, measure it first and design pagination/filtering in job-service before raising the fetch boundary.

## Next benchmark

Repeat the same profile on target-like hardware and record the CPU/memory allocation, database and Redis topology, database pool settings, network path, and Compose/service versions. Include warm-up, duration, request mix, error thresholds, and raw sanitized summaries so results can be compared honestly.
