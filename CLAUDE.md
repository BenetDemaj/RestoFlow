# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

This is a Maven project (Java 25, Spring Boot 4.1.0). Use the wrapper (`mvnw.cmd` on Windows, `./mvnw` elsewhere) — no need for a system Maven install.

```
mvnw.cmd clean package                          # build (skips tests, per Dockerfile convention)
mvnw.cmd spring-boot:run                        # run locally against localhost Postgres
mvnw.cmd test                                   # run the full test suite
mvnw.cmd test -Dtest=TaxCalculationTest          # run one test class
mvnw.cmd test -Dtest=TaxCalculationTest#methodName
```

**Local (non-Docker) prerequisites**, both required before `spring-boot:run` or `test` will work:
- A local Postgres reachable at `localhost:5432` with a `pulse` role/password `pulse` (see `application.properties`), and databases `pulse` (dev) and `pulse_test` (tests, see `application-test.properties`). Flyway applies migrations on startup.
- An RSA keypair at `src/main/resources/keys/private.pem` and `public.pem` (gitignored — not present on a fresh checkout, must be generated locally). A separate test keypair already lives in `src/test/resources/keys/`.
- Integration tests (`AbstractIntegrationTest` and subclasses) intentionally hit the real `pulse_test` database rather than Testcontainers or H2, because a meaningful amount of logic lives in Postgres itself (`ON CONFLICT`, partial indexes, jsonb, `BOOL_AND` aggregates) that H2 can't emulate. The `testcontainers` dependencies are present but currently unused because Docker Desktop doesn't talk to Testcontainers 1.21 in this environment — see the comment in `AbstractIntegrationTest` before assuming Testcontainers is wired up.

**Docker**: `docker compose up -d --build` builds the multi-stage `Dockerfile` and starts `postgres` + `app`. Requires a root-level `.env` (copy from `.env.example`, sets `DB_USER`/`DB_PASSWORD`) and a root-level `keys/private.pem` + `keys/public.pem` (separate from the `src/main/resources/keys/` pair used outside Docker — both are gitignored and must be populated manually). The app runs under the `docker` Spring profile (`application-docker.yml`).

## Architecture

Modular monolith. Each business domain is a top-level package under `src/main/java/com/pulse/` (`auth`, `tenants`, `users`, `menu`, `inventory`, `orders`, `payments`, `discounts`, `tax`, `tables`, `kitchen`, `suppliers`, `reports`), internally split into `api` / `domain` / `repository` / `service` (plus `config` where a module owns its own wiring, e.g. `auth`, `kitchen`). Cross-cutting code lives in `shared` (`shared/tenant`, `shared/security`, `shared/metrics`, `shared/api`).

### Multi-tenancy: Postgres RLS is the real boundary, not app-level filtering

Isolation is enforced at the database level (migration `V14__row_level_security.sql`), not just by remembering to filter on `tenant_id` in queries:

- Every table with a `tenant_id` column gets `ENABLE`/`FORCE ROW LEVEL SECURITY` and a policy comparing against `current_tenant_id()` (reads Postgres session GUC `app.tenant_id`). `FORCE` matters because the app's own DB role owns the tables and would otherwise bypass policies silently.
- `users`, `refresh_tokens`, and `login_attempts` are deliberately excluded — they're read *during* authentication, before a tenant is known. Their isolation is application-level instead (token hash lookups, tenant/userId-scoped queries).
- **Adding a new tenant-scoped table**: RLS is not automatic for future tables just because V14 ran once. A new migration must re-run the `ENABLE`/`FORCE`/`CREATE POLICY` pattern from V14 for the new table.

The plumbing that makes this work, request-scoped:
- `TenantFilter` (order `Integer.MAX_VALUE`, must run *after* Spring Security) reads the `tenant` claim off the authenticated JWT and puts it in `TenantContext` (a `ThreadLocal`; virtual threads make this safe per-request without needing `ScopedValue`).
- `TenantAwareDataSource` sets `app.tenant_id` via `set_config` on **every connection checkout** (not `SET LOCAL` inside a transaction) — because HikariCP hands connections out exclusively, this is the only point that reliably covers all use of that connection, including non-transactional reads. It always sets a value, including empty, so a pooled connection never leaks the previous request's tenant.
- For code with no HTTP request — `OutboxPublisher`'s `@Scheduled` job, anything similar — there is no JWT to read the tenant from, so it must wrap DB access in `TenantContext.runAs(tenantId, ...)` explicitly or RLS silently returns zero rows.
- **Gotcha for test/seed code**: `TenantContext` is only read when a connection is *acquired*, and Spring acquires the connection at the start of a `@Transactional` method. `TestDataBuilder` is deliberately *not* `@Transactional` — if it were, the connection would be grabbed before `TenantContext.set()` ran, and every insert would fail RLS's `WITH CHECK`.

### Auth and authorization

JWT (RSA keypair, `spring-boot-starter-oauth2-resource-server`), stateless (`SecurityConfig`), claims: `sub` (userId), `tenant`, `roles`, `locations`, `name`. `roles` is mapped to `ROLE_`-prefixed Spring authorities. Controllers get a typed view via the `@CurrentUser` parameter (`CurrentUserArgumentResolver`) rather than reading the `Jwt` principal directly.

WebSocket (STOMP over `/ws`, kitchen ticket screens) can't use header-based auth during the HTTP handshake (browsers don't send custom headers there), so the handshake is left open and `StompAuthInterceptor` does auth in two phases: token verification on the `CONNECT` frame, and a separate destination-vs-tenant/location check on every `SUBSCRIBE` (this second check is the one that actually prevents cross-tenant reads — a valid token alone doesn't limit which topic you can subscribe to).

### Order → kitchen: outbox, not direct dispatch

`OrderService` writes `OutboxEvent` rows in the same transaction as the order change. `OutboxPublisher` (`kitchen` module) polls every 500ms, dispatches via `TenantContext.runAs` (see above), and pushes to `/topic/kitchen/{locationId}` over STOMP. Failed dispatches aren't marked processed and are retried on the next poll. This exists so a crash between saving an order and notifying the kitchen can't silently lose the ticket.

### Other conventions

- Errors return RFC 7807 `ProblemDetail` via `GlobalExceptionHandler`, with a `type` URI under `https://pulse.dev/errors/<slug>` per exception kind — add new domain exceptions there rather than letting them fall through to a generic 500.
- Flyway migrations are sequential (`V<n>__description.sql` in `src/main/resources/db/migration`); there's no down-migration convention.
- `spring.threads.virtual.enabled=true` — this is why `TenantContext` can safely use a plain `ThreadLocal`.
- Metrics: percentile histograms (p50/p95/p99), not averages, on `http.server.requests` and the custom `pulse.order.send` timer (`application.properties`) — the stated reasoning is that averages hide the tail latency that actually matters to a waiter. `management.endpoints.web.exposure.include` is deliberately narrow (`health,info,metrics,prometheus`) since `env`/`heapdump` leak information.
- Non-obvious rationale in this codebase is commented in Albanian (e.g. `application.properties`, `TenantAwareDataSource`, `V14__row_level_security.sql`) — match that when adding a comment of similar weight in the same area.
