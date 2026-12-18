# Complete Architecture & Scenario Flow Diagrams

This document provides visual flow diagrams covering **every component**, **every database table**, and **every execution scenario** (both currently implemented and planned) in the Distributed Order Execution & Settlement Engine.

---

## 1. Master System Architecture (All Components, Databases & Tables)

This diagram shows how HTTP requests, microservices, PostgreSQL tables, `outbox-relay`, Kafka topics, Redis, and Observability connect together.

```mermaid
flowchart TB
    Client["Client / Browser / k6\n(Authorization: Bearer JWT)"]

    subgraph Edge["Edge Layer"]
        GW["api-gateway :8080\n(Spring Cloud Gateway)\n- RS256 JWT Validation\n- Route /api/v1/orders/** -> 8081\n- Route /api/v1/inventory/** -> 8082"]
    end

    subgraph Services["Core Microservices"]
        OS["order-service :8081\n- OrderController & OrderService\n- OrderSagaOrchestrator\n- SagaEventsConsumer\n- OutboxService"]
        IS["inventory-service :8082\n- InventoryController & InventoryService\n- InventorySagaService\n- OrderCommandsConsumer"]
        PS["payment-service :8083\n- PaymentCommandsConsumer\n- PaymentSagaService"]
        Relay["outbox-relay (Worker)\n- OutboxPollingRelay (every 500ms)\n- SELECT ... FOR UPDATE SKIP LOCKED"]
    end

    subgraph Databases["PostgreSQL 16 (Database-per-Service)"]
        subgraph ODB["orders_db"]
            T_ORD["orders\n(order_id PK, customer_id, status,\ntotal_amount_cents, reservation_id,\npayment_id, payment_method_token,\nfailure_reason, version)"]
            T_OIT["order_items\n(id PK, order_id FK, sku_id,\nquantity, unit_price_cents)"]
            T_OOUT["outbox_events\n(event_id PK, aggregate_id, event_type,\ntopic, payload JSONB, status, retry_count)"]
            T_OPROC["processed_events\n(event_id PK, event_type, processed_at)"]
            T_IDEMP["idempotency_records [PENDING]\n(principal_id, idempotency_key PK,\nrequest_hash, response_status, response_body)"]
        end

        subgraph IDB["inventory_db"]
            T_INV["inventory_items\n(sku_id PK, total_quantity,\navailable_quantity, reserved_quantity,\nhold_ttl_seconds, version)"]
            T_RES["inventory_reservations\n(reservation_id PK, order_id UNIQUE,\nstatus, expires_at)"]
            T_RIT["inventory_reservation_items\n(id PK, reservation_id FK,\nsku_id FK, quantity)"]
            T_IOUT["outbox_events\n(event_id PK, aggregate_id, event_type,\ntopic, payload JSONB, status, retry_count)"]
            T_IPROC["processed_events\n(event_id PK, event_type, processed_at)"]
        end

        subgraph PDB["payments_db"]
            T_PAY["payments\n(payment_id PK, order_id UNIQUE,\ncustomer_id, amount_cents, currency,\nstatus, provider_reference, failure_reason)"]
            T_REF["payment_refunds [PENDING]\n(refund_id PK, payment_id FK,\namount_cents, reason, status)"]
            T_POUT["outbox_events\n(event_id PK, aggregate_id, event_type,\ntopic, payload JSONB, status, retry_count)"]
            T_PPROC["processed_events\n(event_id PK, event_type, processed_at)"]
        end
    end

    subgraph Messaging["Apache Kafka (KRaft Mode)"]
        K_CMD["Topic: order.commands\n(ReserveInventoryCommand,\nAuthorizePaymentCommand,\nCommitInventoryCommand,\nReleaseInventoryCommand)"]
        K_INV["Topic: inventory.events\n(InventoryReservedEvent,\nInventoryRejectedEvent)"]
        K_PAY["Topic: payment.events\n(PaymentAuthorizedEvent,\nPaymentFailedEvent)"]
        K_DLT["Topic: dead-letter.events [PENDING]\n(Poison / Max-Retry Outbox Events)"]
    end

    subgraph CacheAndObs["Cache & Observability"]
        Redis["Redis 7 (appendonly, noeviction)\n- Planned: Atomic Lua Stock Holds\n- Planned: Idempotency Cache"]
        Prom["Prometheus :9090\nScrapes /actuator/prometheus"]
        Graf["Grafana :3000\nDashboards & Alerts"]
    end

    Client -->|HTTP + JWT| GW
    GW -->|POST / GET orders| OS
    GW -->|POST / GET inventory| IS

    OS -->|ACID Tx| T_ORD
    OS -->|ACID Tx| T_OIT
    OS -->|ACID Tx| T_OOUT
    OS -->|Dedup Check| T_OPROC

    IS -->|FOR UPDATE / Version| T_INV
    IS -->|ACID Tx| T_RES
    IS -->|ACID Tx| T_RIT
    IS -->|ACID Tx| T_IOUT
    IS -->|Dedup Check| T_IPROC

    PS -->|ACID Tx| T_PAY
    PS -->|ACID Tx| T_POUT
    PS -->|Dedup Check| T_PPROC

    Relay -.->|1. Poll PENDING| T_OOUT
    Relay -.->|1. Poll PENDING| T_IOUT
    Relay -.->|1. Poll PENDING| T_POUT

    Relay -->|2. Publish key=orderId| K_CMD
    Relay -->|2. Publish key=orderId| K_INV
    Relay -->|2. Publish key=orderId| K_PAY
    Relay -.->|Planned DLT| K_DLT

    K_CMD -->|Consume| IS
    K_CMD -->|Consume| PS
    K_INV -->|Consume| OS
    K_PAY -->|Consume| OS

    IS -.->|Planned Fast-Path| Redis
    Prom -->|Scrape| GW
    Prom -->|Scrape| OS
    Prom -->|Scrape| IS
    Prom -->|Scrape| PS
    Graf -->|Query| Prom
```

