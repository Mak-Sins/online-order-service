# Design

## Context

Orders and delivery outbox rows are committed in one PostgreSQL transaction. Equivalent replays re-run the idempotent outbox check; the publisher sends persistent messages and marks rows published only after RabbitMQ confirmation. The current publisher uses the V1 event route. See `proposal.md` and `specs/online-order-processing/spec.md`.

## Goals / Non-Goals

**Goals:**
- Keep order persistence, deduplication, and outbox creation atomic.
- Publish V2 delivery events only for V3 orders with valid simulated destinations.
- Make the cutover explicit so a V1 event cannot be stranded or consumed as if it had a destination.

**Non-Goals:**
- Changing the order endpoint, database schema for orders, or existing idempotency semantics.
- Keeping a legacy dispatch path for V2 delivery orders after cutover.

## Decisions

- Extend validation to retain existing V1 behavior, accept V3 ONLINE DELIVERY orders, and reject V2 ONLINE DELIVERY orders after cutover. A V2 payload has no destination; inferring one from street/house fields would create incorrect delivery data.
- Create the V2 event in the same transaction as the V3 order. Include the order ID, stable UUID event ID, event version/type, requested timestamp, unchanged address, and simulated location. Use a V2-specific deterministic event-ID namespace; equivalent retries retain the original outbox identity.
- Publish using `delivery.requested.v2` and corresponding V2 queue configuration. Preserve persistent delivery mode, publisher confirms/returns, and retryable failure behavior.
- Do not rewrite an existing V1 outbox row on replay. The cutover must drain existing V1 rows and broker queues before switching the publisher/consumer route; new delivery orders must be V3.

## Risks / Trade-offs

- [Risk] A V1 outbox row remains pending during cutover → Verify both service outboxes and the V1 RabbitMQ queue are drained before disabling V1 consumption.
- [Risk] A valid V2 order may be rejected after the cutover → Communicate that new delivery submissions require V3; retain V2 in-store pickup support in the In-Store service.
- [Risk] A publisher route mismatch can leave an outbox row pending → Keep publisher confirms and mandatory returns enabled and test the V2 exchange/queue binding.

## Migration Plan

Drain V1 outbox rows and V1 broker messages from both Order Services while the V1 Delivery consumer remains active. Deploy the V2 Delivery consumer and V2 publisher configuration, then enable V3 orders. On rollback, stop V3 generation, drain V2 messages, and only then restore the V1 route and consumer.
