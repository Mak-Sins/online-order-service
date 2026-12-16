# Proposal

## Why

The Online Order Service persists orders but currently exposes no read-only way to inspect recent submissions. A bounded summary endpoint will let the local operations dashboard show the newest online orders without returning complete order payloads.

## What Changes

- Add `GET /api/v1/orders/recent`, returning at most 30 persisted orders ordered by submission time descending, with `orderId` as the deterministic tie-breaker.
- Return only `orderId`, `orderType`, `submittedAt`, `productIds`, and `fulfillmentType` when present; extract product IDs from the stored order items.
- Add an index matching the recent-order query and focused controller, persistence, and migration tests.
- Document that the endpoint is temporary and intended only for local development.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `online-order-processing`: Add behavior for reading a bounded summary of recent persisted orders.

## Impact

Changes are limited to the Online Order Service controller/query path, a Flyway index migration, tests, and README documentation. The existing submission contract and deployment bindings are unchanged; the endpoint must not be exposed through a publicly bound host interface.
