# Spec Delta

## ADDED Requirements

### Requirement: Service exposes bounded recent-order summaries
The service MUST expose a read-only `GET /api/v1/orders/recent` endpoint that returns a JSON array of at most 30 persisted online-order summaries.

#### Scenario: Recent orders are requested
- **WHEN** a client requests recent orders
- **THEN** the service returns orders ordered by `submittedAt` descending and `orderId` ascending as a deterministic tie-breaker

#### Scenario: Summary contains only dashboard fields
- **WHEN** the service returns a recent-order summary
- **THEN** each item contains only `orderId`, `orderType`, `submittedAt`, `productIds`, and `fulfillmentType` when present, and does not expose the submitted payload or its hash

#### Scenario: Version 1 order has no fulfillment type
- **WHEN** a stored order has no `fulfillmentType`
- **THEN** the summary omits that field

#### Scenario: Recent-order request is read-only
- **WHEN** a client requests recent orders
- **THEN** the service does not modify orders or create or update other records

### Requirement: Recent-order endpoint remains local-development-only
The endpoint MUST be documented as temporary and local-development-only, and MUST NOT be exposed through a publicly bound host interface.

#### Scenario: Endpoint is exposed by the local platform
- **WHEN** the platform publishes the service port on the host
- **THEN** the host binding is restricted to loopback
