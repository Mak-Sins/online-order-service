# Design

## Context

The Online Order Service repository has no runtime code yet. The platform repository owns the version 1 order schema and fixtures, plus a PostgreSQL `online_orders` database and `online_service` role. See `proposal.md` for motivation and `specs/online-order-processing/spec.md` for observable behavior.

## Goals / Non-Goals

**Goals:**

- Keep the service independently buildable and deployable while consuming the platform-owned contract and database.
- Make payload comparison deterministic and handle PostgreSQL uniqueness races without leaking server errors.
- Provide repeatable PostgreSQL-backed tests and a non-root Java 21 container.

**Non-Goals:**

- Consume RabbitMQ messages; the Router owns broker consumption and dispatch.
- Add the In-Store Order Service, platform Compose application entries, order-status endpoints, or business functions such as pricing and payment.
- Add Redis, Prometheus/Grafana, or graceful-shutdown behavior deferred by the master MVP plan.

## Decisions

### Spring Boot application and build

Use Java 21 with a Spring Boot release compatible with that runtime, Spring MVC, Jakarta validation, Actuator, Jackson, Maven, and the Maven Wrapper. Maven is the default assumption because this greenfield repository has no build-system choice to preserve. Keep HTTP handling and persistence in the service repo; the platform repository remains a separate integration dependency.

### Contract validation and compatibility

At runtime, validate JSON syntax, required version 1 fields and types, `schemaVersion == 1`, and `orderType == ONLINE`. Preserve the platform schema's permissive treatment of additional properties. Do not copy the canonical JSON Schema into this repository. Contract compatibility tests read the canonical schema and valid/invalid fixtures from the sibling `food-ordering-platform` checkout, using a documented `FOOD_ORDERING_PLATFORM_DIR` override and failing with a clear setup error if those files are unavailable.

### Persistence and migrations

Use PostgreSQL with Flyway migrations and JDBC-based persistence. A single `orders` table stores `order_id` as UUID with a named `UNIQUE` constraint, `order_type`, `submitted_at`, the complete JSON payload as JSONB, its SHA-256 hash, and a creation timestamp. JDBC is preferred over an ORM here because transaction boundaries and PostgreSQL constraint errors must be handled explicitly. Configure the service from `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`; the platform integration maps its `online_orders` database and `online_service` credentials into these settings.

### Canonical payload equivalence

Hash the entire parsed request, not the raw request bytes or a DTO that could omit accepted fields. Canonical serialization recursively sorts object keys, emits compact JSON, preserves array order and scalar values, and encodes the result as UTF-8 before computing SHA-256. Store the canonical hash alongside the JSONB payload. This makes object-key ordering and insignificant whitespace irrelevant while preserving meaningful payload differences.

### Concurrent duplicate handling

Attempt a new insert within a transaction. If PostgreSQL reports SQLSTATE `23505` for the `order_id` constraint, allow that transaction to roll back before loading the existing row in a fresh transaction. Compare the stored hash with the request hash: return `200 OK` for equivalent content and `409 Conflict` otherwise. Do not translate unrelated constraint or database errors into idempotent success; database failures remain server errors so the Router can apply its transient-failure policy.

### Readiness and container

Expose Spring Boot Actuator readiness at `/actuator/health/readiness` and include PostgreSQL availability in the readiness result. Package the application with a multi-stage Java 21 build and runtime image, run it as a non-root user, and keep credentials out of the image. The platform Compose repository will later provide the application container's orchestration health check.

### Test strategy

Use unit tests for validation and canonicalization, and PostgreSQL integration tests with Testcontainers for persistence, SQLSTATE handling, and simultaneous requests. Run contract compatibility tests against the platform schema and fixtures rather than copying them. The service README will document the required sibling checkout and how to override its path.

## Risks / Trade-offs

- **Contract tests depend on another repository** -> Require the platform checkout at the documented sibling path or through `FOOD_ORDERING_PLATFORM_DIR`; fail clearly rather than silently skipping compatibility checks.
- **Canonicalization drift can change duplicate semantics** -> Keep one deterministic canonicalization routine and test property-order/whitespace equivalence, array-order differences, and conflicting values.
- **A uniqueness exception leaves its transaction unusable** -> Resolve the duplicate only after rollback, using a fresh transaction to read the committed row.
- **A local PostgreSQL container does not provide production availability guarantees** -> Keep database ownership isolated and treat deployment topology and capacity as later operational decisions.

## Migration Plan

This is a new service with no existing order data. Create the schema with Flyway before serving requests, then run the service against the platform's isolated Online database. Roll back by stopping or replacing the service image; do not automatically drop the orders table or stored data during application rollback.
