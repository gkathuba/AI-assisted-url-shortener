# AI-Assisted URL Shortener

Reviewable Java 21 / Spring Boot 3.5.16 prototype with JPA, Flyway, H2/PostgreSQL validation, Bean Validation, Actuator, idempotent creation, redirects, analytics, expiry, soft deletion, rate limiting, and consistent errors.

Repository: https://github.com/gkathuba/AI-assisted-url-shortener

## Prerequisites

- JDK 21+
- Maven 3.9+, or Docker

## Build and run

```bash
mvn clean verify
mvn spring-boot:run
```

The first command compiles all production and test sources, runs the integration suite, and packages `target/url-shortener-1.0.0.jar`.

The `verify` lifecycle configures Checkstyle, SpotBugs, JaCoCo line/branch coverage, a concurrent rate-limiter smoke test, and OWASP Dependency-Check. The retained verification used `-Ddependency-check.skip=true`: tests, Checkstyle, SpotBugs, and JaCoCo passed, but the vulnerability gate did not produce a completed result. Dependency-Check is configured but incomplete, and must not be described as passed. Run it with an NVD API key or internal NVD mirror before treating it as release evidence.

```bash
curl -sS -X POST http://localhost:8080/api/v1/links -H 'Content-Type: application/json' -H 'Idempotency-Key: demo-1' -d '{"url":"https://example.com/long/path","customAlias":"demo_link"}'
curl -i http://localhost:8080/demo_link
curl -sS http://localhost:8080/api/v1/links/demo_link/analytics
```

Configuration: `BASE_URL`, `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `ADMIN_API_KEY`, `RATE_LIMIT_PER_MINUTE`, `PORT`. Health probes: `/actuator/health/liveness` and `/actuator/health/readiness`. The default H2 database is created under `data/`.

Flyway applies versioned migrations from `src/main/resources/db/migration`; Hibernate validates rather than mutates both production and integration-test schemas.

Deletion is disabled unless `ADMIN_API_KEY` is set. For a local deletion smoke test, start with `ADMIN_API_KEY=local-demo mvn spring-boot:run` and send the same value in `X-API-Key`.

## Docker

```bash
docker build -t url-shortener .
docker run --rm -p 8080:8080 -e ADMIN_API_KEY=local-demo url-shortener
```

Review [architecture](docs/ARCHITECTURE.md), [engineering change log](docs/ENGINEERING_CHANGELOG.md), [AI-assisted execution](docs/ENGINEERING_EXECUTION.md), [AI usage evidence](AI_USAGE_EVIDENCE.md), [requirement traceability](evidence/REQUIREMENT_TRACEABILITY.md), [retained AI sessions](evidence/AI_SESSION_LOG.md), [quality and risks](docs/QUALITY_AND_RISKS.md), [engineering sign-off](docs/ENGINEERING_SIGNOFF.md), and the [OpenAPI contract](openapi.yaml).

The most recent release verification is recorded in [verification](docs/VERIFICATION.md).

## Additional verification

CI runs the migration/lifecycle test against PostgreSQL 17. After packaging, `scripts/load-test.sh` runs a bounded redirect-path load test and `scripts/backup-restore-test.sh` verifies a stopped H2 cold backup in a clean restore location. The retained review image also passed a local Trivy scan with zero high or critical findings. See `evidence/validation/` for scope and results.
