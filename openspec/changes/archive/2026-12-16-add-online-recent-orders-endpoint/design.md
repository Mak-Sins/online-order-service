# Design

## Context

See `proposal.md` for motivation and `specs/online-order-processing/spec.md` for the behavior contract. The service uses Spring MVC, `JdbcTemplate`, and Flyway. Its `orders` table stores order identifiers, type, submission time, and the complete order as JSONB. The existing controller handles submissions only. The platform Compose file already publishes the Online Order Service on `127.0.0.1:8081`.

## Goals / Non-Goals

**Goals:**

- Return a bounded, deterministic summary without selecting or serializing the complete stored payload.
- Keep the read path independent of submission idempotency, outbox publishing, and persistence metrics.
- Preserve compatibility with persisted version 1 and version 2 orders.

**Non-Goals:**

- Add order mutation, status tracking, filtering, or pagination.
- Change order submission behavior, Docker Compose bindings, or database credentials.
- Create a production or publicly hosted API for recent orders.

## Decisions

- **Add a dedicated query service and response record.** Keep `OrderController` responsible for routing and delegate the GET operation to a focused read service rather than mixing reads into `OrderSubmissionService`. Serialize only `orderId`, `orderType`, `submittedAt`, `productIds`, and non-null `fulfillmentType`.
- **Project fields in the database query.** Select the indexed order columns and extract `productId` values and optional `fulfillmentType` from JSONB in PostgreSQL. Do not fetch the complete `payload` or `payload_sha256` for the endpoint. Return product IDs in item order.
- **Bound and order the query in PostgreSQL.** Use `ORDER BY submitted_at DESC, order_id ASC LIMIT 30`; add a Flyway migration creating a B-tree index on `(submitted_at DESC, order_id ASC)`. This keeps the result bounded and aligns the index with the requested ordering.
- **Keep the endpoint temporary and local.** Mark it temporary/local-development-only in the service README. The platform Compose file already binds the service host port to loopback, so no Compose change is needed.
- **Test at controller and persistence boundaries.** Extend `OrderControllerTests` to assert the GET response projection and read-only routing. Extend `OrderPersistenceIntegrationTests` with seeded records for descending timestamps, deterministic ties, the 30-row limit, product-ID projection, version 1 omission and version 2 inclusion of fulfillment type, and unchanged persisted state. Extend `OrderSchemaMigrationTests` to verify the new index exists.

## Risks / Trade-offs

- **[Risk] An unbounded or mismatched query can become expensive as order history grows** → Apply the limit in SQL and add the matching ordering index.
- **[Risk] Returning complete JSONB could disclose order details not needed by the dashboard** → Project only required values in SQL and assert the response has no payload fields.
- **[Risk] Version 1 rows lack `fulfillmentType`** → Omit that response field when the stored value is absent and cover it in integration tests.
- **[Risk] A temporary endpoint could be mistaken for a supported public API** → Document its temporary local purpose and retain loopback-only host publishing.

## Migration Plan

Apply an additive Flyway migration that creates the recent-order index; no data backfill is required. Deploying the code and migration is backward-compatible with existing rows. To retire the dashboard, remove the endpoint, query service, index migration only through the repository's normal migration policy, and the README notice.
