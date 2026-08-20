# Submission manifest

This directory is the clean review package for the AI-assisted URL-shortener assignment.

## Included

- `src/main`: application source, configuration, and Flyway migration.
- `src/test`: Flyway-backed integration, concurrency, security, expiry, alias-collision, rate-limit, and unit tests.
- `pom.xml`: reproducible Maven build and automated Checkstyle, SpotBugs, JaCoCo, and OWASP Dependency-Check gates.
- `Dockerfile` and `.dockerignore`: tested multi-stage container build and non-root runtime.
- `openapi.yaml`: OpenAPI 3.1 contract.
- `config`: Checkstyle rules and narrow documented SpotBugs exclusions.
- `README.md`: setup, build, run, Docker, configuration, and smoke-test instructions.
- `AI_USAGE_EVIDENCE.md`: reconstructed prompt-to-decision evidence with explicit limitations.
- `evidence`: retained AI sessions, assignment traceability, provenance boundaries, and concise validation summaries.
- `docs`: architecture, engineering evolution, execution record, validation, risks, trade-offs, and limitations.
- `.github/workflows/quality.yml`: Java 21 CI with PostgreSQL 17, analysis/coverage, optional authenticated OWASP scan, and container build.
- `scripts`: reproducible bounded load and stopped-H2 backup/restore checks.

## Deliberately excluded

- Generated Maven output (`target/`).
- Runtime databases and lock files (`data/`).
- IDE metadata (`.idea/`).
- Résumés, cover letters, rendering output, and unrelated document-editing scripts.
- Local caches, logs, and operating-system metadata.
- Git metadata; the retained engineering evolution is documented in `docs/ENGINEERING_CHANGELOG.md` without invented commits.

## Git history limitation

Git tracking began on 2026-08-19 after the initial prototype had already been developed. The baseline commit represents an imported snapshot, not the original greenfield implementation history. Subsequent commits preserve actual review and refinement activity. Git metadata is not copied into this clean submission directory.

## Verification status

The selected source was verified with `mvn clean verify -Ddependency-check.skip=true`: 13 tests passed, including PostgreSQL 17 migration/lifecycle coverage; Checkstyle reported zero violations; SpotBugs reported zero findings after narrow reviewed exclusions; and JaCoCo thresholds passed. The Java 21 container build, local Trivy high/critical scan, bounded redirect load test, and stopped-H2 cold restore check also passed.

OWASP Dependency-Check is configured in the default `verify` lifecycle with a CVSS 7 failure threshold. A completed vulnerability result is not claimed because the first NVD bootstrap requires `NVD_API_KEY` or an internal mirror for practical completion.
