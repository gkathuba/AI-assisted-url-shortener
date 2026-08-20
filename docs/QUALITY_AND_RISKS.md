# Testing, security, risks, and limitations

## Validation strategy

- Integration tests partition valid/invalid URL, alias, malformed JSON, and unknown-field inputs, including public and private IPv4/IPv6 destination cases.
- Integration tests start with an empty in-memory H2 database, apply the production Flyway migrations, and require Hibernate schema validation before exercising the API.
- MockMvc end-to-end tests cover create -> idempotent replay -> redirect -> asynchronous analytics -> protected delete -> 410.
- Endpoint tests cover expiry, concurrent same-key replay, concurrent custom-alias collisions, rate-limit exhaustion, duplicate aliases, conflicting idempotency requests, unauthorized deletion, malformed JSON, request correlation, and liveness.
- Focused unit tests cover rate-limit enforcement, per-client isolation, and missing client addresses.
- A concurrent rate-limiter smoke test launches 400 simultaneous requests and verifies that exactly the configured 100 requests are accepted within a generous five-second ceiling. It is a regression guard, not a capacity benchmark.
- `mvn clean verify` is the compile and automated quality gate: Checkstyle fails on configured source violations, SpotBugs fails on medium-or-higher findings, JaCoCo requires at least 60% line and 50% branch coverage, and OWASP Dependency-Check fails on dependencies with CVSS 7 or greater. Manual `curl` commands in the README provide a reviewer smoke test.

Reports are written below `target/`: JaCoCo HTML under `site/jacoco`, SpotBugs XML under `spotbugsXml.xml`, Checkstyle results under `checkstyle-*`, and Dependency-Check HTML/JSON under `dependency-check-report.*`. Dependency-Check requires current vulnerability data; CI should use an NVD API key or internal mirror for reliable, rate-limit-safe execution.

**Vulnerability-gate status:** configured but incomplete. The retained build skipped OWASP Dependency-Check because the initial NVD synchronization could not practically complete without an API key or mirror. No completed dependency-vulnerability result exists, so the full security gate is not claimed as passed.

The retained review now includes PostgreSQL migration/lifecycle coverage, a bounded local redirect load test, a local Trivy image scan, and a stopped-H2 cold restore check. Before production, add property/fuzz tests, sustained capacity and soak tests, migration upgrade/rollback coverage, managed-database recovery drills, fault injection, SAST/DAST, penetration testing, and explicit SLOs.

## Threats and controls

| Threat/failure | Current control | Residual risk / next step |
|---|---|---|
| Alias enumeration | Random aliases | 48-bit space is not authorization; add ownership and auth for private links |
| Random alias collision | Database primary-key uniqueness; conflict translated to HTTP 409 | No internal retry; caller retries safely, preferably with an idempotency key |
| SSRF/open redirect abuse | HTTP(S)-only; no credentials, localhost, or literal private IP | DNS rebinding, redirect chains, phishing; add reputation/allow-deny policy |
| Creation abuse | Per-process IP sliding window | Not distributed; use edge/distributed limits and trusted-proxy parsing |
| Secret leakage | Runtime API key; constant-time comparison | No identity/rotation/audit; integrate an identity provider and secret manager |
| PII in analytics | Raw IP not stored; bounded headers | User-agent/referrer may contain PII; set retention, access control, redaction |
| Database outage/lock | readiness probe, timeout, WAL | Single-node failure; add managed replicated storage and backups |
| Lost click events | redirect is decoupled from writes | Executor is not durable; use a durable event stream and dead-letter policy |
| Hot aliases | indexed reads | Add cache/CDN and partitioned event ingestion |

## Known limitations

This is a hardened, reviewable prototype, not production approval. It has no user accounts, link update/list operations, TLS termination, distributed coordination, durable analytics queue, dashboards, tracing backend, domain reputation service, retention jobs, or deployment automation. Rate-limit state resets on restart. File-backed H2 is appropriate for one demo instance, not multi-region writes. `ADMIN_API_KEY` should be set outside local demos.

## Operational guardrails

Deploy behind TLS with a body-size limit, do not trust forwarded IP headers unless the proxy is pinned, alert on readiness failures and elevated 5xx/latency, back up and restore-test the database, rotate secrets, cap analytics retention, and provide abuse takedown. Roll out schema and redirect-path changes canary-first; require human review for auth, deletion, retention, or destination-policy changes.
