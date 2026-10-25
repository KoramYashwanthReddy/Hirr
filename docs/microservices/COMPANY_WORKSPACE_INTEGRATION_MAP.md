# COMPANY & WORKSPACE INTEGRATION TOPOLOGY

**Service:** `hyrrapp-company-service`  
**Dependencies:** None (Leaf Domain Service)  
**Dependents:** Gateway, Identity, Job Service, Application Service, Billing Service, Notification Service  

---

## 1. Upstream and Downstream Topology

```mermaid
graph LR
    subgraph Edge
        GW[API Gateway :8080]
    end

    subgraph Core Services
        ID[Identity Service :8084]
        PROF[Profile Service :8085]
        COMP[Company Service :8086]
        JOB[Job Service :8087]
        APP[Application Service]
        BILL[Billing Service]
        NOTIF[Notification Service]
    end

    GW -->|/api/company/**
/api/v1/workspaces/**| COMP
    JOB -->|S2S Validate Company & Workspace| COMP
    APP -->|S2S Validate Recruiter Role| COMP
    COMP -.->|Kafka: company.events.v1| NOTIF
```

---

## 2. Downstream Consumers & Integration Contracts

### 2.1 API Gateway (`hyrrapp-gateway`)
- **Integration Mode:** Synchronous HTTP Reverse Proxy.
- **Route Mappings:**
  - `/api/company/**` -> `http://localhost:8086/api/company/**`
  - `/api/v1/company/**` -> `http://localhost:8086/api/v1/company/**`
  - `/api/v1/workspaces/**` -> `http://localhost:8086/api/v1/workspaces/**`
  - `/api/workspaces/**` -> `http://localhost:8086/api/workspaces/**`
- **Security:** Injects verified `X-User-Id` and `X-User-Role` headers; sanitizes client-spoofed internal headers.

### 2.2 Job Service (`hyrrapp-job-service` — Module 31)
- **Integration Mode:** Synchronous S2S REST over internal network.
- **Endpoints Consumed:**
  - `GET /internal/v1/company/{companyId}/validate`
  - `GET /internal/v1/company/{companyId}/workspaces/{workspaceId}/validate`
- **Purpose:** Verifies that a job posting belongs to an active, legitimate company and workspace before accepting creation.
- **Resilience:** Circuit Breaker enabled with 500ms timeout and fallback to cached validation if transient failure occurs.

### 2.3 Application Service (`hyrrapp-application-service` — Module 32)
- **Integration Mode:** Synchronous S2S REST.
- **Endpoints Consumed:**
  - `GET /internal/v1/company/{companyId}/members/{userId}/role`
- **Purpose:** Verifies whether a candidate reviewer or recruiter has authority to view confidential application data.

### 2.4 Notification Service (`hyrrapp-notification-service`)
- **Integration Mode:** Asynchronous Kafka Consumer.
- **Topic Consumed:** `company.events.v1`
- **Events Handled:**
  - `MemberInvitedEvent`: Dispatches invitation email containing activation link and token.
  - `OwnershipTransferredEvent`: Dispatches security alerts to both previous owner and new owner.

---

## 3. Resilience and Timeout Policy

| Integration Target | Protocol | Timeout (Connect / Read) | Retry Policy | Circuit Breaker State | Fallback |
|:---|:---:|:---:|:---:|:---:|:---|
| Gateway -> Company | HTTP/1.1 | 500ms / 2000ms | 2 retries (idempotent GET only) | Tracked at Gateway | 504 Gateway Timeout |
| Job Svc -> Company | HTTP/1.1 | 300ms / 1000ms | 1 retry on 503 | 3 failures trips to OPEN (10s) | Fail-closed (job reject) |
| App Svc -> Company | HTTP/1.1 | 300ms / 1000ms | 1 retry on 503 | 3 failures trips to OPEN (10s) | Fail-closed (access deny) |
