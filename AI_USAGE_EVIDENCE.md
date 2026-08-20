# AI usage evidence

This record shows how AI assistance was bounded by engineering tasks and reviewed before acceptance. The prompt excerpts below are concise reconstructions from the execution record, not verbatim chat transcripts. They are included to make intent, constraints, decisions, and validation auditable without overstating the evidence retained during development.

The engineer owns every accepted artifact. AI output was treated as a proposal: it could be accepted, edited, rejected, or deferred. No credentials, customer data, proprietary source, or production data were supplied to an AI system.

## 1. Requirement normalization and decomposition

**Prompt (reconstructed)**

> Turn the URL-shortener brief into an ordered engineering plan. Separate explicit requirements from assumptions and ambiguities. Include greenfield, brownfield, and ambiguous scenarios; identify dependencies, acceptance criteria, risks, and a validation gate for each stage. Do not claim production readiness where traffic, tenancy, retention, or SLOs are unspecified.

**AI-assisted output**

- Proposed a vertical slice followed by reliability hardening and security-policy clarification.
- Identified unspecified traffic, authentication, retention, consistency, and deployment expectations.
- Mapped the requested deliverables to code, tests, API/schema artifacts, and documentation.

**Engineer decision**

Edited and accepted the decomposition. The prototype was deliberately scoped to one Spring Boot instance with persistent H2, public redirects, optional administrator protection, and documented scale-out limitations. Multi-region and production-approval claims were rejected.

**Validation**

- Acceptance criteria and assumptions are recorded in `docs/ARCHITECTURE.md`.
- Ordered stages and all three required scenarios are recorded in `docs/ENGINEERING_EXECUTION.md`.
- Deliverables are linked from `README.md`.

## 2. Greenfield service architecture

**Prompt (reconstructed)**

> Design a reviewable Java 21 URL-shortener vertical slice with create, metadata, redirect, and analytics APIs. Use clear HTTP/service/persistence boundaries, input validation, a reproducible build, and integration tests. Compare an in-memory map with persistent storage and explain the trade-off.

**AI-assisted output**

- Suggested Spring MVC controllers, a policy-bearing service layer, repositories, request/response records, and an initial in-memory implementation for speed.
- Enumerated happy-path and failure-path integration tests.

**Engineer decision**

Rejected the in-memory map as the authoritative store. Selected Spring Boot, JPA, persistent H2, and Flyway so persistence and schema ownership were explicit while remaining runnable without external infrastructure. Kept controllers responsible for HTTP translation and `LinkService` responsible for lifecycle and destination policy.

**Validation**

- `openapi.yaml` defines the HTTP contract.
- `src/main/resources/db/migration/V1__create_schema.sql` defines the schema.
- `UrlShortenerIntegrationTest.completeLifecycle` exercises create, replay, redirect, analytics, deletion, and HTTP 410 behavior.
- `mvn clean verify` compiles, tests, and packages the service.

## 3. Brownfield idempotency and alias conflicts

**Prompt (reconstructed)**

> Add idempotent link creation without changing the existing response representation. A repeated key with the same request must return the existing link; reuse with a different request must return 409. Account for concurrent alias and key conflicts, bound the header, and identify affected API, service, repository, and schema elements.

**AI-assisted output**

- Initially proposed checking for an existing key or alias before inserting.
- Suggested hashing the normalized request to distinguish a replay from conflicting key reuse.
- Identified API status, schema uniqueness, transaction handling, and regression-test impacts.

**Engineer decision**

Edited the proposal because check-then-insert alone is race-prone. Retained the friendly pre-check, added database uniqueness constraints and transactional `saveAndFlush`, and translated integrity failures to a safe 409 response. Rejected silent truncation of oversized keys; inputs longer than 128 characters return 400.

**Validation**

- The database has unique constraints for aliases and idempotency keys.
- `UrlShortenerIntegrationTest.completeLifecycle` verifies an identical replay returns 200.
- `UrlShortenerIntegrationTest.conflictsAreConsistent` verifies alias conflict, changed-request conflict, and oversized-key rejection.

## 4. Redirect latency and analytics durability

**Prompt (reconstructed)**

> Review click recording on the redirect path. Minimize user-visible redirect latency, preserve recent-click analytics, bound stored headers, and state the consistency and failure trade-offs. Avoid presenting an in-process mechanism as a durable production queue.

**AI-assisted output**

- Compared a synchronous database insert with asynchronous event capture.
- Recommended decoupling the click write from the 302 response and polling in the integration test for eventual visibility.
- Identified process-crash event loss and non-durable executor state as residual risks.

**Engineer decision**

Accepted asynchronous capture for the prototype and limited referrer and user-agent fields to 512 characters. Stored only a truncated one-way IP hash. Explicitly documented that a durable stream, retention policy, and secret salt are required for production.

**Validation**

- `LinkService.click` is asynchronous and transactional.
- The lifecycle integration test waits for and verifies one recorded click.
- Residual loss, privacy, and scale-out risks are recorded in `docs/QUALITY_AND_RISKS.md`.

## 5. Ambiguous destination-security policy

**Prompt (reconstructed)**

