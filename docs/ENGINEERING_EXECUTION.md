# AI-assisted engineering execution record

Engineer ownership applies to every artifact. AI accelerated decomposition, implementation options, test enumeration, and documentation; the engineer remains responsible for validating behavior and approving high-impact changes.

## Plan and sequencing

1. Normalize the brief and record assumptions.
2. Define API/schema and module boundaries.
3. Implement the greenfield happy path and persistent store.
4. Exercise the running service and characterize failure modes.
5. Apply a brownfield reliability enhancement without breaking the contract.
6. Resolve an ambiguous security requirement explicitly.
7. Run unit, integration, syntax, and manual smoke gates; review risks and limitations.

## Chronological evolution

The implementation progressed through seven controlled stages. Each stage started from a reviewable baseline, introduced a bounded change, and ended with an explicit validation gate before further work continued.

The artifact-level evolution and affected modules are cross-referenced in `docs/ENGINEERING_CHANGELOG.md`. Because this submission directory has no Git metadata, that document is an evidence-based reconstruction rather than a claim of preserved commit history.

### Stage 1 - Requirements and assumptions

**Starting point:** a brief requesting a URL shortener, analytics, reliability features, three engineering scenarios, and evidence of AI-assisted execution.

**Work performed:** separated required behavior from unspecified production concerns; recorded assumptions for traffic, tenancy, authentication, consistency, retention, and deployment; converted the brief into acceptance criteria and an ordered implementation plan.

**Engineer decision:** target a single-node prototype with public redirects and exact local analytics while explicitly avoiding claims of multi-region or production approval.

**Gate:** every formal deliverable was mapped to code, tests, API/schema, or documentation before implementation.

### Stage 2 - Greenfield vertical slice

**Starting point:** no application or established architecture.

**Work performed:** defined the OpenAPI contract; created the Spring Boot entry point; modeled links and click events; added JPA repositories, service policy, controllers, request validation, redirects, analytics, and consistent error responses.

**Engineer decision:** selected Java 21, Spring Boot, JPA, and persistent H2 instead of an in-memory map so the result demonstrated conventional layering and durability.

**Gate:** a Spring application-context and lifecycle integration test exercised create, redirect, analytics, and failure responses.

### Stage 3 - Brownfield reliability improvements

**Starting point:** a functional but minimal URL-shortening flow.

**Work performed:** added idempotent creation, custom-alias conflict handling, expiry, soft deletion, administrator-protected deletion, request correlation, rate limiting, and asynchronous click capture.

**Engineer decision:** preserved the existing response contract while placing uniqueness in the database and lifecycle policy in the service layer. Synchronous click writes were replaced with asynchronous capture to protect redirect latency; possible event loss remains documented.

**Gate:** regression coverage verified identical replay, conflicting requests and aliases, authorization, click visibility, deletion, and HTTP 410 behavior.

### Stage 4 - Ambiguous security requirement

**Starting point:** the brief required secure engineering but did not define an acceptable destination policy.

**Work performed:** partitioned safe and unsafe destination inputs and implemented absolute HTTP(S)-only validation, credential rejection, localhost rejection, literal private/non-global IP rejection, and input length limits.

**Engineer decision:** deferred blocking DNS resolution and reputation screening because a one-time lookup does not solve DNS rebinding, redirect chains, or malicious public domains. Those policy choices require human approval.

**Gate:** integration tests exercised unsupported schemes, localhost, loopback IPs, embedded credentials, malformed JSON, and unknown fields.

### Stage 5 - Reproducibility and submission repair

**Starting point:** compiled output existed, but the source tree and Maven build descriptor were incomplete, so a reviewer could not reproduce the result.

**Work performed:** restored the Maven project and complete Java/test sources, aligned the OpenAPI property names and response schemas, repaired setup instructions, expanded the AI decision trace, and removed IDE, cache, database, and compiled artifacts from the submission tree.

**Engineer decision:** treated compiled binaries and historical reports as insufficient evidence; the source repository and a clean build became the authoritative deliverable.

**Gate:** `mvn clean verify`, OpenAPI YAML parsing, and a Docker build all completed from repository inputs.

### Stage 6 - Production-readiness hardening

**Starting point:** the prototype passed its functional tests but still relied on automatic schema mutation and contained several operational weaknesses.

**Work performed:** introduced Flyway migration `V1__create_schema.sql`; changed Hibernate to schema validation; rejected oversized idempotency keys instead of truncating them; logged unexpected failures while returning safe errors; added cleanup for inactive rate-limit buckets; added unit tests; made the Docker build execute tests; and added a `.dockerignore`.

**Engineer decision:** improve deterministic deployment and failure visibility without disguising H2, in-process rate limiting, or asynchronous analytics as production-scale infrastructure.

**Gate:** twelve automated tests now pass, including expiry, concurrent idempotency, concurrent alias collision, URL-security partitions, endpoint rate limiting, and the concurrent limiter smoke test; Checkstyle, SpotBugs, and JaCoCo pass. The Java 21 container build, Flyway empty-database migration, and Hibernate schema validation are retained in the release record. OWASP Dependency-Check is bound to `verify` and requires current NVD data.

### Stage 7 - Release and end-to-end verification

**Starting point:** a clean, packaged candidate with automated coverage.

**Work performed:** started the non-root runtime container with isolated persistent storage and exercised the application through real HTTP requests.

