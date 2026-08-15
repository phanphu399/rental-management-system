# ADR-0006: AI as an Optional Adapter/Port

Status: Accepted
Date: 2026-08-15

## Context

AI features (natural-language queries, consumption analysis, anomaly detection) are desired, but the core rental-management system must remain fully functional if the AI service is unavailable or slow. AI must never be able to corrupt business data.

## Decision

Implement AI inside the modular monolith behind port interfaces (`NaturalLanguageInterpreterPort`, `NaturalLanguageExplainerPort`, `ConsumptionAnalyzerPort`, `AnomalyDetectorPort`). Default providers are deterministic (SQL/stats/templates). An optional LLM adapter is enabled only behind a feature flag (`app.ai.provider=none|llm`). AI is read-only in V1: it executes only whitelisted intents through the normal authorization-scoped read services and never touches SQL or writes business data. LLM output is treated as suggestion, not authoritative data.

## Consequences

- Core system has zero dependency on AI; failures fall back to deterministic providers.
- Adding an LLM later is confined to the `ai` module; no changes to domain modules.
- Data isolation is preserved because AI uses the same `AccessPolicy`-scoped read path as the UI.
- AI cannot modify contracts, invoices, payments, readings, tenants, rooms, or buildings.