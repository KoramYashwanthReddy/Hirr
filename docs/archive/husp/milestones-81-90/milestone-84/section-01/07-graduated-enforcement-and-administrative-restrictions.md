# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 07 — Graduated Enforcement Actions & Administrative Restrictions

---

### 1. Graduated Enforcement Hierarchy

HUSP implements a tiered response model ensuring that mitigation actions are proportionate to the severity and certainty of the detected abuse:

```mermaid
flowchart TD
    Incident[Detected Incident or Anomaly] --> ActionDecision{Graduated Action Decision}
    
    ActionDecision -->|Level 1| ALLOW[ALLOW: Proceed Unimpeded]
    ActionDecision -->|Level 2| THROTTLE[THROTTLE: Rate-Limit (429) or Delay (200ms)]
    ActionDecision -->|Level 3| CHALLENGE[CHALLENGE: Step-Up Auth / Captcha]
    ActionDecision -->|Level 4| TEMPORARY_RESTRICTION[TEMPORARY_RESTRICTION: 15-60 min Quarantine]
    ActionDecision -->|Level 5| SECURITY_REVIEW[SECURITY_REVIEW: Flagged for SOC / SuperAdmin]
    ActionDecision -->|Level 6| BLOCK[BLOCK: Explicit 403 Forbidden]
```

---

### 2. Graduated Action Specifications

| Enforcement Action | HTTP Response Status | Client Experience | Duration / Scope | Reversibility |
| :--- | :--- | :--- | :--- | :--- |
| **`ALLOW`** | `200 OK` | Seamless, normal search results | Immediate | Automatic |
| **`THROTTLE`** | `429 Too Many Requests` or `200 OK` with latency | Rate limit header with `Retry-After: N` seconds, or 250ms delayed response | 60 seconds (window) | Automatic on rate recovery |
| **`CHALLENGE`** | `403 Forbidden` / `428 Precondition Required` | Interactive verification challenge presented in UI | Per session | Resolved upon valid challenge submission |
| **`TEMPORARY_RESTRICTION`** | `403 Forbidden` | Access to search denied with restriction reference ID and release timestamp | 15 - 60 minutes | Automatic expiration or Admin release |
| **`SECURITY_REVIEW`** | `200 OK` (degraded PII) | Search proceeds, but high-value PII masked; incident sent to Admin queue | Until cleared | Administrative review |
| **`BLOCK`** | `403 Forbidden` | Complete denial of search capabilities | Permanent or Custom duration | Administrative release only |

---

### 3. Administrative Restriction Management Lifecycle

Security administrators and SuperAdmins have authoritative control over restrictions via the **Search Governance UI** and REST APIs:

```mermaid
sequenceDiagram
    autonumber
    actor Admin as SuperAdmin
    participant API as SearchAbuseProtectionController
    participant Service as SearchAbuseProtectionService
    participant Reg as Active Restrictions Registry
    participant Filter as SearchAbuseProtectionFilter
    actor BadActor as Suspicious Client

    Admin->>API: POST /api/v1/search/governance/abuse/restrictions (Actor, IP, Reason, Duration)
    API->>Service: createRestriction(request)
    Service->>Reg: Store restriction [REST-4D435A6B] with expiresAt
    Service-->>Admin: 201 Created (SearchRestrictionDto)

    Note over BadActor,Filter: Malicious Request Interception
    BadActor->>Filter: GET /api/v1/search/candidates
    Filter->>Service: isRestricted(actorId, clientIp)
    Service->>Reg: Lookup by actorId or clientIp
    Reg-->>Service: Active restriction found [REST-4D435A6B]
    Service-->>Filter: Restricted = true
    Filter-->>BadActor: 403 Forbidden ("Search capabilities restricted by administrator")

    Note over Admin,API: Releasing Restriction
    Admin->>API: DELETE /api/v1/search/governance/abuse/restrictions/REST-4D435A6B
    API->>Service: releaseRestriction("REST-4D435A6B", "SuperAdminAlice")
    Service->>Reg: Mark restriction INACTIVE / Removed
    Service-->>Admin: 200 OK (Released)
```

---

### 4. Administrative Audit & Reversibility Guarantee

Every administrative restriction creation, modification, or release is recorded in the immutable platform audit trail:
* **Operator Identity**: Authenticated User ID and email of the administrator.
* **Target Coordinates**: Restricted Actor ID, Tenant ID, and/or IP address / CIDR block.
* **Justification**: Mandatory textual justification explaining why the action was taken.
* **Timestamps**: Exact creation, expiration, and release timestamps.

