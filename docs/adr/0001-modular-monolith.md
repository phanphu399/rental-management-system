# ADR-0001: Modular Monolith

Status: Accepted
Date: 2026-08-15

## Context

The system must serve small landlords and property managers. It will grow over time (billing, payments, AI), but it is built by a small team and should remain simple to operate. We evaluated microservices, but the operational and architectural cost is high relative to the benefit at this scale.

## Decision

Build a single deployable Spring Boot application (a modular monolith) with clearly separated modules/features. No microservices, no Kubernetes, no message brokers in V1.

## Consequences

- One deployable, one database, local transactions — no distributed consistency problems for money operations.
- Module boundaries (package-by-feature) preserve the separation that would otherwise justify microservices.
- A bounded context (e.g., AI, notification) can be extracted into its own service later without rewriting the core domain.
- Growth is bounded by one process; acceptable for the target scale.