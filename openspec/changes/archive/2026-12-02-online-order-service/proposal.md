# Proposal

## Why

The Online Order Service is the first runtime processor after the shared platform foundation. It needs to accept online orders reliably over HTTP and persist them so Router redelivery cannot create duplicates or silently change an existing order.

## What Changes

- Add a Java 21/Spring Boot service in this repository with `POST /api/v1/orders` for version 1 `ONLINE` orders.
- Validate the request against the shared platform contract, persist accepted orders in the service-owned PostgreSQL database, and define responses for creation, equivalent replay, conflicting replay, and invalid input.
- Enforce `orderId` uniqueness and canonical-payload idempotency, including concurrent duplicate requests.
- Add database migrations, readiness reporting, contract and persistence tests, a non-root container image, and service configuration documentation.
- Keep this work limited to the Online Order Service; it does not add Router, Client, In-Store Order Service, or platform orchestration behavior.

## Capabilities

### New Capabilities

- `online-order-processing`: Accept, validate, and durably persist Online orders with deterministic idempotency behavior.

### Modified Capabilities

None.

## Impact

This affects only the Online Order Service repository. It defines an internal HTTP API consumed by the Router, uses the platform-owned version 1 order contract and fixtures, and connects to the isolated `online_orders` PostgreSQL database using the `online_service` role. The implementation uses Java 21 and Spring Boot; it adds no RabbitMQ consumer because the Router owns broker consumption and HTTP dispatch.