---

## 2. Scenario 1: Happy Path (Order Confirmed & Stock Committed)

This sequence shows every table read/write from order creation to final inventory commit.

```mermaid
sequenceDiagram
    autonumber
    participant C as Customer
    participant GW as api-gateway
    participant OS as order-service
    participant ODB as orders_db
    participant R as outbox-relay
    participant K as Kafka
    participant IS as inventory-service
    participant IDB as inventory_db
    participant PS as payment-service
    participant PDB as payments_db

    Note over C,ODB: Step 1: Place Order (Local ACID Transaction)
    C->>GW: POST /api/v1/orders (JWT, items, currency)
    GW->>OS: Forward with JWT
    OS->>ODB: INSERT orders (status=PENDING) + INSERT order_items
    OS->>ODB: INSERT outbox_events (ReserveInventoryCommand, topic=order.commands, status=PENDING)
    OS-->>C: 201 Created (orderId, status=PENDING)

    Note over R,IDB: Step 2: Reserve Inventory
    R->>ODB: SELECT outbox_events WHERE status=PENDING FOR UPDATE SKIP LOCKED
    R->>K: Produce ReserveInventoryCommand -> order.commands (key=orderId)
    R->>ODB: UPDATE outbox_events SET status=PUBLISHED
    K->>IS: OrderCommandsConsumer receives ReserveInventoryCommand
    IS->>IDB: INSERT processed_events (eventId)
    IS->>IDB: SELECT inventory_items FOR UPDATE (sorted by sku_id)
    IS->>IDB: UPDATE inventory_items (available - qty, reserved + qty)
    IS->>IDB: INSERT inventory_reservations (status=RESERVED) + inventory_reservation_items
    IS->>IDB: INSERT outbox_events (InventoryReservedEvent, topic=inventory.events)

    Note over R,ODB: Step 3: Orchestrator Triggers Payment
    R->>IDB: Poll PENDING -> Publish InventoryReservedEvent -> inventory.events -> Mark PUBLISHED
    K->>OS: SagaEventsConsumer -> OrderSagaOrchestrator.onInventoryReserved()
    OS->>ODB: INSERT processed_events (eventId)
    OS->>ODB: UPDATE orders SET status=INVENTORY_RESERVED, reservation_id=res_xxx
    OS->>ODB: INSERT outbox_events (AuthorizePaymentCommand, topic=order.commands)

    Note over R,PDB: Step 4: Authorize Payment
    R->>ODB: Poll PENDING -> Publish AuthorizePaymentCommand -> order.commands -> Mark PUBLISHED
    K->>PS: PaymentCommandsConsumer -> PaymentSagaService.handleAuthorizePayment()
    PS->>PDB: INSERT processed_events (eventId)
    PS->>PDB: INSERT payments (status=AUTHORIZED, provider_reference=psp_xxx)
    PS->>PDB: INSERT outbox_events (PaymentAuthorizedEvent, topic=payment.events)

    Note over R,IDB: Step 5: Confirm Order & Commit Inventory
    R->>PDB: Poll PENDING -> Publish PaymentAuthorizedEvent -> payment.events -> Mark PUBLISHED
    K->>OS: SagaEventsConsumer -> OrderSagaOrchestrator.onPaymentAuthorized()
    OS->>ODB: INSERT processed_events (eventId)
    OS->>ODB: UPDATE orders SET status=CONFIRMED, payment_id=pay_xxx
    OS->>ODB: INSERT outbox_events (CommitInventoryCommand, topic=order.commands)

    R->>ODB: Poll PENDING -> Publish CommitInventoryCommand -> order.commands -> Mark PUBLISHED
    K->>IS: OrderCommandsConsumer -> InventorySagaService.handleCommit()
    IS->>IDB: INSERT processed_events (eventId)
    IS->>IDB: UPDATE inventory_items (reserved - qty, total - qty)
    IS->>IDB: UPDATE inventory_reservations SET status=COMMITTED
```

