# Tasks

## 1. Recent-Order Endpoint

- [ ] 1.1 Add a recent-order response record, query service, and `GET /api/v1/orders/recent` controller route; extend `OrderControllerTests` to verify the response shape, optional fulfillment field, and read-only routing, then run `mvnw.cmd -Dtest=OrderControllerTests test`.
- [ ] 1.2 Project the required fields from persisted JSONB, add the `(submitted_at DESC, order_id ASC)` Flyway index, and extend `OrderPersistenceIntegrationTests` and `OrderSchemaMigrationTests` to verify projection, ordering, the 30-row limit, version 1/2 fulfillment behavior, unchanged database state, and index creation; run both test classes with the Maven wrapper.
- [ ] 1.3 Update the service README to identify the endpoint as temporary and local-development-only, document its response fields and loopback exposure, and verify the documentation matches the implemented API and Compose binding.
