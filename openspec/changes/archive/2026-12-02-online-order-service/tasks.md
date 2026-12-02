# Tasks

## 1. Service Scaffold and Readiness

- [x] 1.1 Create the Java 21/Spring Boot Maven project and Maven Wrapper on the service's dedicated feature branch; verify `mvnw.cmd test` builds and the application context starts.
- [x] 1.2 Add environment-based PostgreSQL configuration and Actuator readiness that includes database availability; verify readiness is healthy with PostgreSQL available and not ready when the database is unavailable.

## 2. HTTP Contract and Validation

- [x] 2.1 Implement `POST /api/v1/orders` for version 1 `ONLINE` orders, rejecting malformed JSON, unsupported versions, invalid contract data, and `IN_STORE` orders before persistence; verify valid and invalid platform fixtures have the expected HTTP results and invalid requests create no row.
- [x] 2.2 Document the endpoint, request example, validation behavior, and `201`/`200`/`400`/`409` responses in the service README; verify the examples and response descriptions match endpoint tests.

## 3. Transactional Persistence and Idempotency

- [x] 3.1 Add a Flyway migration for the order table, JSONB payload, SHA-256 hash, and named unique constraint on `order_id`; verify the migration applies to PostgreSQL and duplicate IDs violate the intended constraint.
- [x] 3.2 Persist new orders transactionally and compare duplicate payloads using deterministic canonical JSON; verify PostgreSQL integration tests cover committed `201`, equivalent key-order/whitespace replay `200` with one row, and conflicting replay `409` with one row.

## 4. Concurrent Duplicate Handling

- [x] 4.1 Handle SQLSTATE `23505` from the `order_id` constraint only after the failed transaction rolls back, then load the winning row in a fresh transaction; verify simultaneous equivalent requests return one `201` and remaining `200` responses, while conflicting content returns `409` without a server error.

## 5. Container Packaging and Service Runbook

- [x] 5.1 Add a multi-stage Java 21 Dockerfile and `.dockerignore`, run the image as a non-root user, and document build/run configuration in the service README; verify the image builds, the container runs as non-root, and its readiness check passes against PostgreSQL.
- [x] 5.2 Run the container on the platform network using the `online_orders` database and `online_service` credentials; verify a valid online order is persisted and an equivalent replay does not add a row.
