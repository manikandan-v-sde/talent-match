# Engineering decisions

**Modular monolith.** The providers, parser, and ranker are separate types, but they ship in one process. A broker would add operations without a proven throughput problem.

**Rules before models.** The ranker publishes its weights and the parser leaves blanks empty. A learned ranker would need labels this project does not have.

**Required and preferred skills are different weights.** A single "technical skills" weight plus a required-coverage weight would score the same skill twice. The config rejects weights that do not sum to 1.

**Neutral instead of zero for missing data.** A job with no published salary should not lose to an otherwise equal job that happens to publish one. The explanation records that choice.

**Sample data is on by default.** The app has to demonstrate ingestion, deduplication, and ranking without third-party credentials. The rows are marked `[SAMPLE DATA]` and use `example.com` URLs.

**Public APIs only.** Greenhouse, Lever, and Adzuna are called only when configured. Adzuna is not treated as a complete catalog, so a one-page search does not expire every older Adzuna row.

**Fingerprint dedupe requires company, title, and location.** A blank location must not collapse unrelated postings that share a title.

**Redis is a cache, not the source of truth.** Recommendations are stored in PostgreSQL. The cache key includes profile, preference, catalog, and feedback versions. A lost Redis node can be rebuilt from the database. The access-token denylist is the exception: logout depends on Redis until the access token expires.

**In-process rate limiting.** One instance is the deployment this repository describes. Sharing counters would require a Redis algorithm that this version does not implement.

**UUID files and a directory root.** The upload name is not used as a path.

**Flyway plus validate.** Tests and production create the schema the same way. Hibernate does not invent columns.

**Testcontainers for the full flow, and a skip when Docker is absent.** The integration test is real when a daemon exists. The unit tests still run the parser, ranker, and deduper without it. The build reports the skip instead of substituting an in-memory database and calling that the same test.

**No frontend.** The contract is HTTP and OpenAPI.
