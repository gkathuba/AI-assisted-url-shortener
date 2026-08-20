# Release verification

Verified on 2026-08-18 using the repository source and the Java 21 container image.

## Automated gate

`mvn clean verify` completed successfully:

- 12 production source files compiled.
- 4 integration scenarios passed.
- 2 focused rate-limiter unit tests passed.
- 0 failures, errors, or skipped tests.
- The executable Spring Boot JAR was packaged successfully.

## Container gate

`docker build -t url-shortener:submission-check .` completed successfully. The build executes `mvn verify`, and the runtime image starts as an unprivileged numeric user.

The container was started with an isolated file-backed H2 database. Flyway validated and applied migration `V1__create_schema.sql`, after which Hibernate schema validation and both health probes succeeded.

## HTTP lifecycle gate

The running container produced the following results:

| Check | Expected | Result |
|---|---:|---:|
| Liveness | `UP` | Passed |
| Readiness | `UP` | Passed |
| Create custom link | HTTP 201 | Passed |
| Replay identical idempotent request | HTTP 200 | Passed |
| Follow short-link route | HTTP 302 with correct `Location` | Passed |
| Record and retrieve analytics | One click | Passed |
| Delete without exposing the key | HTTP 204 | Passed |
| Redirect after deletion | HTTP 410 with consistent error body | Passed |
| Preserve caller request ID | Response header and error body | Passed by automated test |

Temporary containers and databases used for verification were removed afterward.

## Quality-gate extension - 2026-08-19

After adding automated review gates, `mvn clean verify -Ddependency-check.skip=true` completed successfully:

- The integration-test database started empty, Flyway validated and applied `V1__create_schema.sql`, and Hibernate validated the migrated schema before the tests ran.
- 12 tests passed: 8 primary integration scenarios, 1 dedicated rate-limit endpoint scenario, and 3 rate-limiter tests.
- New endpoint coverage verifies expiry to HTTP 410, eight simultaneous identical idempotent requests producing one 201 and seven 200 replays, eight simultaneous custom-alias requests producing one 201 and seven 409 conflicts, private/loopback destination rejection with a public literal-IP control, and HTTP 429 after exhausting the configured creation limit.
- Checkstyle reported 0 violations.
- SpotBugs reported 0 non-excluded medium-or-higher findings. Narrow exclusions cover Spring-owned constructor-injected collaborators and the request ID header after strict allowlist validation; both are documented in `config/spotbugs/exclude.xml`.
- JaCoCo passed the 60% line and 50% branch minimums, measuring 93.1% line coverage (149/160) and 80.0% branch coverage (80/100).

OWASP Dependency-Check 12.2.2 is bound to `verify` with a CVSS 7 failure threshold. Its unauthenticated first-run NVD bootstrap was confirmed to start, but was stopped after 60,000 of 380,542 records because completing it without an API key would take an impractical amount of review time. A completed vulnerability result is therefore not claimed. Set `NVD_API_KEY` or configure an internal NVD mirror before treating this gate as release evidence.

## 2026-08-19 strict-review hardening

- Spring Boot 3.5.16 and PostgreSQL JDBC 42.7.12.
- 13 passing tests including PostgreSQL 17 migration/lifecycle coverage.
- Passing Java 21 multi-stage container build.
- Local Trivy scan: zero high and zero critical findings in the Alpine runtime and application JAR.
- 1,000 redirects at concurrency 25 with zero failed requests; p50 11 ms, p95 41 ms, p99 74 ms.
- Passing stopped-H2 cold backup/restore check.

The Trivy result does not convert the separately configured OWASP Dependency-Check gate into a passing result.
