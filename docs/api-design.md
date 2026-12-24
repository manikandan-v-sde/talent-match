# API design

The public API enters through `api-gateway` at port 8080. The gateway preserves request paths and forwards the `Authorization` header to the owning service. Each service validates JWTs and enforces ownership itself; being routed by the gateway is not authorization.

## Public route ownership

| Method | Path | Owner | Purpose |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Auth | Register and issue tokens |
| POST | `/api/auth/login` | Auth | Authenticate and issue tokens |
| POST | `/api/auth/refresh` | Auth | Rotate refresh token |
| POST | `/api/auth/logout` | Auth | Revoke refresh/access tokens |
| GET, PUT | `/api/users/me` | Auth | Read/update current user |
| GET, PUT | `/api/candidate/profile` | Auth | Read/replace candidate profile |
| GET, PUT | `/api/candidate/preferences` | Auth | Read/replace matching preferences |
| POST | `/api/resumes` | Resume | Upload PDF or DOCX |
| GET | `/api/resumes/current` | Resume | Current resume status |
| GET | `/api/resumes/current/parsed` | Resume | Parsed fields |
| GET | `/api/resumes/{id}` | Resume | Owned resume status |
| POST | `/api/resumes/{id}/retry` | Resume | Retry a failed parse |
| DELETE | `/api/resumes/current` | Resume | Delete current resume |
| GET | `/api/jobs` | Job | Search active jobs |
| GET | `/api/jobs/{jobId}` | Job | Read job details |
| POST | `/api/jobs/refresh/sample` | Job | Refresh sample catalog; privileged role required |
| POST | `/api/recommendations` | Recommendation | Generate and persist recommendations |
| GET | `/api/recommendations` | Recommendation | List current user's recommendations |
| GET | `/api/recommendations/{id}` | Recommendation | Read one owned recommendation |
| POST | `/api/feedback` | Recommendation | Record relevance feedback |
| POST | `/api/feedback/dismiss` | Recommendation | Dismiss a job |
| POST, GET | `/api/saved-jobs` | Recommendation | Save/list jobs |
| DELETE | `/api/saved-jobs/{jobId}` | Recommendation | Remove a saved job |
| POST, GET | `/api/applications` | Recommendation | Create/list application tracking |
| PATCH | `/api/applications/{id}` | Recommendation | Update an owned application's status/notes |

Exact payloads and validation are defined by the service controllers and DTOs. For recommendation requests, the client supplies a result limit; candidate data is loaded server-side. Do not send a candidate profile as trusted ranking input.

## Error and identity behavior

Validation errors return HTTP 400. Duplicate resources return HTTP 409 where applicable. A resource not found or owned by another user returns 404, avoiding disclosure of another user's data. Authentication failures return 401; authorization failures return 403.

All candidate-owned reads and writes are scoped to the user identity in the validated JWT. Internal service calls use a separate `X-Service-Token`; internal endpoints are not part of the public gateway contract.

## Gateway behavior

The gateway routes `/api/auth/**`, `/api/users/**`, and `/api/candidate/**` to auth-service; `/api/resumes/**` to resume-service; `/api/jobs/**` to job-service; and recommendation, feedback, saved-job, and application paths to recommendation-service.

Spring Cloud Gateway applies a Redis-backed token bucket to routed requests. Defaults are 20 tokens per second and burst capacity 40. Rejected requests receive HTTP 429. The client-IP resolver uses the TCP peer address and ignores untrusted `X-Forwarded-For` values.

Health/readiness and Prometheus endpoints are exposed on each service's private management port, not through these public API routes. For ports and request examples, see [microservices.md](microservices.md).
