# Assignment requirement traceability

| ID | Assignment requirement | Engineer-owned outcome | Primary evidence | Validation / status |
|---|---|---|---|---|
| R1 | Requirement understanding | Assumptions and acceptance criteria define a bounded prototype | `docs/ARCHITECTURE.md` | Reviewed |
| R2 | Task decomposition | Seven-stage sequence with per-stage gates | `docs/ENGINEERING_EXECUTION.md` | Retained |
| R3 | Brownfield reasoning | API, service, repository, schema, concurrency, and data-flow impacts mapped | `docs/ENGINEERING_CHANGELOG.md` | Regression tests pass |
| R4 | AI-assisted execution | Proposals accepted, edited, rejected, or deferred with rationale | `AI_USAGE_EVIDENCE.md`, `evidence/AI_SESSION_LOG.md` | Early evidence labeled reconstructed |
| R5 | Engineering outputs | Layered code, OpenAPI contract, Flyway schema, unit/integration tests, and documentation | `src/`, `openapi.yaml`, `pom.xml` | Maven, PostgreSQL, static, coverage, container, Trivy, load, and restore gates pass; OWASP gate incomplete |
| R6 | Validation and risk control | Threats, residual risks, and guardrails explicitly recorded | `docs/QUALITY_AND_RISKS.md` | Security/concurrency tests pass |
| R7 | Controlled oversight | Engineer ownership and pending human sign-offs are explicit | `docs/ENGINEERING_EXECUTION.md` | Policy approvals remain open |
| R8 | Final summary | Plan, artifacts, decisions, risks, assumptions, limitations, and evidence status consolidated | `README.md`, `SUBMISSION_MANIFEST.md` | Clean package retained |
| D1 | Runnable prototype | Create, replay, redirect, analytics, deletion, expiry, and errors implemented | Application and tests | 13 tests pass |
| D2 | Architecture overview | Components, control flow, tools, and key decisions documented | `docs/ARCHITECTURE.md` | Matches source structure |
| D3-D5 | Three scenarios | Greenfield, brownfield, and ambiguous cases each show decomposition, execution, and validation | `docs/ENGINEERING_EXECUTION.md` | Scenario gates pass |
| D6 | Setup instructions | Maven, Docker, configuration, health, and curl workflow documented | `README.md` | Maven reproduced 2026-08-19 |
| D7 | Testing and trade-offs | Passed, skipped, recorded, and future gates distinguished | `docs/QUALITY_AND_RISKS.md`, validation summaries | OWASP result not claimed |
