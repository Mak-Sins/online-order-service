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
| `503 Service Unavailable` | The service cannot currently accept or persist the order; this is a retryable failure. |

### Current implementation status

Request validation and HTTP handling are implemented. The `201` response is verified with a mocked submission service; invalid requests are verified to return `400` without invoking submission. Persistence is not implemented yet, so valid submissions currently receive `503`. The `200` replay and `409` conflict responses describe the target API behavior and will become active with the persistence and idempotency implementation.

## Contract tests

Tests read the schema and fixtures from the sibling `food-ordering-platform` checkout. By default, the repository expects that checkout at `../food-ordering-platform`. To use another location, set `FOOD_ORDERING_PLATFORM_DIR` to the platform repository directory before running the Maven tests.
