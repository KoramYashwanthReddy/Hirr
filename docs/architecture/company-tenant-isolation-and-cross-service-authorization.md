# Company Tenant Isolation, Cross-Service Authorization & Security Boundary Verification

## 1. Architectural Mandate & Baseline

The HirrApp Enterprise Support System operates within a **modular monolith** deployment baseline.
Tenant boundaries represent organizational security perimeters defined by the canonical company entity (`companies.id` / `COMP-<id>`).

```mermaid
flowchart TD
    subgraph Request["1. Inbound Request"]
        REQ["API Request / Operation"] --> RES["Tenant Scope Resolution"]
    end

    subgraph Authentication["2. Caller Identity"]
        RES --> AUTH["UserPrincipal / Calling Service"]
    end

    subgraph ScopeValidation["3. Company Scope & Membership"]
        AUTH --> MEM{"Active Verified Company Membership?"}
        MEM -- No --> ADM{"Platform Admin Override (GLOBAL)?"}
        ADM -- No --> DENY1["403 / 404: MISSING_TENANT_CONTEXT"]
    end

    subgraph OwnershipCheck["4. Anti-IDOR Resource Ownership"]
        MEM -- Yes --> OWN{"Target Resource Company == Actor Company?"}
        ADM -- Yes --> OWN2["Audited Platform Admin Exception"]
        OWN -- No --> DENY2["404 Not Found: CROSS_TENANT_IDOR_BLOCKED"]
    end

    subgraph ServiceContract["5. Internal Module Contract"]
        OWN -- Yes --> SC{"Internal Service Caller?"}
        SC -- Yes --> SIG{"Contract Active & Signature Verified?"}
        SIG -- No --> DENY3["403: UNAUTHORIZED_SERVICE_CONTRACT"]
        SIG -- Yes --> EXEC["Execute Operation & Journal Boundary Audit"]
        SC -- No --> EXEC
        OWN2 --> EXEC
    end
```

### Core Security Invariants

1. **No Client-Provided Tenant Trust:**
   A `companyId` or `tenantId` supplied by client headers, query parameters, or URL path is an untrusted parameter, not proof of authorization. The server independently verifies that the authenticated caller has active membership or authorized scope for that specific company.
2. **Anti-IDOR Ownership Verification:**
   Target resources (support teams, customer challenges, audit logs, billing records) are validated against canonical persistence records. Requesting a resource belonging to another company fails closed with a generic 404 `ResourceNotFoundException` to prevent existence enumeration.
3. **Internal Cross-Service Authorization Contracts:**
   Inter-module calls (e.g. from Support Service to Company Identity, Billing, or Candidate Services) require verified caller service identity, operation whitelisting, and mandatory propagated tenant scope.
4. **Tenant-Scoped Cache Key Namespacing:**
   Cache keys across Redis and in-memory caches enforce strict tenant prefixing (`support:tenant:{tenantId}:{domain}:{resourceId}`). This guarantees zero cross-tenant cache collisions or data bleed.
5. **Audited Platform Administrative Exceptions:**
   Platform-wide support access is governed by explicit policy requiring justification, and journals immutable non-repudiation audit records.

---

## 2. Policy Matrix

| Policy ID | Policy Name | Domain | Enforcement Mode | Description |
|:---|:---|:---:|:---:|:---|
| `POL-TEN-ISOLATION-STRICT` | Strict Company Tenant Isolation | SUPPORT | STRICT_ENFORCE | Enforces zero cross-company resource visibility and data access across all support entities. |
| `POL-TEN-ANTI-IDOR` | Anti-IDOR Ownership Verification | DATA_ACCESS | STRICT_ENFORCE | Validates complete server-side resource-to-company ownership mapping before returning or mutating records. |
| `POL-TEN-CROSS-SERVICE-CONTRACT` | Internal Module Boundary Contracts | SERVICE_MESH | STRICT_ENFORCE | Requires trusted internal service identity and propagated tenant context for all inter-module calls. |
| `POL-TEN-CACHE-NAMESPACING` | Tenant-Scoped Cache Key Namespacing | CACHING | STRICT_ENFORCE | Enforces strict tenant prefixes (`support:tenant:{id}:...`) on all distributed and local cache entries. |
| `POL-TEN-ADMIN-OVERRIDE-GOVERNANCE` | Audited Platform Admin Override | GOVERNANCE | AUDITED_EXCEPTION | Restricts cross-tenant administrative inspection to explicit policies with non-repudiation logging. |

---

## 3. Cross-Service Authorization Contracts

| Contract ID | Caller Service | Target Service | Allowed Operations | Required Scope | Signature Required |
|:---|:---|:---|:---|:---:|:---:|
| `CSC-SUPPORT-TO-COMPANY` | `SUPPORT_SERVICE` | `COMPANY_IDENTITY_SERVICE` | `company.membership.verify, company.profile.read` | COMPANY | TRUE |
| `CSC-SUPPORT-TO-BILLING` | `SUPPORT_SERVICE` | `BILLING_REFUND_SERVICE` | `billing.ledger.read, billing.refund.initiate` | COMPANY | TRUE |
| `CSC-SUPPORT-TO-CANDIDATE` | `SUPPORT_SERVICE` | `CANDIDATE_DATA_SERVICE` | `candidate.privacy.export, candidate.profile.read` | COMPANY | TRUE |
| `CSC-SUPPORT-TO-AUTH` | `SUPPORT_SERVICE` | `AUTH_CREDENTIAL_SERVICE` | `auth.session.purge, auth.mfa.reset` | GLOBAL | TRUE |

---

## 4. Database Schema Reference

The tenant boundary system is backed by migration `V236_1`:
1. `tenant_security_policies`: Defines boundary policies, enforcement modes, and activation states.
2. `cross_service_authorization_contracts`: Defines inter-module boundary contracts, allowed operations, and signature requirements.
3. `tenant_security_boundary_audits`: Non-repudiation security audit log recording allowed same-tenant operations, blocked IDOR attempts, and administrative cross-tenant overrides.

