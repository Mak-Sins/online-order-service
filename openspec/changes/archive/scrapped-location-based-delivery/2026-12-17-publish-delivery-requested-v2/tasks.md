# Tasks

## 1. V3 Order Validation

- [ ] 1.1 Accept valid V3 ONLINE DELIVERY orders and reject V2 DELIVERY orders after cutover while preserving V1 behavior; add controller/validator tests for valid fixtures, invalid locations, and no persistence on rejection.

## 2. Versioned Transactional Outbox

- [ ] 2.1 Create a stable `DeliveryRequested` V2 event atomically for V3 deliveries and publish it on `delivery.requested.v2`; add persistence/publisher tests for event fields, replay idempotency, broker confirmation, and the versioned route.
