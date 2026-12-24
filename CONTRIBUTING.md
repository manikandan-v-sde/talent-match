# Contributing

TalentMatch is a personal portfolio backend. Small, focused changes are easier to review.

1. Use Java 21 and Maven 3.9.
2. Keep controllers thin. Put ranking, parsing, and deduplication in plain classes that can be tested without Spring.
3. Do not log resume text, tokens, or passwords.
4. Add or update a unit test when you change parsing, deduplication, or ranking.
5. Run `mvn -B -f services/pom.xml test`. Integration tests need Docker because they start PostgreSQL and Redis with Testcontainers. Without Docker those tests are skipped, and the build still reports that skip.
6. Do not add a provider that crawls a site, bypasses a login, or ignores a published API limit.
7. If you change the scoring weights, keep them summing to 1.0 and update `docs/recommendation-engine.md`.
8. Keep documentation aligned with the service deployment. Update the relevant API, architecture, security, performance, and interview notes when behavior or evidence changes. Do not report hosted CI measurements as production capacity claims.
