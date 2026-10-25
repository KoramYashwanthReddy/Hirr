# System Architecture & Technical Blueprint

## 1. Executive Summary

**HirrApp** is an enterprise-scale recruitment and job-management platform designed to provide high-concurrency candidate discovery, intelligent job matching, automated recruitment pipelines, commercial subscriptions, and event-driven notifications.

The application leverages a **Hybrid Strangler Fig Architecture (Strategy D)**, transitioning from a modular Spring Boot monolith toward an autonomous microservices topology governed by an Edge API Gateway, time-bound cryptographic inter-service security, and domain-driven bounded contexts.

---

## 2. High-Level Architecture Topology

```mermaid
graph TD
    subgraph External Clients
        WebBrowser["Web Clients (HTML5 / Vanilla JS / CSS)"]
        MobileApp["Mobile / 3rd-Party API Clients"]
        WebhookSenders["Payment Gateways (Razorpay / Stripe)"]
    end

    subgraph Edge Layer [Edge Perimeter]
        Gateway["HirrApp Edge API Gateway (Port 8080)<br/>• Dynamic Catch-All Route Dispatcher<br/>• Ingress Header Sanitization (Strips Spoofed Claims)<br/>• External /internal/** Route Blocking (403)<br/>• Upstream Circuit Breaking & 502 Failure Mapping"]
    end

    subgraph Microservices Cluster [Autonomous Domain Microservices]
        BillingService["Billing & Subscriptions Service (Port 8083)<br/>• Commercial Tiers (Free ₹1, Premium ₹5, Pro ₹15)<br/>• Cryptographic Webhook Authenticity (HMAC-SHA256)<br/>• Idempotent Payment Deduplication Ledger<br/>• Service-Boundary Tenant Isolation"]
        NotificationService["Notification & Delivery Service (Port 8082)<br/>• Async Notification Dispatch<br/>• Template Engine & Channel Adapters<br/>• Tenant-Filtered Delivery Logs"]
    end

    subgraph Monolithic Core [Core Platform Kernel]
        CoreBackend["Core Backend Platform (Port 8081)<br/>• Identity & Access Management (IAM)<br/>• Company & Tenant Governance<br/>• Job Postings & Dynamic Form Engine<br/>• Candidate Profiles & Resume Storage<br/>• Interview Scheduling & Calendar Sync<br/>• Application Lifecycle & Pipeline Engine"]
    end

    subgraph Infrastructure [Data & Persistence Tier]
        PostgresDev["Protected Developer DB (Port 5432)<br/>• Database: HyrrApp (Untouched)"]
        PostgresCI["Isolated CI DB (Port 5433 / CI Runner)<br/>• Database: hirrapp_test<br/>• 43 Postgres Verification Tests"]
        RedisCluster["Redis Cache & Session Store (Port 6379)<br/>• Distributed Cache & Invalidation"]
    end

    %% External Connections
    WebBrowser -->|HTTP / HTTPS| Gateway
    MobileApp -->|HTTP / HTTPS| Gateway
    WebhookSenders -->|Payment Webhook POST| Gateway

    %% Gateway Routing
    Gateway -->|/api/v1/billing/**| BillingService
    Gateway -->|/api/v1/notifications/**| NotificationService
    Gateway -->|/api/v1/** (Core Domains)| CoreBackend

    %% Inter-Service Communication
    BillingService -.->|Signed HMAC-SHA256| NotificationService
    CoreBackend -.->|Signed HMAC-SHA256| NotificationService
    CoreBackend -.->|Signed HMAC-SHA256| BillingService

    %% Persistence
    CoreBackend --> PostgresDev
    CoreBackend --> RedisCluster
    BillingService --> PostgresDev
    NotificationService --> PostgresDev
```

---

## 3. Technology Stack & Framework Standards