---

## 3. Scenario 2: Insufficient Stock (Early Saga Abort)

When `available_quantity < requested_quantity` (or SKU does not exist), inventory rejects the command before payment is ever attempted.

```mermaid
sequenceDiagram
    autonumber
    participant OS as order-service
    participant ODB as orders_db
    participant R as outbox-relay
    participant K as Kafka
    participant IS as inventory-service
    participant IDB as inventory_db

    R->>K: Publish ReserveInventoryCommand -> order.commands
    K->>IS: OrderCommandsConsumer -> handleReserve()
    IS->>IDB: INSERT processed_events (eventId)
    IS->>IDB: SELECT inventory_items FOR UPDATE
    Note over IS,IDB: available_quantity < qty (or SKU missing)
    IS->>IDB: INSERT outbox_events (InventoryRejectedEvent, reason=INSUFFICIENT_STOCK)
    R->>IDB: Poll PENDING -> Publish InventoryRejectedEvent -> inventory.events
    K->>OS: SagaEventsConsumer -> onInventoryRejected()
    OS->>ODB: INSERT processed_events (eventId)
    OS->>ODB: UPDATE orders SET status=CANCELLED, failure_reason=INSUFFICIENT_STOCK
```

---

## 4. Scenario 3: Payment Declined (Saga Compensation)

When payment fails (`pm_tok_decline` or `amountCents > 1_000_000`), `order-service` compensates by releasing the reserved stock so nothing stays locked.

```mermaid
sequenceDiagram
    autonumber
    participant OS as order-service
    participant ODB as orders_db
    participant R as outbox-relay
    participant K as Kafka
    participant PS as payment-service
    participant PDB as payments_db
    participant IS as inventory-service
    participant IDB as inventory_db

    R->>K: Publish AuthorizePaymentCommand -> order.commands
    K->>PS: PaymentCommandsConsumer -> handleAuthorizePayment()
    PS->>PDB: INSERT processed_events (eventId)
    PS->>PDB: INSERT payments (status=FAILED, failure_reason=CARD_DECLINED)
    PS->>PDB: INSERT outbox_events (PaymentFailedEvent, topic=payment.events)

    R->>PDB: Poll PENDING -> Publish PaymentFailedEvent -> payment.events
    K->>OS: SagaEventsConsumer -> onPaymentFailed()
    OS->>ODB: INSERT processed_events (eventId)
    OS->>ODB: UPDATE orders SET status=CANCELLED, failure_reason=CARD_DECLINED
    OS->>ODB: INSERT outbox_events (ReleaseInventoryCommand, topic=order.commands)

    R->>ODB: Poll PENDING -> Publish ReleaseInventoryCommand -> order.commands
    K->>IS: OrderCommandsConsumer -> handleRelease()
    IS->>IDB: INSERT processed_events (eventId)
    IS->>IDB: UPDATE inventory_items (reserved - qty, available + qty)
    IS->>IDB: UPDATE inventory_reservations SET status=RELEASED
```

---

## 5. Order & Reservation State Machines

### Order Lifecycle (`orders.status`)
```mermaid
stateDiagram-v2
    [*] --> PENDING: POST /api/v1/orders
    PENDING --> INVENTORY_RESERVED: InventoryReservedEvent
    PENDING --> CANCELLED: InventoryRejectedEvent
    INVENTORY_RESERVED --> CONFIRMED: PaymentAuthorizedEvent
    INVENTORY_RESERVED --> CANCELLED: PaymentFailedEvent (+ ReleaseInventoryCommand)
    INVENTORY_RESERVED --> CANCELLATION_PENDING: Planned POST /orders/{id}/cancel
    CONFIRMED --> CANCELLATION_PENDING: Planned POST /orders/{id}/cancel
    CANCELLATION_PENDING --> CANCELLED: Planned Release + Refund Complete
```

