# Engineering change log

This change log records the retained evolution of the URL-shortener solution across the assignment's greenfield, brownfield, and ambiguous-requirement scenarios. It is reconstructed from the final source, tests, API/schema artifacts, execution record, and verification report because this submission directory does not contain Git metadata. It does not invent commit hashes, authorship timestamps, or file-by-file diffs.

## Evolution at a glance

| Sequence | Scenario | Starting point | Reviewable outcome | Primary gate |
|---:|---|---|---|---|
| 1 | Requirement framing | Assignment brief | Assumptions, acceptance criteria, and ordered work | Deliverable-to-artifact mapping |
| 2 | Greenfield | No service | Persistent create, metadata, redirect, and analytics slice | Spring integration lifecycle |
| 3 | Brownfield | Functional core flow | Idempotency, lifecycle, request IDs, rate limiting, protected deletion | Regression scenarios |
| 4 | Ambiguous | Undefined secure-destination policy | Bounded URL policy plus explicitly deferred decisions | Unsafe-input partitions |
| 5 | Hardening | Functional prototype | Versioned schema, safer errors, bounded state, tested container | Maven, migration, and container gates |
| 6 | Release verification | Packaged candidate | Recorded real-HTTP lifecycle evidence | Health and HTTP smoke checks |

## Change 1 - Requirement framing

**Scenario:** preparation for all three scenarios.

**Baseline:** the brief requested a production-quality prototype, AI-assisted execution, analytics, reliability, and three scenario types, but did not define traffic, tenancy, authentication, retention, consistency, deployment, or SLO targets.

**Change:**

- Normalized the prototype into create, metadata, redirect, analytics, expiry, and deletion behavior.
- Chose a single-instance deployment boundary with persistent local storage.
- Defined public redirects and optional administrator protection for deletion.
- Made unimplemented production concerns explicit instead of treating them as implicit acceptance.
- Sequenced work as contract and vertical slice, reliability changes, security-policy resolution, then hardening and release verification.

**Engineer rationale:** establish a testable boundary before selecting implementation details and avoid unsupported production-readiness claims.

**Retained evidence:** `docs/ARCHITECTURE.md`, `docs/ENGINEERING_EXECUTION.md`, and `docs/QUALITY_AND_RISKS.md`.

**Gate:** every assignment deliverable was mapped to source, tests, contract/schema, setup instructions, or engineering documentation.

## Change 2 - Greenfield vertical slice

**Scenario:** greenfield system construction.

**Baseline:** no established application or module boundaries.

**Change:**

- Added the Java 21 and Spring Boot Maven project.
- Defined the API contract for creation, metadata, redirects, analytics, and deletion.
- Added `Link` and `ClickEvent` persistence models and repositories.
- Added controller, service-policy, persistence, and error-handling boundaries.
- Added request validation and consistent error response models.
- Added a complete lifecycle integration scenario.

**Engineer rationale:** use a conventional, reviewable layered design and a persistent database instead of making an in-memory map the authoritative store.

**Primary artifacts:**

- `pom.xml`
- `openapi.yaml`
- `src/main/java/com/example/shortener/api/LinkController.java`
- `src/main/java/com/example/shortener/service/LinkService.java`
- `src/main/java/com/example/shortener/domain/Link.java`
- `src/main/java/com/example/shortener/domain/ClickEvent.java`
- `src/test/java/com/example/shortener/UrlShortenerIntegrationTest.java`

**Gate:** the Spring application context started and the lifecycle test exercised create, redirect, analytics, and error behavior.

## Change 3 - Brownfield reliability and lifecycle

**Scenario:** enhancement of the working vertical slice without replacing its architecture.

**Baseline:** functional shortening and redirect behavior without the final reliability controls.

**Impact analysis:**

- Creation changes affected headers, request identity, response status, service transactions, repositories, and database uniqueness.
- Lifecycle changes affected redirect resolution, metadata, deletion, and error translation.
- Click-path changes affected redirect latency and analytics consistency.
- Request correlation affected every response and server-error report.

**Change:**

- Added idempotent creation: identical replay returns the existing representation; conflicting reuse returns 409.
- Added custom-alias conflict handling backed by database uniqueness.
- Added expiry, soft deletion, administrator-key protection, and HTTP 410 for inactive redirects.
- Added request ID propagation and structured failure responses.
- Added per-client creation rate limiting with inactive-bucket cleanup.
- Moved click writes off the redirect response path and bounded stored request metadata.

**Engineer rationale:** preserve the API representation while putting race protection in the database and lifecycle policy in the service. Accept eventual click visibility for redirect latency, while documenting that the in-process executor is not durable.

**Primary artifacts:**

- `src/main/java/com/example/shortener/service/LinkService.java`
- `src/main/java/com/example/shortener/service/RateLimiter.java`
- `src/main/java/com/example/shortener/web/RequestIdFilter.java`
- `src/main/java/com/example/shortener/api/ApiExceptionHandler.java`
- `src/main/resources/db/migration/V1__create_schema.sql`
- `src/test/java/com/example/shortener/service/RateLimiterTest.java`

**Gate:** regression tests verified replay, conflicting keys and aliases, oversized keys, protected deletion, eventual click visibility, request correlation, and HTTP 410.

