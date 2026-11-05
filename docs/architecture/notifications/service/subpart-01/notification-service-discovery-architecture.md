# HirrApp Notification & Email Microservices — Service Discovery Architecture

**Document Reference:** `docs/architecture/notification-service-discovery-architecture.md`  
**Module:** Module 08 — Service Discovery, Inter-Service Connectivity & Health Management  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Principal Architects, Distributed Systems Engineers, Network Reliability Engineers  

---

## 1. Executive Summary & Architectural Decision (ADR-08)

### Architectural Context
When transitioning a monolithic recruitment platform toward microservices, teams often reflexively introduce dedicated discovery registries (such as Netflix Eureka, HashiCorp Consul, or Apache Zookeeper). In containerized, orchestrated cloud environments (Kubernetes, AWS ECS, Docker Compose), dynamic registries introduce:
- Redundant network hops and registration heartbeat traffic.
- Complex dual-lifecycle failure modes (registry outages blocking healthy service calls).
- Operational maintenance overhead without tangible routing benefit.

### Architectural Decision
HirrApp adopts **Option B: Platform-Native DNS & Explicit Configured Endpoints with Gateway Resolution**:
1. **Production / Container Mesh:** Services resolve downstream microservices using standard platform DNS (e.g. `http://hirrapp-notification:8080`, `http://hirrapp-billing:8080`) backed by container service networking.
2. **Local Development:** Local instances resolve via configured port mappings (`http://localhost:8082` for notification service, `http://localhost:8080` for gateway/monolith).
3. **Anti-SSRF & Whitelist Enforcement:** Endpoint resolution is strictly guarded by `InternalServiceEndpointResolver`, rejecting arbitrary external hostnames, cloud metadata addresses (`169.254.169.254`), and header injection.

---

## 2. Discovery Strategy & Resolution Hierarchy

```
[ Ingress HTTP Request ]
          │
          ▼
┌────────────────────────────────────────────────────────┐
│               InternalServiceEndpointResolver          │
│  1. Check Approved Canonical Names & Aliases           │
│     {notification, billing, jobs, company, ...}        │
│  2. Execute Anti-SSRF Guard Checks                     │
│     (Reject path traversal, CRLF, raw IP, metadata)   │
└──────────────────────────┬─────────────────────────────┘
                           │
             ┌─────────────┴─────────────┐
             │ Check Active Profile      │
             ▼                           ▼
┌────────────────────────┐  ┌────────────────────────┐
│ Profile: "prod"        │  │ Profile: "default"     │
│ Platform DNS:          │  │ Configured Port:       │
│ http://hirrapp-{svc}   │  │ http://localhost:{port}│
└────────────────────────┘  └────────────────────────┘
```

### Resolution Rules:
1. **Explicit Property Override (Highest Precedence):** If `hyrrapp.services.endpoints.{service}.baseUrl` is explicitly provided, it supersedes platform defaults.
2. **Production Profile Resolution:** When `prod` profile is active, resolves to `http://hirrapp-{service}:{port}`.
3. **Local / Development Resolution:** Resolves to `http://localhost:{port}`.
4. **Anti-SSRF Defense:** Rejects any target containing `..`, `/`, `\r`, `\n`, or non-whitelisted alias names with `IllegalArgumentException: Destination is unapproved or contains anti-SSRF triggers`.

---

## 3. Network Identity & Service Ports

| Service Name | Canonical DNS Hostname | Default Port | Internal Context Path | Health Endpoint |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-gateway` | `hirrapp-gateway` | `8080` | `/` | `/actuator/health` |
| `hyrrapp-notification-service` | `hirrapp-notification` | `8082` | `/` | `/actuator/health` |
| `hyrrapp-monolith` / Core | `hirrapp-monolith` / `hirrapp-core` | `8081` | `/` | `/actuator/health` |
| `hyrrapp-billing-service` | `hirrapp-billing` | `8083` | `/` | `/actuator/health` |
| `hyrrapp-identity-service` | `hirrapp-identity` | `8084` | `/` | `/actuator/health` |
| `hyrrapp-profile-service` | `hirrapp-profile` | `8085` | `/` | `/actuator/health` |
| `hyrrapp-jobs-service` | `hirrapp-jobs` | `8093` | `/` | `/actuator/health` |

---

## 4. Architectural Boundaries & Failures Handling

- **DNS Caching & TTL:** Container DNS resolution adheres to JVM `networkaddress.cache.ttl=30`, allowing dynamic container rescheduling in Kubernetes within 30 seconds.
- **Connection Timeouts:** Default connect timeout is bounded to **3000ms** (3s); read timeout is bounded to **5000ms** (5s).
- **Circuit Breaker:** Consecutive downstream connection failures trip the circuit to `OPEN`, preventing cascading failure across the mesh.

