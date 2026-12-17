# Proposal

## Why

Online Order Service currently accepts V1/V2 orders and creates location-free `DeliveryRequested` V1 events for V2 deliveries. Location-aware dispatch requires it to validate V3 deliveries and publish a V2 event from the same transactional outbox.

## What Changes

- Accept valid order V3 online deliveries with a supported `simulatedLocation`; reject V2 delivery submissions after cutover because they have no simulated destination.
- Preserve existing V1 behavior and transactional persistence/idempotency guarantees.
- Create a stable, idempotent `DeliveryRequested` V2 outbox event for V3 deliveries and publish it on the V2 routing key.
- Drain existing V1 outbox messages before switching the consumer topology to V2.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `online-order-processing`: extend accepted delivery input to V3 and define its V2 delivery-event publication and cutover behavior.

## Impact

Order validation, transactional outbox creation/publication, RabbitMQ routing configuration, and contract/persistence tests. The HTTP order endpoint and order ID idempotency behavior remain unchanged.