**Observed results:** liveness and readiness returned `UP`; create returned 201; identical replay returned 200; redirect returned 302 with the expected `Location`; analytics reported the click; authenticated deletion returned 204; and a subsequent redirect returned a structured 410 response.

**Gate:** automated, container, migration, and HTTP results were recorded in `docs/VERIFICATION.md`; temporary runtime artifacts were then removed.

### Evolution summary

| Stage | Baseline | Principal improvement | Evidence |
|---|---|---|---|
| 1 | Unnormalized assignment | Assumptions, acceptance criteria, sequencing | Architecture and execution plan |
| 2 | No service | Runnable vertical slice | Lifecycle integration flow |
| 3 | Minimal service | Reliability and lifecycle controls | Brownfield regression coverage |
| 4 | Undefined security policy | Defensible destination validation | Unsafe-input partitions |
| 5 | Irreproducible artifact | Complete source and clean build | Maven, contract, and Docker gates |
| 6 | Functional prototype | Migrations, safer validation, logging, bounded state | Six passing automated tests |
| 7 | Packaged candidate | Real container and HTTP proof | Release verification record |

## Scenario 1 - Greenfield: working service

**Intent:** create a minimal end-to-end vertical slice. **Constraints:** Java 21, Spring Boot, persistent local storage, reviewable layering. **Acceptance:** create, redirect, analytics, metadata, and errors work over HTTP.

Decomposition: define contract -> validate input -> model JPA entities -> implement repositories/services -> route with Spring MVC -> test full flow. Spring Boot was accepted for production conventions; an in-memory-only implementation was rejected because it did not demonstrate durability. Validation uses a full Spring context, MockMvc, and H2.

## Scenario 2 - Brownfield: safe reliability enhancement

**Change:** add idempotent create, expiry/deletion lifecycle, request correlation, and asynchronous click writes after the core flow exists.

Impact analysis: creation touches the API, schema uniqueness, repository transaction, and response status; lifecycle touches redirect resolution and metadata; async recording touches shutdown and analytics consistency. The API response shape remains backward compatible. AI suggested checking then inserting; that was rejected as race-prone. Database unique constraints plus serialized local writes were accepted. Quality gates cover same-key replay, conflicting aliases, protected deletion, 410 behavior, and click visibility.

## Scenario 3 - Ambiguous: what does "secure" mean for destinations?

Ambiguity: the brief requests secure code but does not say whether internal/private URLs, authenticated URLs, domains later resolving to private IPs, or harmful public sites may be shortened.

Decision: accept only absolute HTTP(S), reject embedded credentials, localhost, and literal non-global IPs, and cap length. This reduces obvious abuse without pretending to provide reputation or DNS-rebinding protection. A strict domain allowlist was rejected because it would undermine a general-purpose shortener. A full DNS resolution check was deferred because it creates blocking DNS work and still needs redirect-chain and continuous-revalidation policy. Human sign-off is required before changing this policy because it affects reachability, abuse, and customer expectations.

## Traceability and prompt discipline

Each work unit used the same task frame: intent, touched modules, constraints, acceptance criteria, and validation command. Generated output was reviewed against schema constraints and failure cases; accepted code was edited for consistent errors and privacy; race-prone and dependency-heavy alternatives were rejected as noted above. No source, credential, customer data, or proprietary content was sent to an external AI service. The assignment text was used only as a requirements artifact.

Concise reconstructed prompt-to-decision examples, including validation evidence and evidence limitations, are retained in `AI_USAGE_EVIDENCE.md`.

### Decision trace

| Work unit            | AI-assisted proposal                       | Engineer action and rationale                                                                                               | Gate                                         |
|----------------------|--------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------|----------------------------------------------|
| Initial service      | In-memory map for speed                    | Rejected; selected JPA/H2 to demonstrate persistence and repository boundaries                                              | Context-load and lifecycle integration tests |
| Idempotency          | Check then insert                          | Edited; database uniqueness plus transactional insert protects concurrent writers                                           | Replay and conflicting-request tests         |
| Click capture        | Write synchronously during redirect        | Edited; asynchronous write protects redirect latency, with documented loss risk                                             | Redirect and eventual analytics test         |
| Destination security | Resolve and block every private DNS result | Deferred; incomplete against rebinding and redirect chains. Block obvious unsafe syntax, localhost, and literal private IPs | Invalid-destination partitions               |
| Review preparation   | Treat packaged JAR as sufficient           | Rejected; source, build descriptor, contract, tests, and clean-build evidence are required                                  | `mvn clean verify` from the repository root  |
| Schema management    | Let Hibernate update the schema             | Rejected for the packaged service; Flyway owns versioned changes and Hibernate validates                                    | Fresh database migration and startup         |
| Header bounds        | Truncate an oversized idempotency key       | Rejected; return a clear 400 response rather than changing caller identity silently                                         | Oversized-key regression test                |
| Container build      | Skip tests while packaging                  | Rejected; the image build now runs `mvn verify` so compilation and tests are part of the container gate                     | Java 21 Docker build                         |

## Review/sign-off checklist

- [x] Requirements mapped to artifacts and tests
- [x] No secrets committed; administrator key is runtime configuration
- [x] Inputs bounded and errors do not expose internals
- [x] Schema constraints protect uniqueness and referential integrity
- [x] Automated tests and compile gate pass (`mvn clean verify`)
- [ ] Human approval of destination-security and analytics-retention policies
- [ ] Production SLO, capacity, backup/restore, and incident runbooks approved