> Interpret the requirement for secure URL handling. Partition accepted and rejected destinations, including schemes, credentials, localhost, private literal IPs, DNS names, redirects, and malicious public sites. Propose a bounded prototype policy and identify decisions requiring human approval.

**AI-assisted output**

- Proposed absolute HTTP(S)-only URLs, rejection of embedded credentials, localhost, and private or non-global literal addresses.
- Considered resolving hostnames during creation and blocking private DNS results.
- Identified DNS rebinding, redirect chains, reputation, and allowlist policy as unresolved concerns.

**Engineer decision**

Accepted syntax and literal-address controls. Deferred DNS resolution because a one-time lookup neither prevents rebinding nor governs later redirect chains, while adding blocking network work to creation. Rejected a universal allowlist because it would change the product into a restricted-domain shortener. Marked broader destination policy for human sign-off.

**Validation**

- `LinkService.validate` implements the bounded policy.
- `UrlShortenerIntegrationTest.rejectsUnsafeAndMalformedRequests` covers unsupported schemes, localhost, loopback, credentials, malformed JSON, and unknown fields.
- Remaining abuse cases and required guardrails are documented in `docs/QUALITY_AND_RISKS.md`.

## 6. Schema and container hardening

**Prompt (reconstructed)**

> Review the runnable prototype for reproducibility and deployment safety. Focus on schema ownership, container privileges, build gates, runtime configuration, health checks, and failure reporting. Prefer bounded changes suitable for a two-to-three-day prototype.

**AI-assisted output**

- Flagged automatic Hibernate schema mutation, test-skipping container builds, root runtime users, and generic unlogged failures.
- Proposed a versioned migration, Hibernate validation, tests during image construction, a non-root runtime user, and safe server-error logging.

**Engineer decision**

Accepted the bounded hardening changes. Flyway now owns schema creation, Hibernate validates packaged startup, the Docker build runs `mvn verify`, the runtime uses numeric user 10001, and unexpected exceptions are logged with request correlation while clients receive a non-sensitive error.

**Validation**

- `mvn clean verify -Ddependency-check.skip=true`: 12 tests, 0 failures, 0 errors, and 0 skipped; Checkstyle and SpotBugs passed, while JaCoCo measured 93.1% line and 80.0% branch coverage. The first OWASP data bootstrap was separately confirmed to start, but requires `NVD_API_KEY` or a mirror to complete in a practical review window.
- The recorded container gate confirms Flyway migration and Hibernate validation on an empty database.
- The recorded HTTP gate verifies health, create/replay, redirect, analytics, deletion, request correlation, and HTTP 410; see `docs/VERIFICATION.md`.

## Rejected, deferred, and human-sign-off items

| Proposal or decision | Disposition | Rationale / next control |
|---|---|---|
| In-memory map as the authoritative store | Rejected | Insufficient persistence and schema evidence |
| Check-then-insert as the only concurrency control | Rejected | Database uniqueness is required to protect races |
| Synchronous click insert | Edited | Async lowers redirect coupling; durable delivery remains future work |
| Resolve every hostname once during creation | Deferred | Incomplete against rebinding and redirect chains |
| Truncate oversized idempotency keys | Rejected | Silent identity changes are unsafe; return 400 |
| Hibernate automatic schema updates | Rejected | Flyway migration plus validation is deterministic and reviewable |
| Skip tests in the container build | Rejected | Compilation and tests are part of the image gate |
| Destination reputation/allow-deny policy | Human sign-off required | Changes reachability, abuse exposure, and customer expectations |
| Analytics retention and access policy | Human sign-off required | Affects privacy, compliance, storage, and operations |

## Retained follow-up improvement prompts

Unlike the earlier reconstructed task frames, the prompts in this section are retained verbatim from the review conversation. They show how reviewer feedback was converted into bounded changes and validation evidence.

### 7. Add explicit AI-use evidence

**User prompt (verbatim)**

> Add an AI_USAGE_EVIDENCE.md containing several concise prompt → output → engineer decision → validation examples.

**Output:** created this evidence record with six representative examples covering requirements, greenfield design, brownfield reliability, analytics, ambiguous security, and deployment hardening.

**Engineer decision:** marked the original-development prompt excerpts as reconstructed rather than presenting them as raw transcripts. Added rejected, deferred, and human-sign-off decisions so the record demonstrates review rather than automatic acceptance.

**Validation:** linked the evidence from `README.md` and `docs/ENGINEERING_EXECUTION.md`; checked every referenced class, method, test, and document against the retained source.

### 8. Preserve engineering evolution

**User prompt (verbatim)**

> Preserve a clean Git history or include a change log showing the actual greenfield, brownfield, and ambiguous evolution.

**Output:** added `docs/ENGINEERING_CHANGELOG.md` with baselines, changes, impacted artifacts, rationale, gates, and a traceability matrix for each scenario.

**Engineer decision:** selected a change log because the supplied directory has no Git metadata. Explicitly described it as an evidence-based reconstruction and did not invent commits, hashes, authorship, or timestamps.

**Validation:** confirmed every artifact named in the change log exists and cross-linked the log from the README, execution record, and this evidence file.

