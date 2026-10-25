# INTERNAL SERVICE NETWORK TRUST BOUNDARY

**Document Version:** 1.0.0  
**Effective Date:** 2026-10-24  
**Applies To:** Network Topologies, Port Exposure, and Ingress Boundaries  

---

## 1. Network Boundary Architecture

HirrApp strictly enforces a **Defense-in-Depth / Zero-Trust Network Boundary**:

```
[ INTERNET / CLIENT APPS ]
          |
          | Public Traffic (Port 8080)
          v
+-------------------------------+
|     API GATEWAY               |
|  (hyrrapp-gateway)            |
|  - SSL Termination            |
|  - Rate Limiting (Module 12)  |
|  - JWT Validation (Module 10) |
|  - Header Sanitization        |
|  - BLOCKS /internal/**        |
+-------------------------------+
          |
          | Internal Private Container Network (Bridge / Overlay)
          | Authenticated with HMAC-SHA256 + Replay Nonces
          +-----------------------------+-----------------------------+
          |                             |                             |
          v                             v                             v
+-----------------------+     +-----------------------+     +-----------------------+
|  HIRRAPP MONOLITH     |     |  BILLING SERVICE      |     | NOTIFICATION SERVICE  |
|  (hirrapp-monolith)   |     |  (hyrrapp-billing)    |     | (hyrrapp-notification)|
|  Port: 8081 (Internal)|     |  Port: 8083 (Internal)|     |  Port: 8082 (Internal)|
+-----------------------+     +-----------------------+     +-----------------------+
```

---

## 2. Port Exposure Audit

| Service Component | Container Port | Host Exposure in Production | Host Exposure in Local Dev | Boundary Rule |
| :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-gateway` | `8080` | **PUBLIC (Ingress)** | Exposed (`8080:8080`) | Only public entry point into the system |
| `hirrapp-monolith` | `8081` | **PRIVATE (Internal Only)** | Bound to localhost | No direct internet ingress |
| `hyrrapp-billing-service` | `8083` | **PRIVATE (Internal Only)** | Bound to localhost | Internal microservice; callers must present HMAC/Key |
| `hyrrapp-notification-service` | `8082` | **PRIVATE (Internal Only)** | Bound to localhost | Internal microservice; callers must present HMAC/Key |
| `Host PostgreSQL` | `5432` | **PROTECTED / PRIVATE** | Isolated | **UNTOUCHED by microservice test reactor** |

---

## 3. Network Trust Assumptions vs. Application Controls

* **Assumption:** Private container networks (e.g. Docker bridge or Kubernetes CNI) provide network layer isolation.
* **Zero-Trust Enforcement:** HirrApp does **NOT** rely solely on private network location. Even within the private network, requests to `/internal/**` MUST present:
  1. Cryptographic HMAC signature with unexpired timestamp and valid nonce.
  2. Authorized caller service identity from `allowedCallerServices`.
  3. Operation approval from `InternalServiceAuthorizer`.
* Requests from private IPs without valid credentials are unconditionally rejected with HTTP 403.
