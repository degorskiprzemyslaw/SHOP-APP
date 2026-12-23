# Shop Platform

An event-driven order processing platform built from three Spring Boot microservices that communicate
through Apache Kafka. It is a portfolio project that shows backend skills in Java: microservices,
asynchronous messaging, relational and document databases, and the patterns that keep data consistent in
a distributed system (saga, transactional outbox, idempotent consumers, dead letter topics).

A customer places an order. The order is confirmed or rejected depending on the stock, the stock is reserved
(and returned when the order is cancelled), and the customer gets a notification. The services never call each
other: they exchange events.

An Angular frontend lets you browse the products, place an order and watch the saga change its status, and
has a small admin page for products and stock.

## Contents

1. [Architecture](#architecture)
2. [Services and API](#services-and-api)
3. [Frontend](#frontend)
4. [Events](#events)
5. [Consistency patterns](#consistency-patterns)
6. [Tech stack](#tech-stack)
7. [Getting started](#getting-started)
8. [Trying it out](#trying-it-out)
9. [Tests](#tests)
10. [Inspecting the system](#inspecting-the-system)
11. [Project structure](#project-structure)
12. [Key design decisions](#key-design-decisions)
13. [Scope and known limitations](#scope-and-known-limitations)

## Architecture

Every service owns its database (database per service) and never reads another service's data.
Clients talk to the services over REST, the services talk to each other only through Kafka events.

```mermaid
flowchart LR
    Client([Client]) -->|REST| OS[order-service<br/>:8081]
    Client -->|REST| IS[inventory-service<br/>:8083]
    Client -->|REST| NS[notification-service<br/>:8084]

    OS -->|orders.created<br/>orders.cancelled| K{{Apache Kafka}}
    K -->|orders.created<br/>orders.cancelled| IS
    IS -->|inventory.reserved<br/>inventory.rejected| K
    K -->|inventory.reserved<br/>inventory.rejected| OS
    OS -->|orders.status-changed| K
    K -->|orders.status-changed| NS

    OS --- PG1[(PostgreSQL<br/>orders_db)]
    IS --- PG2[(PostgreSQL<br/>inventory_db)]
    NS --- MG[(MongoDB<br/>notifications)]
```

| Topic | Producer | Consumer |
|---|---|---|
| `orders.created` | order-service | inventory-service |
| `orders.cancelled` | order-service | inventory-service |
| `inventory.reserved` | inventory-service | order-service |
| `inventory.rejected` | inventory-service | order-service |
| `orders.status-changed` | order-service | notification-service |

Every source topic has a dead letter topic (`<topic>.DLT`) for messages that cannot be processed.

### Order lifecycle

Only the `Order` entity changes the status and it checks that the transition is allowed.

```mermaid
stateDiagram-v2
    [*] --> PENDING: POST /api/orders
    PENDING --> CONFIRMED: inventory.reserved
    PENDING --> REJECTED: inventory.rejected
    PENDING --> CANCELLED: cancel
    CONFIRMED --> CANCELLED: cancel
    REJECTED --> [*]
    CANCELLED --> [*]
```

`REJECTED` means that the system could not fulfil the order (no stock, unknown product).
`CANCELLED` means that the customer gave it up. Inventory can never cancel an order, it can only
confirm it or reject it.

### Saga: placing an order

The saga is based on choreography: there is no central orchestrator, every service reacts to events and
publishes its own.

```mermaid
sequenceDiagram
    participant C as Client
    participant O as order-service
    participant K as Kafka
    participant I as inventory-service
    participant N as notification-service

    C->>O: POST /api/orders
    O->>O: save Order (PENDING) + outbox row (one transaction)
    O-->>C: 202 Accepted
    O->>K: orders.created
    K->>I: orders.created
    alt enough stock
        I->>I: reserve stock + outbox row (one transaction)
        I->>K: inventory.reserved
        K->>O: inventory.reserved
        O->>O: status CONFIRMED
    else not enough stock or unknown product
        I->>K: inventory.rejected
        K->>O: inventory.rejected
        O->>O: status REJECTED
    end
    O->>K: orders.status-changed
    K->>N: orders.status-changed
    N->>N: store the notification (MongoDB)
```

The reservation is all-or-nothing: if any item of the order cannot be reserved, nothing is reserved.

### Saga: cancelling an order (compensating action)

```mermaid
sequenceDiagram
    participant C as Client
    participant O as order-service
    participant K as Kafka
    participant I as inventory-service
    participant N as notification-service

    C->>O: POST /api/orders/{id}/cancel
    O->>O: status CANCELLED + two outbox rows (one transaction)
    O-->>C: 200 OK
    O->>K: orders.cancelled
    K->>I: orders.cancelled
    I->>I: reservation RELEASED, stock returned
    O->>K: orders.status-changed
    K->>N: orders.status-changed
    N->>N: store the notification
```

Releasing a reservation is idempotent: the stock is returned only when the reservation really changed
to `RELEASED`, so a repeated cancellation event cannot return it twice.

### Saga: a cancellation that overtakes the reservation

Kafka guarantees the order of messages only inside one topic and partition. A cancellation sent to
`orders.cancelled` can therefore be processed before the `orders.created` of the same order:

```mermaid
sequenceDiagram
    participant O as order-service
    participant K as Kafka
    participant I as inventory-service

    O->>K: orders.created
    O->>O: customer cancels, status CANCELLED
    O->>K: orders.cancelled
    K->>I: orders.cancelled
    Note over I: no reservation yet, ignored
    K->>I: orders.created
    I->>I: reserve stock
    I->>K: inventory.reserved
    K->>O: inventory.reserved
    Note over O: the order is already CANCELLED,<br/>the status is not changed
    O->>K: orders.cancelled (published again)
    K->>I: orders.cancelled
    I->>I: release the reservation, stock returned
```

This way a reservation made for a cancelled order is always released in the end.

### Inside one service: the transactional outbox

```mermaid
flowchart LR
    A[Request or Kafka event] --> B
    subgraph TX [one database transaction]
        B[change the business state] --> C[insert a row into outbox_event]
    end
    C --> D[(service database)]
    E[OutboxPublisher<br/>every second] -->|reads unsent rows| D
    E -->|sends and waits for the ack| F{{Kafka}}
    E -->|marks the row as published| D
```

## Services and API

All list endpoints are paged (`page`, `size`, `sort` parameters, default page size 20, maximum 100) and
return `{"content": [...], "page": {"size", "number", "totalElements", "totalPages"}}`.
Errors use the RFC 9457 `application/problem+json` format:

| Code | When |
|---|---|
| 400 | Validation failed. The body has an `errors` object with a message per field |
| 404 | The requested resource does not exist |
| 409 | The operation is not allowed in the current state (e.g. cancelling a rejected order) |
| 500 | Unexpected error. Details are logged, the client gets a generic message |

Each service describes its API with OpenAPI (generated by springdoc-openapi from the controllers and DTOs).
The description is served at `/v3/api-docs` and can be explored and called in Swagger UI at
`/swagger-ui.html`.

### order-service (port 8081, PostgreSQL `orders_db`)

Accepts orders, keeps their status, starts the saga and finishes it when inventory answers.
Publishes `orders.created`, `orders.cancelled`, `orders.status-changed`. Consumes `inventory.reserved`
and `inventory.rejected`.

| Method and path | Description | Success |
|---|---|---|
| `POST /api/orders` | Place an order. It starts as `PENDING` and is processed asynchronously | 202 + `Location` |
| `GET /api/orders/{id}` | One order with its items and current status | 200 |
| `GET /api/orders` | Order summaries (no items), newest first. Optional `customerId` returns only the orders of that customer | 200 |
| `POST /api/orders/{id}/cancel` | Cancel a `PENDING` or `CONFIRMED` order | 200 |

With `customerId`, a customer without orders (or one that does not exist) gets an empty page, not an error:
the service keeps no list of customers.

Request:

```json
{
  "customerId": "customer-1",
  "currency": "PLN",
  "items": [
    { "productId": "3fa85f64-5717-4562-b3fc-2c963f66afa6", "quantity": 2, "unitPrice": 349.00 }
  ]
}
```

Response (the order is accepted, the final status comes later):

```json
{
  "id": "0b0c6e0e-6f0a-4a77-9c0e-6b5c3c1f2a11",
  "customerId": "customer-1",
  "status": "PENDING",
  "totalAmount": 698.00,
  "currency": "PLN",
  "items": [
    { "productId": "3fa85f64-5717-4562-b3fc-2c963f66afa6", "quantity": 2, "unitPrice": 349.00 }
  ],
  "createdAt": "2026-12-12T12:00:00Z",
  "updatedAt": "2026-12-12T12:00:00Z"
}
```

Validation error (400):

```json
{
  "title": "Validation failed",
  "status": 400,
  "detail": "Request validation failed",
  "errors": { "customerId": "must not be blank", "items": "must not be empty" }
}
```

### inventory-service (port 8083, PostgreSQL `inventory_db`)

Stock levels and reservations. Reservations are created and released from Kafka events, not through REST.
Consumes `orders.created` and `orders.cancelled`, publishes `inventory.reserved` and `inventory.rejected`.
Two sample products are inserted by Flyway migrations (V2 adds them, V5 adds their prices).

| Method and path | Description | Success |
|---|---|---|
| `GET /api/products` | Products with their price and available stock, sorted by name | 200 |
| `GET /api/products/{id}` | One product | 200 |
| `POST /api/products` | Create a product with a price and an initial stock | 201 + `Location` |
| `PUT /api/products/{id}/stock` | Set the available stock to an absolute value (manual correction) | 200 |

`price` is the unit price in the shop currency, with at most two decimal places. `stock` is the number of
units available for new reservations: a reservation decreases it, a release increases it.

| Sample product | Id | Price | Stock |
|---|---|---|---|
| Mechanical keyboard | `3fa85f64-5717-4562-b3fc-2c963f66afa6` | 349.00 | 100 |
| USB-C cable | `7c9e6679-7425-40de-944b-e07fc1f90ae7` | 29.99 | 5 |

### notification-service (port 8084, MongoDB `notifications`)

History of notifications for customers. Consumes `orders.status-changed`, stores a notification per event
and "sends" it through the `NotificationSender` interface (the current implementation writes to the log, a
real e-mail or SMS sender could replace it). It publishes nothing, so it has no outbox.

| Method and path | Description | Success |
|---|---|---|
| `GET /api/notifications?customerId=...` | Notifications of one customer, newest first. `customerId` is required (400 without it) | 200 |

```json
{
  "content": [
    {
      "id": "675aa1d2c3b4a5f6e7d8c9b0",
      "orderId": "0b0c6e0e-6f0a-4a77-9c0e-6b5c3c1f2a11",
      "customerId": "customer-1",
      "type": "CONFIRMED",
      "message": "Your order has been confirmed.",
      "createdAt": "2026-12-12T12:00:02Z"
    }
  ],
  "page": { "size": 20, "number": 0, "totalElements": 1, "totalPages": 1 }
}
```

An unknown customer gets an empty page, not an error: the service has no list of customers, so it cannot
tell a customer without notifications from a customer that does not exist.

The notification texts are generated from the status. A status the service does not know (e.g. added to
order-service later) gets a generic text, so a new status never breaks the consumer.

Why MongoDB here: notifications are written once, read by one key, and have no relations or shared
transactions. Today they have a fixed shape, so PostgreSQL would work too. Choosing a document database
shows polyglot persistence and fits better when channels with different fields (e-mail, SMS, push) appear.

## Frontend

A single-page application in Angular (`frontend/`), with Angular Material for the UI.

| Page | What it does |
|---|---|
| Products | Paged list of products with price and stock, adding to the cart |
| Cart | Changing quantities and placing the order (checkout form with validation) |
| Order details | Polls the order every second until the saga confirms or rejects it, cancelling |
| Orders | Orders of a customer, paged |
| Notifications | Notifications of a customer, with links to the orders |
| Admin | Creating products and correcting the stock |

How it is built:

- Standalone components, signals for state, lazy-loaded routes, reactive forms
- An HTTP interceptor shows a global loading bar, another one reports unreachable services and server errors
- The TypeScript types of the requests and responses are generated from the OpenAPI descriptions of the
  services (`npm run generate:api` with the services running), so a change in a DTO shows up as a compile error
- Tests with Vitest: services with a mocked HTTP backend, components and the checkout flow

During development, `npm start` (in `frontend/`) serves the app at http://localhost:4200 and forwards `/api`
calls to the services (`proxy.conf.json`). In Docker Compose the production build is served by nginx at
http://localhost:8080, which forwards `/api` calls to the services running on the host.

## Events

All events are JSON with the same envelope:

```json
{
  "eventId": "6f1d5c0e-...",
  "eventType": "OrderStatusChanged",
  "version": 1,
  "occurredAt": "2026-12-12T12:00:01Z",
  "orderId": "0b0c6e0e-...",
  "payload": { "customerId": "customer-1", "status": "CONFIRMED" }
}
```

- `eventId` identifies the **event** (every event has a different one). It is used to recognise duplicates.
- `orderId` identifies the **order** (the same in all events of the order). It is also the Kafka message key,
  so the events of one order go to the same partition and keep their order.
- `version` is the version of the payload schema. New fields are optional, consumers ignore the fields they
  do not know, a breaking change would mean `version: 2`.
- Every service has its own copy of the event classes. The contract is the JSON, not a shared Java library,
  so the services stay independent of each other's releases.

Payloads: `orders.created` has `customerId`, `totalAmount`, `currency` and `items` (`productId`, `quantity`,
`unitPrice`); `inventory.reserved` has `reservationId`; `inventory.rejected` has `reason`;
`orders.status-changed` has `customerId` and `status`. All topics have 3 partitions.

## Consistency patterns

There is no shared transaction between services, so consistency comes from several patterns that work together.

- **Transactional outbox** (order-service, inventory-service). A state change and the event about it are saved
  in one database transaction (table `outbox_event`). A scheduled publisher sends the unsent rows to Kafka
  every second (`FOR UPDATE SKIP LOCKED`, batches of 100) and marks them as published. This removes the
  "saved in the database but never sent to Kafka" problem.
- **At-least-once delivery and idempotent consumers.** The outbox guarantees delivery at the cost of possible
  duplicates. A consumer skips an event it has already processed: the PostgreSQL services keep a
  `processed_event` table written in the same transaction as the change, notification-service uses a unique
  index on `eventId` (writing one document is atomic, so no transaction is needed).
- **Optimistic locking** (`@Version` on `Product` and `Reservation`). Concurrent changes of the same row do
  not lose updates: the losing transaction is rolled back and retried.
- **Compensating action.** Undoing a step (releasing a reservation) is a separate operation triggered by an event.
- **Retry and dead letter topics.** A failing message is retried 3 times (after 1 s, 2 s and 4 s), then it is
  moved to `<topic>.DLT` and processing continues, so one bad message does not block the partition. Errors that a
  retry cannot fix (a broken message) go to the dead letter topic immediately.

## Tech stack

- Java 21, Spring Boot 3.5, Maven (multi-module)
- Spring Data JPA / Hibernate, Flyway, PostgreSQL 16
- Spring Data MongoDB, MongoDB 7
- Apache Kafka (KRaft mode, no ZooKeeper), Spring for Apache Kafka
- MapStruct (compile-time mapping of entities to DTOs and events), Lombok (limited to getters, constructors
  and loggers)
- Bean Validation, Spring Boot Actuator
- springdoc-openapi (OpenAPI description and Swagger UI for every service)
- JUnit 5, Mockito, AssertJ, Testcontainers, Awaitility
- Docker Compose for the local infrastructure and the frontend
- Angular 22, Angular Material, RxJS, Vitest, nginx (frontend)

## Getting started

Prerequisites: JDK 21, Maven 3.9+, Docker. Node.js is needed only to work on the frontend outside Docker.

### 1. Start the infrastructure

```bash
docker compose up -d
docker compose ps        # wait until Kafka and the databases are healthy
```

This starts Kafka, Kafka UI, two PostgreSQL databases, MongoDB, Adminer (a web client for PostgreSQL) and the
frontend. The first start builds the frontend image, which takes a minute or two.

### 2. Build

```bash
mvn clean verify -DskipITs     # builds everything and runs the unit and integration tests of each service
```

(see [Tests](#tests) for the other options, including the end-to-end test)

### 3. Run the services

From IntelliJ run `OrderServiceApplication`, `InventoryServiceApplication` and
`NotificationServiceApplication`, or from the command line, each in its own terminal:

```bash
mvn -pl order-service spring-boot:run
mvn -pl inventory-service spring-boot:run
mvn -pl notification-service spring-boot:run
```

A service is ready when `http://localhost:<port>/actuator/health` returns `{"status":"UP"}`.
The topics are created automatically at startup.

### 4. Open the shop

Open http://localhost:8080. The frontend needs the services from step 3; until they are up, its pages show
that a service is not responding.

After a change in the frontend, rebuild its image:

```bash
docker compose up -d --build frontend
```

To work on the frontend with live reload instead:

```bash
cd frontend
npm ci
npm start                # http://localhost:4200
```

### Addresses

| Component | Address |
|---|---|
| Frontend | http://localhost:8080 (Docker), http://localhost:4200 (`npm start`) |
| order-service | http://localhost:8081 |
| inventory-service | http://localhost:8083 |
| notification-service | http://localhost:8084 |
| Swagger UI | http://localhost:8081/swagger-ui.html, http://localhost:8083/swagger-ui.html, http://localhost:8084/swagger-ui.html |
| Kafka UI | http://localhost:8090 |
| Adminer (PostgreSQL) | http://localhost:8082 |
| Kafka (from the host) | `localhost:9092` |
| PostgreSQL orders | `localhost:5433`, db `orders_db`, user and password `orders` |
| PostgreSQL inventory | `localhost:5434`, db `inventory_db`, user and password `inventory` |
| MongoDB | `localhost:27017`, db `notifications`, user and password `notifications` |

The credentials are for local development only.

### Stopping

```bash
docker compose down        # stop and remove the containers
docker compose down -v     # also delete the data (a clean start)
```

## Trying it out

Ready-made requests (IntelliJ HTTP client format) are in `order-service/requests/orders.http`,
`inventory-service/requests/inventory.http` and `notification-service/requests/notifications.http`.
Every endpoint can also be called from Swagger UI (see [Addresses](#addresses)). The same flow with `curl`:

```bash
# 1. Place an order. The answer is 202 Accepted with status PENDING
curl -i -X POST http://localhost:8081/api/orders -H 'Content-Type: application/json' -d '{
  "customerId": "customer-1",
  "currency": "PLN",
  "items": [
    { "productId": "3fa85f64-5717-4562-b3fc-2c963f66afa6", "quantity": 2, "unitPrice": 349.00 }
  ]
}'

# 2. After a moment the order is CONFIRMED and the stock went down from 100 to 98
curl http://localhost:8081/api/orders/<orderId>
curl http://localhost:8083/api/products

# 3. The customer has a notification
curl "http://localhost:8084/api/notifications?customerId=customer-1"

# 4. Cancel the order: the stock comes back and a second notification (CANCELLED) appears
curl -X POST http://localhost:8081/api/orders/<orderId>/cancel
curl "http://localhost:8084/api/notifications?customerId=customer-1"
```

Other cases worth trying:

- **Not enough stock:** order 10 USB-C cables (only 5 are available). The order ends as `REJECTED`, the stock
  does not change and the customer gets a `REJECTED` notification.
- **Cancelling twice:** the second `cancel` returns 409 and the stock is not returned again.
- **Invalid request:** an empty `customerId` or an empty `items` list returns 400 with the `errors` object.
- **Resilience:** stop inventory-service and place an order. It stays `PENDING`, the message waits in Kafka,
  and the order is confirmed after inventory-service starts again.

## Tests

```bash
mvn clean verify                     # everything: unit, integration and end-to-end tests
mvn clean verify -DskipITs           # without the end-to-end test (the slowest one)
mvn clean package -DskipTests        # build the jars without any tests
mvn test -Dtest='!*IntegrationTest' -Dsurefire.failIfNoSpecifiedTests=false
                                     # only the fast unit tests, no Docker needed
mvn -pl inventory-service verify     # tests of one service
mvn -pl order-service test -Dtest=OrderTest   # one test class
```

The test suite has three levels:

- **Unit tests** cover the domain rules (status transitions, reservation and release), services and listeners
  with mocks, mappers, the outbox and its publisher, and the controllers (`@WebMvcTest`).
- **Integration tests** (one per service, named `*IntegrationTest`, Testcontainers) run a whole service
  against real PostgreSQL or MongoDB and Kafka: an event comes in, the state changes, an event goes out.
  They also check duplicate delivery, cancellation and a broken message ending in the dead letter topic.
- **End-to-end test** (module `e2e-tests`, class `ShopEndToEndIT`) tests the platform from the outside. After
  the jars are built, it starts PostgreSQL (two databases), MongoDB and Kafka in containers and the three
  services as separate processes (`java -jar`), then plays the scenarios using only the REST APIs: a
  confirmed order, a rejected order (no stock, unknown product), cancellation, cancelling twice, notifications
  separated per customer, and validation errors.

Integration and end-to-end tests need Docker and are skipped when it is not available. The end-to-end test
runs in the `integration-test` phase (Maven Failsafe), after the jars are built, so it is part of
`mvn verify` but not of `mvn test`. To run only it:

```bash
mvn clean package -DskipTests
mvn verify -pl e2e-tests
```

The logs of the services started by the end-to-end test are in `e2e-tests/target/e2e-logs/`. If the test
fails, start there. A typical failure is a service that does not start (the error shows the last lines of
its log) or a missing jar (run `mvn package` first).

The frontend tests run with Vitest:

```bash
cd frontend
npm test
```

## Inspecting the system

**Logs.** Every service writes to the console (the Run window in IntelliJ). Useful lines: `partitions assigned`
(the consumer has joined its group), `Notification for customer ...` (a notification was "sent"),
`already processed, skipping` (a duplicate was ignored).

**Kafka UI** (http://localhost:8090). *Topics* shows the messages of every topic (key, partition, offset,
JSON), and the `.DLT` topics with the reason of the failure in the message headers. *Consumers* shows the
consumer groups (`order-service`, `inventory-service`, `notification-service`) and their lag, which is 0 when
everything is processed. You can also produce a message by hand, e.g. to check how a duplicate or a broken
message is handled.

**PostgreSQL** (Adminer at http://localhost:8082, or `psql`):

```bash
docker exec -it shop-orders-db psql -U orders -d orders_db
docker exec -it shop-inventory-db psql -U inventory -d inventory_db
```

```sql
select id, status from orders;
select event_type, topic, published_at from outbox_event;   -- published_at is NULL until the row is sent
select order_id, status from reservations;                  -- in inventory_db
select name, price, stock from products;                    -- in inventory_db
```

**MongoDB** (`mongosh`, or MongoDB Compass with `mongodb://notifications:notifications@localhost:27017/?authSource=admin`):

```bash
docker exec -it shop-notifications-db mongosh -u notifications -p notifications --authenticationDatabase admin
```

```js
use notifications
db.notifications.find({ customerId: "customer-1" }).sort({ createdAt: -1 })
db.notifications.getIndexes()     // _id_, eventId_1 (unique), customer_created
```

## Project structure

```
shop-platform
├── pom.xml                  parent POM (versions, shared dependencies)
├── docker-compose.yml       local infrastructure and the frontend
├── order-service            orders, start and end of the saga, outbox
├── inventory-service        products, reservations, outbox
├── notification-service     notification history in MongoDB
├── e2e-tests                end-to-end test: the built services run as processes next to containers
└── frontend                 Angular application, served by nginx in Docker
```

The services have the same layout of packages (here for order-service):

```
pl.przemekdegorski.shop.order
├── domain       entities and business rules, domain exceptions
├── repository   Spring Data interfaces
├── service      transactions and application logic
├── api          REST controllers and error handling (dto, mapper)
├── messaging    event contract, topic names, listeners, retry and DLT configuration
├── outbox       saving events to the outbox and publishing them to Kafka
└── config       OpenAPI description of the service
```

Dependencies point one way: `api` → `service` → `domain`. The `domain` package knows nothing about HTTP or
Kafka, and HTTP status codes are assigned only in `api`. MapStruct maps entities to DTOs and events but never
creates or changes entities, which have no setters.

## Key design decisions

| Decision | Reason |
|---|---|
| Kafka instead of RabbitMQ | An event log with partitions and offsets, it shows at-least-once delivery and ordering |
| Database per service | Loose coupling, independent schemas and deployment |
| PostgreSQL and MongoDB | Transactional data in PostgreSQL, documents in MongoDB (polyglot persistence) |
| Choreography saga | Few services and one flow, no need for an orchestrator |
| Outbox instead of `send()` inside a transaction | The state change and its event are saved atomically |
| Message key = `orderId` | The events of one order keep their order inside a topic |
| Event envelope with `eventType` and `version` | The contract can evolve without breaking consumers |
| Event classes copied into each service | The contract is JSON, a shared library would couple the releases |
| Status changes only through methods of `Order` | One place with the transition rules, easy to test |
| `Product.stock` = units available now | No summing of reservations on every query, consistency kept by `@Version` |
| All-or-nothing reservation | No half-changed state and a single rejection reason |
| Retry 1 s / 2 s / 4 s, then a dead letter topic | A bad message does not block the partition |
| Unique index for idempotency in MongoDB | Writing one document is atomic, no transaction needed |
| `auto-index-creation: true` in notification-service | Spring Boot does not create declared indexes otherwise, and the idempotency relies on one |
| Notification is stored first, then sent | A crash can lose one notification but never send the same one twice |
| `ProblemDetail` (RFC 9457) for errors | A standard format, no internal details in 500 responses |
| Flyway and Hibernate `validate` | A versioned schema in the repository, a mismatch is detected at startup |
| End-to-end test with services as separate processes | The services have files with the same names (`application.yml`, `db/migration`), so they cannot share one classpath, and separate processes match a real deployment |

## Scope and known limitations

This project is a demonstration, so some things are deliberately simple or out of scope:

- There is no authentication or authorization. `customerId` is plain text supplied by the client, so anyone
  who knows a customer id can list that customer's orders and notifications, and the admin page is open to
  everyone.
- The unit price of an order item is supplied by the client. order-service does not check it against the
  product price kept by inventory-service, so the example requests use an arbitrary price.
- The reason of a rejection is published in `inventory.rejected` and logged by order-service, but it is not
  stored in the order or shown in the notification.
- Notification delivery is simulated (the notification is stored and logged). A real channel would need a
  delivery status and retries.
- A notification's `createdAt` is the time it was stored, not the time of the event, so after retries it reflects
  the order of processing.
- Messages in the dead letter topics are not reprocessed automatically.
- The `processed_event` tables are not cleaned (published outbox rows are).
- The sample products come from a migration, which a real system would not do.
- Kafka runs as a single broker with one replica (local environment), and the lists use offset pagination, which
  slows down on very large data sets.
- The end-to-end test does not cover the race between a cancellation and a reservation. That case is covered
  by the tests of the individual services.

Possible next steps: payments as a fourth service plugged into the same flow (a failed payment would reuse the
compensating action that releases the reservation), passing the rejection reason to the order and the
notification, a gateway with authentication (JWT), running the services in Docker Compose, metrics and
tracing.
