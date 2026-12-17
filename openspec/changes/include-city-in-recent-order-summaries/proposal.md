# Proposal

## Why

Recent order summaries omit the delivery city even though versioned order payloads may contain it under `deliveryAddress.city`. Exposing that small field lets the local dashboard show an order's city without returning the full persisted payload.

## What Changes

- Add an optional `city` field to the existing recent-order summary response.
- Populate it from the stored delivery address when a non-empty city is available; leave it absent for legacy or address-less orders.
- Preserve the existing endpoint's ordering, result limit, read-only behavior, and payload privacy.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `online-order-processing`: Extend the recent-order summary contract with an optional delivery city.

## Impact

Updates the recent-order projection and response DTO in the Online Order Service, with focused controller and persistence-query tests. No order write path, database schema, or public order-submission contract changes. The dashboard UI change depends on this response field being available.
