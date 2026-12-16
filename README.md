# Online Order Service

The Online Order Service accepts version 1 online orders over HTTP. The canonical contract and fixtures are maintained by the sibling `food-ordering-platform` repository in `contracts/`.

## Submit an order

```http
POST /api/v1/orders
Content-Type: application/json
```

Example request:

```json
{
  "schemaVersion": 1,
  "orderId": "11111111-1111-4111-8111-111111111111",
  "orderType": "ONLINE",
  "submittedAt": "2026-12-02T10:00:00Z",
  "items": [
    {
      "productId": "burger",
      "quantity": 2
    }
  ]
}
```

Requests must conform to the platform's version 1 order schema at `../food-ordering-platform/contracts/order-v1.schema.json`. `orderType` must be `ONLINE`; `IN_STORE` orders belong to the In-Store Order Service. The schema allows additional properties.

Malformed JSON, unsupported schema versions, and missing or invalid contract fields are rejected before submission. The platform contract fixtures cover valid online and in-store orders and invalid order examples.

## Responses

| Status | Meaning |
| --- | --- |
| `201 Created` | A new valid order was persisted. Returned only after its transaction commits. |
| `200 OK` | An order with the same `orderId` and equivalent JSON content was already stored. Object key order and insignificant whitespace do not affect equivalence. |
| `400 Bad Request` | The request is malformed or invalid, uses an unsupported schema version, or is not an `ONLINE` order. |
| `409 Conflict` | The `orderId` is already stored with different order content. |

New orders are persisted transactionally. Equivalent replays return `200`, and conflicting reuse of an `orderId` returns `409`. PostgreSQL integration tests verify these outcomes and that a new order is committed before `201` is returned.

Database failures remain server errors and are not converted to successful acknowledgements; the Router should treat transient server failures as retryable.

## Recent orders (temporary local-development endpoint)

`GET /api/v1/orders/recent` is a temporary, read-only endpoint for the local operations dashboard. It is not a supported public API and must not be exposed on a publicly reachable host interface.

The endpoint returns a JSON array containing up to 30 orders, ordered by `submittedAt` descending and `orderId` ascending for ties. Each summary contains:

- `orderId`: order UUID
- `orderType`: order type
- `submittedAt`: submission timestamp
- `productIds`: product IDs in the order's item order
- `fulfillmentType`: present when the stored order includes it; omitted otherwise

Example response:

```json
[
  {
    "orderId": "11111111-1111-4111-8111-111111111111",
    "orderType": "ONLINE",
    "submittedAt": "2026-12-02T10:00:00Z",
    "productIds": ["burger", "fries"],
    "fulfillmentType": "DELIVERY"
  }
]
```

In the platform's `compose.yaml`, the service is published as `127.0.0.1:8081:8080`, restricting host access to loopback. Keep that host binding loopback-only when running locally; do not change it to a public interface.

## Run with Docker

Build the image from this repository:

```text
docker build -t online-order-service:local .
```

The runtime image uses Java 21 and runs as UID/GID `10001`, not as root. Start the container with database settings supplied through environment variables:

```text
docker run --rm -p 8080:8080 --env SPRING_DATASOURCE_URL --env SPRING_DATASOURCE_USERNAME --env SPRING_DATASOURCE_PASSWORD online-order-service:local
```

Set these variables in the environment where Docker runs the command. The JDBC URL must use a hostname and port reachable from inside the container. For a PostgreSQL port published on the host, `jdbc:postgresql://host.docker.internal:5433/online_orders` is an example URL; on a Docker network, use the database container's network name and port instead. Keep credentials outside the image and source control.

Check readiness after the database is available:

```text
curl http://localhost:8080/actuator/health/readiness
```

## Metrics

The service exposes Prometheus-format metrics through Actuator:

```text
curl http://localhost:8080/actuator/prometheus
```

In addition to Spring runtime, HTTP, and HikariCP connection-pool metrics, the service exports:

- `food_order_persistence_total` with bounded `order_type`, `outcome`, and `failure_category` labels. Outcomes include `created`, `equivalent_replay`, `conflict`, and `error`.
- `food_order_persistence_duration_seconds`, a histogram of persistence attempts by `order_type`.

Metric labels never include order IDs, product IDs, payload values, or raw exception messages. Only the `health` and `prometheus` Actuator endpoints are exposed.

## Run tests

The PostgreSQL integration tests use Testcontainers and require Docker to be running. Contract tests read the schema and fixtures from the sibling `food-ordering-platform` checkout. By default, the repository expects that checkout at `../food-ordering-platform`. To use another location, set `FOOD_ORDERING_PLATFORM_DIR` to the platform repository directory before running the Maven tests.
