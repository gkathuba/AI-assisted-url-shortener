# Evidence index

This directory contains review evidence for the AI-assisted URL-shortener assignment.

- `AI_SESSION_LOG.md` retains contemporaneous prompts, AI proposals, engineer decisions, resulting artifacts, and validation beginning with session AI-014.
- `REQUIREMENT_TRACEABILITY.md` maps assignment requirements to engineering decisions, implementation artifacts, and validation.
- `validation/build-summary.txt` records the reproducible Maven quality-gate result.
- `validation/test-summary.txt` records the automated test totals and scope.
- `validation/smoke-test.txt` records the previously completed HTTP lifecycle verification and points to the detailed release record.
- `validation/load-test.txt` retains the redirect-path load results.
- `validation/backup-restore.txt` retains the stopped-database recovery check.
- `validation/container-scan.txt` retains the local image-scan summary.

Earlier sessions in `../AI_USAGE_EVIDENCE.md` are classified as reconstructed or retained verbatim. Git began with an imported baseline on 2026-08-19; no history is backdated or invented. Evidence excludes credentials, customer data, production data, and private model reasoning.