### Inventory Reservation Lifecycle (`inventory_reservations.status`)
```mermaid
stateDiagram-v2
    [*] --> RESERVED: ReserveInventoryCommand (available -= qty, reserved += qty)
    RESERVED --> COMMITTED: CommitInventoryCommand (reserved -= qty, total -= qty)
    RESERVED --> RELEASED: ReleaseInventoryCommand (reserved -= qty, available += qty)
    RESERVED --> EXPIRED: Planned TTL Sweep past expires_at (reserved -= qty, available += qty)
```

---

## 6. Scenario 4: Duplicate Kafka Delivery & Outbox Retry / Failure Flow

```mermaid
flowchart LR
    subgraph ConsumerDedup["Idempotent Kafka Consumer (All 3 Services)"]
        Msg["Kafka Message Arrives\n(eventId = UUID)"] --> Check{"processed_events\nexistsById(eventId)?"}
        Check -->|Yes| Ignore["Log & Return Immediately\n(Zero duplicate side effects)"]
        Check -->|No| SaveProc["INSERT INTO processed_events\n+ Execute Business Logic\n(Same @Transactional)"]
    end

    subgraph OutboxRelay["OutboxPollingRelay (outbox-relay)"]
        Poll["SELECT ... WHERE status = 'PENDING'\nFOR UPDATE SKIP LOCKED"] --> Send["KafkaTemplate.send(topic, orderId, payload)"]
        Send -->|Success| Pub["UPDATE outbox_events\nSET status = 'PUBLISHED', published_at = NOW()"]
        Send -->|Exception| Retry{"retry_count + 1 >= maxRetries (5)?"}
        Retry -->|No| Inc["retry_count + 1\nstatus stays PENDING"]
        Retry -->|Yes| Fail["status = 'FAILED'\n(Planned: Route to dead-letter.events)"]
    end
```

---

## 7. Scenario 5: Locking Benchmark (`POST /api/v1/inventory/skus/{skuId}/reserve-benchmark`)

```mermaid
flowchart TB
    Req["Concurrent Requests\nPOST /api/v1/inventory/skus/{skuId}/reserve-benchmark"] --> Mode{"mode query param?"}
    Mode -->|PESSIMISTIC| Pess["SELECT * FROM inventory_items\nWHERE sku_id = ? FOR UPDATE\n(Threads queue on DB row lock)"]
    Mode -->|OPTIMISTIC| Opt["SELECT * FROM inventory_items\n(No lock; reads version=N)\nUPDATE ... WHERE version=N"]
    Pess --> PessRes{"available >= qty?"}
    PessRes -->|Yes| Ok1["200 OK (Stock Reserved)"]
    PessRes -->|No| Conf1["409 Conflict (Insufficient Stock)"]
    Opt --> OptRes{"Another thread updated\nversion before commit?"}
    OptRes -->|No| Ok2["200 OK (version = N + 1)"]
    OptRes -->|Yes| Conf2["409 Conflict\n(OptimisticLockingFailureException)"]
```

---

## 8. Pending Roadmap Flows (Not Yet Implemented)

```mermaid
flowchart LR
    subgraph Idemp["1. Idempotency-Key Middleware"]
        R1["POST /api/v1/orders\nHeader: Idempotency-Key"] --> H1["SHA-256(method + path + body)"]
        H1 --> C1{"Key exists in\nidempotency_records / Redis?"}
        C1 -->|No| Exec["Execute Order + Save Response"]
        C1 -->|Yes, Same Hash| Cached["Return Cached Status & Body"]
        C1 -->|Yes, Diff Hash| Err409["409 Conflict\n(Payload Mismatch)"]
    end

    subgraph RedisFast["2. Redis Fast-Path & TTL Sweep"]
        Lua["Atomic Redis Lua Script\nCheck & Decrement Stock"] --> DBWrite["Durable PostgreSQL Update"]
        Sweep["@Scheduled Sweep\nexpires_at < NOW()"] --> Expire["Mark EXPIRED & Restore Stock"]
    end

    subgraph CancelRefund["3. Cancel & Refund Flow"]
        Cancel["POST /orders/{id}/cancel\n202 CANCELLATION_PENDING"] --> Rel["ReleaseInventoryCommand"]
        Cancel -->|If Paid| Ref["POST /payments/{id}/refund\nInsert payment_refunds"]
    end
```