| Architectural Layer | Technology Selection | Version / Standard | Rationalization |
|---|---|---|---|
| **Runtime Environment** | Java Virtual Machine | **Java 21 LTS** | Virtual Threads (Project Loom), Pattern Matching, Record Patterns, Strong Encapsulation |
| **Application Framework** | Spring Boot | **3.4.x / 4.1.x compatible** | Industry standard microservices framework; stateless Spring Security filter chains |
| **Edge Gateway** | Spring Cloud Gateway / Custom Dispatcher | **Reactive & Servlet Dispatcher** | Transparent reverse proxy, zero-overhead hop-by-hop header stripping, loopback protection |
| **Persistence & ORM** | PostgreSQL / Spring Data JPA | **PostgreSQL 16 LTS** | Relational integrity, ACID transactions, JSONB document storage, Row-Level Security |
| **Cache & Event Store** | Redis & Outbox Pattern | **Redis 7.x** | Sub-millisecond distributed cache, tenant rate limiting, cache invalidation listeners |
| **Build System** | Apache Maven | **Maven 3.9.x Wrapper** | Multi-module Maven reactor (`services/pom.xml`) + Standalone Core Monolith (`pom.xml`) |
| **Security & Cryptography** | JCA / HMAC-SHA256 | **RFC 2104 / SHA-256** | Time-bound internal request signing (5-minute replay window); constant-time verification |

---

## 4. Service Registry & Port Allocations

All microservices are independently buildable, deployable, and configurable:

```
+-----------------------------------+-------+----------------------------------------------------+
| Service Name                      | Port  | Core Functional Responsibilities                   |
+-----------------------------------+-------+----------------------------------------------------+
| hyrrapp-gateway                   | 8080  | Edge ingress, path routing, header sanitization    |
| hyrrapp (Core Backend Monolith)   | 8081  | Platform kernel, jobs, applications, profiles, IAM |
| hyrrapp-notification-service      | 8082  | Event-driven notifications, delivery channels      |
| hyrrapp-billing-service           | 8083  | Commercial subscriptions, pricing, webhooks        |
| PostgreSQL (Local Dev Host)       | 5432  | Developer database instance (strictly protected)   |
| PostgreSQL (Isolated CI Service)  | 5433  | Dedicated isolated container for automated testing |
| Redis Cache                       | 6379  | Distributed cache and session store                |
+-----------------------------------+-------+----------------------------------------------------+
```

---

## 5. Domain-Driven Design & Bounded Contexts

HirrApp is structured around **15 distinct Bounded Contexts** adhering to single-writer database ownership:

1. **Identity & Access Management (IAM)**: User credentials, JWT issuance, roles (`SUPERADMIN`, `COMPANY_ADMIN`, `RECRUITER`, `CANDIDATE`).
2. **Company & Tenant Management**: Multi-tenant organizations, company profiles, domain whitelisting, member onboarding.
3. **Job Management & Dynamic Forms**: Job postings, custom application form schemas, requirement criteria.
4. **Candidate Profile & Resume Management**: Professional experience, education, skills, resume parsing and storage.
5. **Job Application Lifecycle**: Submission ledger, status state machine (`SUBMITTED`, `REVIEW`, `INTERVIEW`, `OFFER`, `REJECTED`).
6. **Recruitment Pipeline**: Stage transitions, reviewer assignments, Kanban board aggregation.
7. **Interview Scheduling & Calendar Sync**: Interviewer availability, Google/Microsoft calendar synchronization.
8. **Recommendation & Matching Engine**: Skill relevance scoring, candidate-job matching algorithms.
9. **Search & Discovery**: Full-text candidate search, job filtering, facet indexing.
10. **Billing & Commercial Subscriptions**: Plan pricing (Free ₹1, Premium ₹5, Pro ₹15), subscription entitlements, usage accounting.
11. **Payments & Invoicing**: Payment webhook ingestion, cryptographic validation, invoice generation.
12. **Notifications & Delivery**: Multi-channel alerts (Email, SMS, In-App), delivery retry policies.
13. **Workflow Automation**: Event-triggered rules, scheduled recruiter reminders.
14. **Platform Administration & SuperAdmin**: System metrics, tenant audit logs, global configuration switches.
15. **Integrations & External Webhooks**: Outbound webhooks, third-party ATS integrations, security event classification.