### 9. Add automated quality gates

**User prompt (verbatim)**

> Add automated quality gates: Checkstyle or Spotless, SpotBugs, JaCoCo, OWASP dependency checks, and at least a small performance/concurrency test.

**Output:** bound Checkstyle, SpotBugs, JaCoCo, and OWASP Dependency-Check to Maven verification; added a 400-request concurrent limiter smoke test; added explicit coverage and CVSS thresholds.

**Engineer decision:** fixed actionable SpotBugs findings by defensively copying analytics results and narrowing exception handling. Added only two narrowly documented false-positive exclusions: Spring-owned constructor-injected collaborators and a response request ID that passes a strict CR/LF-free allowlist. Treated the concurrency timing ceiling as a regression guard, not a benchmark.

**Validation:** the current local gate reports 12 passing tests, zero Checkstyle violations, zero non-excluded SpotBugs findings, 93.1% line coverage, and 80.0% branch coverage. OWASP Dependency-Check was confirmed to invoke, but a completed vulnerability result is not claimed because the unauthenticated initial NVD bootstrap was stopped; `NVD_API_KEY` or a mirror is required.

### 10. Test the production migration

**User prompt (verbatim)**

> Run integration tests against Flyway-created schemas instead of Hibernate create-drop.

**Output:** enabled Flyway and changed Hibernate from `create-drop` to `validate` in the test profile.

**Engineer decision:** made the production migration the schema authority in tests, eliminating the risk that Hibernate-generated test tables differ from packaged startup behavior.

**Validation:** test logs show empty H2 schemas, Flyway validation and application of `V1__create_schema.sql`, followed by successful Hibernate schema validation for both integration-test contexts.

### 11. Expand lifecycle, concurrency, security, and rate-limit coverage

**User prompt (verbatim)**

> Add expiry, concurrent idempotency, alias-collision, URL-security, and rate-limit endpoint tests.

**Output:** added endpoint tests for expiry to HTTP 410, concurrent same-key replay, concurrent custom-alias conflicts, private/public destination partitions, and HTTP 429 after limit exhaustion.

**Engineer decision:** added a fixed 64-stripe in-process lock around same-key creation calls so a single instance holds serialization through transaction commit without retaining unbounded per-key lock objects. Database uniqueness remains the cross-instance safety boundary. Kept custom-alias concurrency behavior as one 201 and remaining 409 responses.

**Validation:** eight simultaneous identical idempotent requests produce one 201 and seven 200 replays; eight simultaneous custom-alias requests produce one 201 and seven 409 conflicts. The complete Flyway-backed suite passes 12 tests.

### 12. Align alias-collision documentation

**User prompt (verbatim)**

> Correct the alias-retry documentation or implement bounded retries.

**Output:** corrected `docs/ARCHITECTURE.md` and `docs/QUALITY_AND_RISKS.md` to state that random aliases are not retried internally.

**Engineer decision:** documented actual behavior rather than adding complexity to an approximately 48-bit prototype namespace: database uniqueness is authoritative, a collision returns HTTP 409, and the caller may retry, preferably with an idempotency key.

**Validation:** searched the submission documentation for conflicting claims and confirmed the former “database uniqueness and retries” statement was removed.

### 13. Produce a clean review package

**User prompt (verbatim)**

> Prepare a clean submission directory containing only the application, tests, contract, and relevant documentation.

**Output:** created `submission/` with application source, tests, migrations, Maven/Docker files, quality configurations, OpenAPI contract, and relevant engineering documents.

**Engineer decision:** created a separate package instead of deleting unrelated working-directory material. Added `submission/SUBMISSION_MANIFEST.md` to make inclusions, exclusions, verification status, and the OWASP limitation explicit.

**Validation:** verified 34 packaged files were byte-for-byte identical to the selected working artifacts at packaging time and confirmed there were no generated `target` files, databases, IDE metadata, résumés, images, document-editing scripts, logs, or caches.

## Evidence limitations

- These excerpts reconstruct the task frames from retained engineering artifacts; they are not raw chat exports.
- The repository proves the accepted implementation and automated gates, but it does not independently prove every historical intermediate AI output.
- `docs/ENGINEERING_CHANGELOG.md` maps the retained scenario evolution to affected artifacts and gates; it does not claim unavailable commit-level evidence.
- No claim is made that the bounded local load, image scan, and stopped-H2 restore checks constitute production SLO, managed-database recovery, penetration-test, or incident-readiness approval.

## Evidence provenance

Sessions 1-6 are evidence-based reconstructions from retained source, tests, API contract, and engineering documents. They are not represented as verbatim historical transcripts.

Sessions 7-13 contain prompts retained from actual review interactions. Session AI-014 and later sessions are recorded contemporaneously in `evidence/AI_SESSION_LOG.md`. Git tracking begins with an imported baseline dated 2026-08-19; commits after that baseline represent actual review, correction, validation, and sign-off work.

This distinction prevents reconstructed history from being mistaken for contemporaneous evidence. The repository demonstrates the accepted implementation and reproducible validation, but it cannot independently reconstruct every historical intermediate AI output.
