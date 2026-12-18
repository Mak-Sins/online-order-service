# Spec Delta

## ADDED Requirements

### Requirement: Recent online order summaries expose the delivery city when available
The recent-order endpoint MUST expose the non-empty delivery city from a persisted order's delivery address without returning the full order payload.

#### Scenario: Delivery order has a city
- **WHEN** a recent order contains a non-empty `deliveryAddress.city`
- **THEN** its summary includes that value as `city`

#### Scenario: Legacy or address-less order has no city
- **WHEN** a recent order has no usable delivery address city
- **THEN** its summary omits `city` and continues to include the existing summary fields

#### Scenario: City is returned without exposing the payload
- **WHEN** a recent order summary includes a city
- **THEN** the response does not include the full persisted payload or its hash
