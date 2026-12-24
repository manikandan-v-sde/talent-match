# Security

Passwords are hashed with BCrypt strength 12 and never returned. Access tokens are HS256 JWTs lasting 15 minutes. The HMAC secret must be at least 32 bytes. Refresh tokens are 32 random bytes. Only their SHA-256 hash is stored. Refresh rotates the token. Logout revokes that refresh row and writes the access token id to Redis until the access token would have expired.

The security filter is stateless. CSRF protection is off because browsers are not the client and cookies are not used. Public routes are registration, login, refresh, logout, health, and the OpenAPI pages. Everything else needs a valid access token. `/api/admin/**` also needs role `ADMIN`.

Every candidate query starts from the user id inside the token. A resume, recommendation, save, or application id from another account is a 404.

Uploads are limited to 5 MB by the servlet container and again by the service. The storage path is a UUID under a configured root. Path normalization rejects traversal. PDF and DOCX parsers cap pages, paragraphs, and zip inflation. Encrypted PDFs are rejected.

SQL is JPQL or Spring Data method names against bound parameters. Native SQL is limited to Flyway migrations.

Spring Cloud Gateway uses a Redis-backed token bucket, defaulting to 20 tokens per second with burst capacity 40. Its key is the direct peer IP, not a caller-supplied forwarding header. Behind a reverse proxy, all users may share a bucket until a trusted-proxy-aware resolver is configured.

Error bodies do not include stack traces or the rejected field values beyond validation messages. Unexpected exceptions are logged server-side and returned as "Unexpected server error". Resume text is not logged.

Secrets belong in the environment. `.env.example` lists the names and uses placeholders only. `application.yml` does not ship a JWT signing key. The process refuses to start until `JWT_SECRET` is at least 32 bytes.

The service deployment also requires a separate high-entropy `SERVICE_TOKEN` for internal service APIs. All services currently validate user JWTs using the same configured signing secret. Rotate these values through a secret manager in production; do not copy CI's generated ephemeral values into local or deployment configuration.

The Compose stack keeps service, database, and management ports private by default and publishes the gateway. This is network exposure reduction, not a substitute for TLS termination at a trusted ingress, network policy, managed credentials, or monitoring access controls. See [microservices.md](microservices.md) for the current deployment gaps.

## What the public repository is allowed to contain

The tree that gets published should have no `.env`, no private keys, and no live API credentials. `.gitignore` keeps `.env`, `target/`, `*.pem`, `*.key`, and `credentials.json` out of git. `.env.example` is the template, and the `JWT_SECRET` line in it is a placeholder you are meant to replace.

A few strings in the repo look like passwords and are still safe to publish:

- `talentmatch` is the local PostgreSQL user and password in Docker Compose and in the setup notes. It only exists for the database this project starts on your machine.
- `password123` appears in the README and in tests as an example account. It is not an account on a real service.
- CI and test JWTs are ephemeral/non-production values. Production secrets must be injected through the environment and must not be committed.

Adzuna, Greenhouse, and Lever credentials are empty unless you set them yourself. Do not commit a filled-in `.env`.

An optional admin user is created when `TALENTMATCH_ADMIN_EMAIL` and `TALENTMATCH_ADMIN_PASSWORD` are both set and the password is at least 8 characters. The password is not logged.
