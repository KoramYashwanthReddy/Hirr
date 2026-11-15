# Customer Identity Verification & Sensitive Operation Authorization Architecture

## 1. Architectural Mandate & Separation of Controls

The HirrApp Enterprise Support System enforces a strict four-layer security boundary for all sensitive administrative interactions:

```mermaid
flowchart TD
    subgraph Layer1["1. Caller Authentication"]
        A1["Incoming Request"] --> A2["JWT / UserPrincipal"]
        A2 --> A3["Establish Identity: user_id = 2 (lead.support@hyrrapp.com)"]
    end

    subgraph Layer2["2. Fine-Grained Authorization"]
        A3 --> B1["Module 17 SupportAuthorizationService"]
        B1 --> B2{"Possesses Required Action Permission?"}
        B2 -- No --> B3["403 Forbidden: INSUFFICIENT_PERMISSIONS"]
    end

    subgraph Layer3["3. Step-Up Customer Verification"]
        B2 -- Yes --> C1["Module 19 CustomerVerificationService"]
        C1 --> C2{"Valid Active Challenge?"}
        C2 -- No / Expired / Lockout --> C3["403 Forbidden: CHALLENGE_INVALID"]
        C2 -- Yes --> C4{"Has Code Been Salt-Hash Verified?"}
        C4 -- No --> C5["403 Forbidden: NOT_VERIFIED"]
    end

    subgraph Layer4["4. Atomic Single-Use Execution"]
        C4 -- Yes --> D1{"Status == CONSUMED?"}
        D1 -- Yes --> D2["403 Forbidden: REPLAY_ATTACK_PREVENTED"]
        D1 -- No --> D3["Atomic Transition to CONSUMED (version++)"]
        D3 --> D4["Execute Sensitive Action & Append Audit Record"]
    end
```

### Cardinal Security Invariants

1. **Verification Never Replaces Authorization:**
   Even if a customer verifies their identity via one-time code or biometric proof, an unprivileged support agent cannot perform an operation outside their authorized role permissions and organizational scope.
2. **Zero Plaintext Secrets:**
   Verification codes, OTPs, and challenge secrets are salted using high-entropy UUIDs and hashed via SHA-256 before persistence. API responses never return plaintext verification secrets under any circumstance.
3. **Single-Use Atomic Consumption:**
   Verification challenges are strictly single-use. Once an authorized sensitive operation is executed, the verification token is atomically transitioned from `VERIFIED` to `CONSUMED`. Replay attacks are immediately rejected and logged.
4. **Purpose and Scope Binding:**
   Challenges are cryptographically and logically bound to `(requesterUserId, subjectUserId, targetResourceType, targetResourceId, operationId, scopeType, scopeId)`. A challenge verified for account email modification cannot be re-purposed to authorize a financial refund or tenant ownership transfer.
5. **Replay, Expiration, and Lockout Defense:**
   Challenges enforce a strict 300–600 second TTL and a maximum of 3 attempts. Exceeding attempts permanently transitions the challenge into `FAILED` lockout state. Failure responses are generic to prevent enumeration.

---

## 2. Policy Catalog & Risk Matrix

| Policy ID | Operation ID | Operation Name | Risk Level | Required Assurance | Challenge TTL | Max Attempts | Single Use |
|:---|:---|:---|:---:|:---:|:---:|:---:|:---:|
| `POL-SEC-EMAIL-CHANGE` | `account.email.change` | Account Email Modification | CRITICAL | STEP_UP_OTP | 300s | 3 | TRUE |
| `POL-SEC-CREDENTIAL-RESET` | `account.credential.reset` | Security Credential Reset | CRITICAL | STEP_UP_OTP | 300s | 3 | TRUE |
| `POL-CORP-OWNER-TRANSFER` | `company.ownership.transfer` | Company Ownership Transfer | CRITICAL | MFA_HARDENED | 300s | 3 | TRUE |
| `POL-FIN-REFUND-APPROVAL` | `billing.refund.approve` | Billing Refund Authorization | HIGH | STEP_UP_OTP | 600s | 3 | TRUE |
| `POL-DATA-UNREDACTED-EXPORT` | `support.data.unredacted_export` | Export Unredacted Customer Data | HIGH | STEP_UP_OTP | 600s | 3 | TRUE |

---

## 3. Database Schema Reference

The customer verification architecture is backed by three version-controlled relational tables created in migration `V235_1`:

1. `customer_verification_policies`: Stores risk-governed operation definitions, required assurance levels, challenge TTL, and retry limits.
2. `customer_verification_challenges`: Stores challenge metadata, salted SHA-256 hashes, status state machine, attempt counters, and optimistic locking version.
3. `customer_verification_audit_log`: Non-repudiation event ledger recording challenge initiations, verification attempts, lockouts, operation executions, and replay attack rejections.

---

## 4. REST API Contract Endpoints

All endpoints are hosted under `/api/v1/support/verification/*` and enforced with `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`:

- `GET /api/v1/support/verification/summary`: Real-time KPI metrics and security invariants.
- `GET /api/v1/support/verification/policies`: Registered verification policies and risk levels.
- `GET /api/v1/support/verification/challenges`: Query challenges by status, operationId, or subjectUserId.
- `POST /api/v1/support/verification/challenges/initiate`: Issue a new verification challenge with zero-plaintext return.
- `POST /api/v1/support/verification/challenges/verify`: Validate challenge secret, returning verification token on match.
- `POST /api/v1/support/verification/challenges/{id}/revoke`: Cancel an active challenge.
- `POST /api/v1/support/verification/operations/execute`: Authorize and execute sensitive operation with atomic single-use invalidation.
- `GET /api/v1/support/verification/audit`: Retrieve non-repudiation audit ledger.

