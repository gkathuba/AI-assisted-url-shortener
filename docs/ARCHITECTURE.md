# Architecture and decisions

## Requirement normalization

The brief leaves traffic, tenancy, authentication, retention, and consistency targets unspecified. This prototype assumes a single Spring Boot deployment, modest traffic, public redirects, optional administrator protection, exact counts within one H2 database, and no promise of malicious-destination reputation screening.

Acceptance criteria: a caller can create a validated short link, safely replay creation, redirect while recording a click, inspect metadata and analytics, expire or delete a link, observe consistent errors and request IDs, and run all tests without third-party dependencies.

## Components and control flow

```text
Client -> Spring MVC -> validation/service -> Spring Data JPA -> H2
                                                    ^
                                               Flyway schema
                         |                    |
                         +-> rate limiter     +-> links + click events
Redirect response <------+
                         +-> @Async click capture -> JPA
```

- Controllers own HTTP translation; services own policy and transactions; JPA repositories own persistence.
- Flyway owns versioned schema creation; Hibernate runs in validation mode in both the packaged service and integration tests, so tests exercise the production migration rather than a generated schema.
- Bean Validation handles request shape, while `LinkService` applies destination and lifecycle rules.
- Actuator provides liveness/readiness and Spring's async executor decouples click writes from redirects.
- Database uniqueness constraints protect alias and idempotency races.
- A fixed 64-stripe in-process lock serializes identical idempotency keys through transaction commit, so concurrent same-instance retries replay successfully without unbounded per-key lock state. Database uniqueness remains the cross-instance safety boundary.

## Key decisions

1. **Java 21 and Spring Boot.** A familiar production stack provides validation, transactions, observability hooks, and test support; Maven resolves dependencies.
2. **Random eight-character aliases.** Roughly 48 bits from URL-safe randomness, with database uniqueness as the authoritative collision control. The service does not retry internally: the extremely unlikely random collision returns HTTP 409 and the caller may retry the create request, preferably with an idempotency key. Custom aliases are case-sensitive.
3. **302 redirects.** Destinations can be corrected operationally in a future version and clients should not cache permanently.
4. **Asynchronous analytics.** Redirect latency is not coupled to the insert. A process crash can lose a just-submitted event; a durable queue is the scale-out evolution.
5. **Soft deletion and HTTP 410.** Lifecycle remains auditable and callers distinguish inactive links from unknown routes.
6. **Privacy-minimized IP handling.** Only a truncated one-way hash is stored. In production, add a rotating secret salt and a retention policy.

## Scale-out evolution

Move link state to a replicated relational store, cache alias lookups at the edge, publish click events to a durable stream, aggregate into an analytical store, and use a distributed token-bucket limiter. Preserve the domain/API contracts so those are infrastructure changes rather than a rewrite. Define SLOs, backups, regional failover, and load/capacity tests before production.