## Change 4 - Ambiguous secure-destination policy

**Scenario:** ambiguous requirement resolution.

**Baseline:** the brief required secure engineering but did not define whether private networks, credentials, DNS resolution, redirect chains, allowlists, or reputation checks were in scope.

**Options considered:**

1. Accept any syntactically valid URI.
2. Require a fixed destination-domain allowlist.
3. Resolve hostnames once during creation and reject private results.
4. Apply bounded syntax and literal-address controls, then require human approval for broader policy.

**Change:** implemented option 4:

- Require absolute HTTP or HTTPS destinations.
- Require a host and reject embedded credentials.
- Reject localhost names.
- Reject private, local, loopback, or multicast literal IP addresses.
- Enforce input-size limits.

**Engineer rationale:** option 1 permits obvious abuse; option 2 changes a general shortener's product behavior; option 3 still fails against DNS rebinding and redirect chains. The bounded policy blocks clear unsafe inputs without implying a complete reputation or SSRF defense.

**Human sign-off required:** destination allow/deny policy, DNS and redirect-chain handling, reputation screening, abuse response, and any change that affects customer reachability.

**Primary artifacts:** `LinkService.validate`, `Models.Create`, `UrlShortenerIntegrationTest.rejectsUnsafeAndMalformedRequests`, and the threat table in `docs/QUALITY_AND_RISKS.md`.

**Gate:** invalid-input partitions covered unsupported schemes, localhost, loopback, credentials, malformed JSON, and unknown fields.

## Change 5 - Reproducibility and deployment hardening

**Scenario:** brownfield production-readiness improvement.

**Baseline:** a working prototype whose deployment and failure controls required strengthening.

**Change:**

- Made Flyway responsible for versioned schema creation.
- Configured Hibernate to validate rather than mutate the packaged schema.
- Made integration tests apply the production Flyway migration and validate the resulting schema instead of using Hibernate `create-drop`.
- Made the Docker build run `mvn verify`.
- Used an unprivileged numeric user in the runtime image.
- Logged unexpected failures with request correlation while returning non-sensitive client errors.
- Added Checkstyle, SpotBugs, JaCoCo coverage thresholds, OWASP Dependency-Check, and a concurrent rate-limiter regression gate.
- Documented runtime configuration, health probes, operating guardrails, residual risks, and scale-out evolution.

**Engineer rationale:** make startup and packaging deterministic without disguising H2, local rate limiting, or asynchronous click capture as production-scale infrastructure.

**Primary artifacts:** `Dockerfile`, `src/main/resources/application.yml`, `src/main/resources/db/migration/V1__create_schema.sql`, `README.md`, and `docs/QUALITY_AND_RISKS.md`.

**Gate:** twelve automated tests passed, including expiry, concurrent idempotency, concurrent alias collision, URL-security partitions, endpoint rate limiting, and concurrent limiter enforcement. Checkstyle reported zero violations, SpotBugs reported zero non-excluded medium-or-higher findings, and JaCoCo measured 93.1% line and 80.0% branch coverage. The retained container verification records an empty-database Flyway migration, Hibernate validation, non-root startup, and healthy probes. OWASP Dependency-Check is configured to fail at CVSS 7 or greater; its initial NVD bootstrap requires an API key or mirror for practical completion.

## Change 6 - Release verification and review preparation

**Scenario:** controlled review and handoff.

**Baseline:** packaged candidate after automated and container hardening.

**Change:**

- Exercised the application through real HTTP requests in an isolated container.
- Recorded expected and observed lifecycle results.
- Added architecture, execution, AI-evidence, risks, and verification documentation.
- Recorded remaining human approvals and production limitations.

**Observed gate:** liveness and readiness were `UP`; create returned 201; identical replay returned 200; redirect returned 302 with the expected destination; analytics observed one click; authenticated deletion returned 204; and a later redirect returned 410. Details are retained in `docs/VERIFICATION.md`.

## Traceability matrix

| Change | Contract/schema | Production code | Automated evidence | Decision/risk evidence |
|---|---|---|---|---|
| Greenfield vertical slice | `openapi.yaml`, migration | Controller, service, entities, repositories | Lifecycle integration test | Architecture decisions |
| Brownfield reliability | Idempotency header/statuses, uniqueness columns | Service, limiter, request-ID filter, error handler | Lifecycle, conflict, protection, limiter tests | Async and concurrency trade-offs |
| Ambiguous security | URL and alias constraints | Destination validation | Unsafe/malformed request test | Deferred DNS/reputation policy |
| Deployment hardening | Flyway schema ownership | Configuration and error logging | Maven and recorded container gates | Operational guardrails |
| Release handoff | Stable API representation | Packaged application | Recorded HTTP lifecycle | Limitations and sign-off checklist |

## History limitations

- This directory has no `.git` history, so the exact original commit boundaries, timestamps, and intermediate file contents cannot be independently verified.
- The sequence above describes the retained engineering evolution; it is not a substitute for raw commits or verbatim AI transcripts.
- Future work should begin in a Git repository and use one reviewable commit per bounded change, with test results or CI checks attached before merge.
