# HirrApp — Enterprise Smart Recruitment & Microservices Platform

[![Java Version](https://img.shields.io/badge/Java-21%20LTS-blue.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4%20%2F%204.1-green.svg)](https://spring.io/projects/spring-boot)
[![Build Status](https://img.shields.io/badge/Microservices%20Build-25%2F25%20Passing-brightgreen.svg)]()
[![Architecture](https://img.shields.io/badge/Architecture-Strangler%20Microservices-orange.svg)]()
[![License](https://img.shields.io/badge/License-Proprietary-red.svg)]()

**HirrApp** is an enterprise-scale recruitment platform designed to rival leading global platforms (such as LinkedIn and Naukri) in core talent acquisition capabilities. It provides high-concurrency candidate discovery, intelligent job matching, dynamic application pipelines, commercial subscriptions, and event-driven notifications.

The application uses a **Hybrid Strangler Fig Architecture**, transitioning from a robust modular Spring Boot monolith toward autonomous microservices coordinated through an Edge API Gateway and secured via time-bound cryptographic HMAC signatures.

---

## Architecture Blueprint

```mermaid
graph TD
    subgraph Clients [Client Layer]
        Browser["Web Clients (HTML5 / Vanilla JS)"]
        Mobile["Mobile / Third-Party Apps"]
        Webhooks["Payment Gateways (Razorpay / Stripe)"]
    end

    subgraph Edge [Edge Perimeter]
        Gateway["HirrApp Edge API Gateway (:8080)<br/>• Dynamic Catch-All Route Dispatcher<br/>• Ingress Header Sanitization<br/>• External /internal/** Route Block (403)<br/>• Structured 502 Upstream Failure Mapping"]
    end

    subgraph Services [Autonomous Microservices]
        BillingService["Billing & Subscriptions (:8083)<br/>• Commercial Tiers (Free ₹1, Premium ₹5, Pro ₹15)<br/>• Webhook Cryptographic Verification (HMAC)<br/>• Idempotent Deduplication Ledger"]
        NotificationService["Notification Delivery (:8082)<br/>• Multi-Channel Async Alerts<br/>• Email Templates & Dispatch Logs<br/>• Tenant-Filtered Queries"]
    end

    subgraph Core [Platform Kernel]
        CoreBackend["Core Platform Monolith (:8081)<br/>• Identity & Access Management (IAM)<br/>• Company & Tenant Governance<br/>• Job Postings & Dynamic Form Engine<br/>• Candidate Profiles & Resume Storage<br/>• Application Lifecycle & Kanban Pipeline<br/>• Interview Scheduling & Calendar Sync"]
    end

    subgraph Persistence [Data Tier]
        PostgresDev["PostgreSQL 16 (:5432) - Protected Dev DB"]
        PostgresCI["PostgreSQL 16 (:5433) - Isolated CI Service Container"]
        RedisCluster["Redis 7 (:6379) - Distributed Cache"]
    end

    Clients -->|HTTP / HTTPS| Gateway
    Gateway -->|/api/v1/billing/**| BillingService
    Gateway -->|/api/v1/notifications/**| NotificationService
    Gateway -->|/api/**| CoreBackend

    BillingService -.->|HMAC-SHA256 Signed| NotificationService
    CoreBackend -.->|HMAC-SHA256 Signed| NotificationService
    CoreBackend -.->|HMAC-SHA256 Signed| BillingService

    BillingService --> PostgresDev
    NotificationService --> PostgresDev
    CoreBackend --> PostgresDev
    CoreBackend --> RedisCluster
```

---

## Service Registry & Port Allocations

| Service Name | Port | Base Path | Core Responsibilities |
|---|---|---|---|
| **hyrrapp-gateway** | `8080` | `/api/**` | Public ingress, dynamic routing, header sanitization, circuit breaking |
| **hyrrapp (Core Backend)** | `8081` | `/api/v1/**` | Recruitment platform kernel, IAM, jobs, candidate profiles, pipelines |
| **hyrrapp-notification-service** | `8082` | `/api/v1/notifications/**` | Multi-channel notification delivery, email templates, tenant logs |
| **hyrrapp-billing-service** | `8083` | `/api/v1/billing/**` | Subscriptions, plans (Free ₹1, Premium ₹5, Pro ₹15), payment webhooks |
| **PostgreSQL (Local Dev)** | `5432` | N/A | Developer database instance (`HyrrApp`) — strictly protected |
| **PostgreSQL (Isolated CI)** | `5433` | N/A | Isolated CI container running the 43 PostgreSQL verification suite |
| **Redis Cache** | `6379` | N/A | Distributed caching, session store, tenant quota rate limits |

---

## Key Features & Enterprise Invariants

* **Commercial Pricing Invariants**: Strictly enforced plan rates: **Free (₹1)**, **Premium (₹5)**, and **Pro (₹15)**.
* **Payment Webhook Authenticity & Deduplication**: Payment webhooks require cryptographic HMAC-SHA256 signature verification and freshness window checking; replay attacks are rejected via atomic idempotency keys.
* **Cryptographic Inter-Service Security**: Internal service-to-service communication uses time-bound **HMAC-SHA256** request signatures with a **5-minute replay window** and constant-time validation (`MessageDigest.isEqual`).
* **Multi-Tenant Isolation**: Verified at every service boundary. Mismatched tenant contexts return HTTP `403 Forbidden` (`Cross-tenant access blocked`).
* **Database Single-Writer Principle**: Strict data ownership per service boundary; lost updates prevented on high-concurrency counters via atomic SQL increments and optimistic locking.

---

## Quick Start & Local Development

### Prerequisites
* **Java 21 LTS** (`java -version`)
* **Apache Maven 3.9+** (or embedded wrapper `.\mvnw.cmd`)
* **Node.js v20+** (for frontend smoke tests)
* **PostgreSQL 16** running on port `5432`

### Build & Run Tests
```powershell
# 1. Run Microservices Reactor Suite (25/25 Tests Passing)
.\mvnw.cmd clean test -f services/pom.xml

# 2. Run Core Backend Baseline Suite (3/3 Tests Passing)
.\mvnw.cmd test -Dtest=BuildArchitectureBaselineTest

# 3. Package Standalone Fat JARs
.\mvnw.cmd package -DskipTests -f services/pom.xml
.\mvnw.cmd package -DskipTests
```

### Running Services Concurrently
Start each service in a dedicated terminal:
```powershell
# Terminal 1: Edge Gateway (Port 8080)
cd services/hyrrapp-gateway; ..\..\mvnw.cmd spring-boot:run

# Terminal 2: Notification Service (Port 8082)
cd services/hyrrapp-notification-service; ..\..\mvnw.cmd spring-boot:run

# Terminal 3: Billing Service (Port 8083)
cd services/hyrrapp-billing-service; ..\..\mvnw.cmd spring-boot:run

# Terminal 4: Core Monolithic Backend (Port 8081)
.\mvnw.cmd spring-boot:run
```

### Health Check Verification
```powershell
curl http://localhost:8080/actuator/health    # Gateway: UP
curl http://localhost:8082/actuator/health    # Notification: UP
curl http://localhost:8083/actuator/health    # Billing: UP
curl http://localhost:8081/actuator/health    # Core Backend: UP
```

---

## Central Documentation Index

Detailed architectural specifications, API contracts, deployment runbooks, and security standards reside in [`docs/`](docs/):

* **[Master Documentation Index](docs/README.md)**: Central catalog of all technical specifications.
* **Architecture**:
  * [System Overview & Microservices Blueprint](docs/architecture/system-overview.md)
  * [Database Architecture & Single-Writer Ownership](docs/architecture/database-architecture.md)
* **API Specifications**:
  * [Enterprise API Standards & Response Envelopes](docs/api/api-standards.md)
  * [Edge Gateway Routing & Dispatcher](docs/api/gateway-routing.md)
* **Security & Governance**:
  * [Security Architecture & Inter-Service Trust](docs/security/security-architecture.md)
* **Services**:
  * [Edge API Gateway Guide](docs/services/api-gateway.md)
  * [Core Backend Platform Guide](docs/services/core-backend.md)
  * [Billing & Subscriptions Service Guide](docs/services/billing-service.md)
  * [Notification & Delivery Service Guide](docs/services/notification-service.md)
* **Operations & CI/CD**:
  * [Local Development Guide](docs/operations/local-development.md)
  * [Continuous Integration & GitHub Actions Pipeline](docs/operations/ci-cd-pipeline.md)
* **Testing**:
  * [Enterprise Testing Strategy & Quality Assurance](docs/testing/testing-strategy.md)
* **Domain Subsystems**:
  * [Candidate & Company Profiles](docs/profiles/)
  * [Subscription Platform Architecture](docs/subscription/)
  * [Recommendation & Matching Engine](docs/recommendation-engine/)
  * [Calendar & Scheduling Engine](docs/calendar/)
  * [Integrations & Outbound Webhooks](docs/integrations/)
