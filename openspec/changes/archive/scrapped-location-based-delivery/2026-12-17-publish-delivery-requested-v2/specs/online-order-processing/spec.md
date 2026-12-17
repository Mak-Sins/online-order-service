# Spec Delta

## MODIFIED Requirements

### Requirement: Service accepts only valid version 1 online orders
The service MUST expose `POST /api/v1/orders` and accept valid version 1 legacy online orders and valid version 3 ONLINE DELIVERY orders. After cutover, version 2 DELIVERY orders MUST be rejected because they have no simulated destination.

#### Scenario: Valid online order is accepted
- **WHEN** the service receives a new valid version 1 order with `orderType` set to `ONLINE`
- **THEN** it persists the order and returns `201 Created` only after the persistence transaction commits

#### Scenario: Valid version 3 online delivery is accepted
- **WHEN** the service receives a new valid version 3 ONLINE DELIVERY order with an allowed `simulatedLocation`
- **THEN** it persists the order and returns `201 Created` only after the persistence transaction commits

#### Scenario: In-store order is sent to the online service
- **WHEN** the service receives an otherwise valid order whose `orderType` is `IN_STORE`
- **THEN** it returns `400 Bad Request` and does not persist the order

#### Scenario: Version 2 online delivery is rejected after cutover
- **WHEN** the service receives a version 2 ONLINE DELIVERY order without `simulatedLocation`
- **THEN** it returns a non-retryable `4xx` response and does not persist the order

### Requirement: Invalid orders are rejected before persistence
The service MUST reject malformed JSON, unsupported schema versions, and orders that fail the supported shared contract with a non-retryable `4xx` response and no database write.

#### Scenario: Invalid contract fixture is submitted
- **WHEN** the service receives an order represented by an invalid platform contract fixture
- **THEN** it returns a non-retryable `4xx` response and creates no order row

#### Scenario: Unsupported schema version is submitted
- **WHEN** the service receives a syntactically valid order with an unsupported `schemaVersion`
- **THEN** it returns a non-retryable `4xx` response and creates no order row

#### Scenario: Malformed JSON is submitted
- **WHEN** the request body is not valid JSON
- **THEN** it returns a non-retryable `4xx` response and creates no order row

## ADDED Requirements

### Requirement: Version 3 deliveries publish a version 2 delivery event transactionally
The service MUST create a `DeliveryRequested` version 2 outbox event for each accepted version 3 delivery in the same persistence transaction as its order.

#### Scenario: New version 3 delivery creates one outbox event
- **WHEN** a new valid version 3 ONLINE DELIVERY order is committed
- **THEN** exactly one outbox event is committed with the same `orderId`, a stable UUID `eventId`, `eventVersion` 2, the order address, and `simulatedLocation`

#### Scenario: Equivalent order replay does not duplicate its event
- **WHEN** an equivalent version 3 delivery is submitted again with the same `orderId`
- **THEN** the service creates no second order or outbox event and retains the original event identity

#### Scenario: Version 2 delivery event is published on its versioned route
- **WHEN** a pending version 2 delivery event is published successfully
- **THEN** the service publishes it with the `delivery.requested.v2` routing key and marks the outbox row published only after broker confirmation
