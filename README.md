<div align="center">

# ⚡ Distributed Order Execution & Settlement Engine

**Event-driven microservices platform built with Java 21 & Spring Boot 3.4 — implementing Orchestrated Sagas, Transactional Outbox, Idempotent Consumers, and Concurrency-Safe Inventory Locking.**

[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.1-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Apache Kafka](https://img.shields.io/badge/Kafka-3.8%20(KRaft)-231F20?logo=apachekafka&logoColor=white)](https://kafka.apache.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Redis](https://img.shields.io/badge/Redis-7-DC382D?logo=redis&logoColor=white)](https://redis.io/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)
[![Terraform](https://img.shields.io/badge/Terraform-AWS%20EC2-7B42BC?logo=terraform&logoColor=white)](https://www.terraform.io/)

[Architecture Diagrams](docs/ARCHITECTURE_FLOW.md) • [Interactive Visualizer](docs/architecture-visualizer.html)

</div>

---

## 🏗️ Architecture

Each microservice owns an isolated PostgreSQL 16 database (**Database-per-Service**). State changes and outbox events are committed in a single ACID transaction, polled by `outbox-relay` via `FOR UPDATE SKIP LOCKED`, and published to Apache Kafka (KRaft) to drive the **Order Saga**.

```mermaid
flowchart LR
    Client["Client (RS256 JWT)"] -->|HTTP :8080| GW["api-gateway"]
    GW -->|/api/v1/orders/**| OS["order-service :8081\n(Saga Orchestrator)"]
    GW -->|/api/v1/inventory/**| IS["inventory-service :8082\n(Stock Engine)"]

    OS -->|ACID Tx| ODB[("orders_db")]
    IS -->|ACID Tx| IDB[("inventory_db")]
    PS["payment-service :8083\n(Settlement)"] -->|ACID Tx| PDB[("payments_db")]

    ODB -.->|Poll PENDING| Relay["outbox-relay"]
    IDB -.->|Poll PENDING| Relay
    PDB -.->|Poll PENDING| Relay

    Relay -->|Publish| Kafka["Apache Kafka (KRaft)\norder.commands · inventory.events · payment.events"]
    Kafka -->|Consume| OS
    Kafka -->|Consume| IS
    Kafka -->|Consume| PS
```

---

## 🧩 Modules

| Module | Port | Responsibility |
| :--- | :---: | :--- |
| **`api-gateway`** | `8080` | Spring Cloud Gateway edge router & RS256 JWT validation |
| **`order-service`** | `8081` | Order lifecycle API & `OrderSagaOrchestrator` (`PENDING` → `INVENTORY_RESERVED` → `CONFIRMED` / `CANCELLED`) |
| **`inventory-service`** | `8082` | SKU stock management, reservation holds (`RESERVED` → `COMMITTED` / `RELEASED`), & locking benchmarks |
| **`payment-service`** | `8083` | Kafka command consumer for payment authorization & failure events |
| **`outbox-relay`** | — | Polls `outbox_events` across all 3 DBs every `500ms` using `FOR UPDATE SKIP LOCKED` |
| **`common-contracts`** | — | Shared Kafka topic/DTO contracts, RFC 9457 `GlobalExceptionHandler`, & JWT/BOLA security utilities |

---

## ✨ Core Engineering Patterns

- **Orchestrated Saga with Compensation** — `OrderSagaOrchestrator` coordinates `ReserveInventoryCommand` → `AuthorizePaymentCommand` → `CommitInventoryCommand`, automatically issuing `ReleaseInventoryCommand` on payment failure.
- **Transactional Outbox** — Domain writes and `outbox_events` inserts share one `@Transactional` boundary, eliminating dual-write inconsistency between PostgreSQL and Kafka.
- **Idempotent Consumers** — Every Kafka handler checks and records `event_id` in `processed_events` inside the same database transaction to safely handle at-least-once delivery.
- **Deadlock-Safe Concurrency** — Multi-SKU reservations sort `skuId` deterministically before `SELECT ... FOR UPDATE`; includes both **Pessimistic** and **Optimistic (`@Version`)** locking strategies.
- **Zero-Trust Edge & BOLA Protection** — Stateless RS256 JWT verification, `@PreAuthorize` RBAC, and owner checks (`SecurityPrincipalUtils.assertOwnerOrAdmin`) against `jwt.subject`.

---

## 🔌 API Endpoints

All endpoints are routed through `api-gateway` (`http://localhost:8080`) and require a valid `Authorization: Bearer <JWT>` header.

| Method | Endpoint | Service | Description |
| :---: | :--- | :--- | :--- |
| `POST` | `/api/v1/orders` | `order-service` | Create order & initiate Saga (`201 Created`) |
| `GET` | `/api/v1/orders/{orderId}` | `order-service` | Fetch order status (owner or `ADMIN`) |
| `GET` | `/api/v1/orders/me` | `order-service` | Inspect authenticated JWT principal & roles |
| `POST` | `/api/v1/inventory/skus` | `inventory-service` | Create or restock SKU (`ADMIN`) |
| `GET` | `/api/v1/inventory/skus/{skuId}` | `inventory-service` | Query SKU stock levels |
| `POST` | `/api/v1/inventory/skus/{skuId}/reserve-benchmark` | `inventory-service` | Benchmark `PESSIMISTIC` vs `OPTIMISTIC` stock reservation |

---

## 🚀 Quick Start

### Prerequisites
- **Java 21**, **Maven 3.9+**, **Docker & Docker Compose**

### 1. Build all modules
```bash
mvn clean package -DskipTests
```

### 2. Configure environment & start the stack
Create a `.env` file in the repository root:
```env
POSTGRES_USER=postgres
POSTGRES_PASSWORD=postgres
GRAFANA_USER=admin
GRAFANA_PASSWORD=admin
DOCKERHUB_USERNAME=<your-dockerhub-username>
```

Launch PostgreSQL 16, Redis 7, Kafka (KRaft), Prometheus, Grafana, and all 5 services:
```bash
docker compose up -d
```

---

## 📊 Observability, CI/CD & Infra

- **Metrics & Dashboards**: Prometheus (`:9090`) scrapes `/actuator/prometheus` across services; Grafana (`:3000`) visualizes throughput, Saga latency, and JVM health.
- **CI/CD Pipeline**: [GitHub Actions](.github/workflows/ci-cd.yml) runs `mvn clean test`, builds/pushes Docker images on `main`, and deploys to AWS EC2.
- **Infrastructure as Code**: AWS EC2 provisioning defined in [`infra/terraform/`](infra/terraform/main.tf).
