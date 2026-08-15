# ADR-0004: JWT + Refresh Token Authentication

Status: Accepted
Date: 2026-08-15

## Context

We need stateless authentication that supports a multi-tenant SaaS model, horizontal scaling of stateless API servers, and per-session revocation. Session cookies would require sticky sessions or a session store; opaque tokens would require a lookup on every request.

## Decision

Use short-lived JWT access tokens (~15 min) for API authorization plus rotating refresh tokens (stored hashed in the database, revocable on logout/password change). Passwords hashed with BCrypt. Login rate limiting and lockout.

## Consequences

- Stateless access tokens → API servers scale horizontally without a shared session store.
- Refresh tokens enable revocation and limit the damage window of a stolen access token.
- No cookies → no CSRF; CORS is restricted to the frontend origin.
- Auth logic lives in a dedicated `security` module, replaced/extended in Phase 1.