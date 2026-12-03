# 3. Domain Adapters, Mandatory Obligations & Policy Distribution

## Domain Adapter Lifecycle & Compatibility

```mermaid
stateDiagram-v2
    [*] --> DISCOVERED
    DISCOVERED --> REGISTERED
    REGISTERED --> VALIDATING
    VALIDATING --> INCOMPATIBLE: Context/Obligation Mismatch
    VALIDATING --> SHADOW_READY: Compatible
    SHADOW_READY --> PARITY_VERIFIED: Shadow Parity >= 80% & 0 Blockers
    PARITY_VERIFIED --> PILOT_ELIGIBLE
    PILOT_ELIGIBLE --> ACTIVE: Approved Mode Transition
    ACTIVE --> SUSPENDED: Admin / Security Incident
    SUSPENDED --> VALIDATING
    ACTIVE --> RETIRED: Zero Dependent EPs
```

- **26 Built-In Bounded-Context Adapters** (`BusinessDomainAdapterCatalog`): `identity-auth`, `roles-permissions`, `company-management`, `jobs`, `recruitment`, `applications`, `interviews-hiring`, `company-verification`, `invitations`, `profiles`, `resume-intelligence`, `enterprise-search`, `enterprise-support`, `customer-success`, `knowledge-management`, `billing`, `subscriptions-entitlements`, `referrals`, `credits`, `notifications`, `messaging`, `api-keys`, `integrations`, `webhooks`, `automation`, `feedback-contact`.
- Arbitrary runtime executable adapter registration is blocked; only declarative configuration for approved context providers (`IDENTITY`, `SESSION`, `ROLE`, `PERMISSION`, `TENANT`, `ORGANIZATION`, `RESOURCE`, `RELATIONSHIP`, `ATTRIBUTE`, `CONTEXTUAL`, `FIELD`, `ENTITLEMENT`) is accepted.

## Mandatory Obligations (`MandatoryObligationRegistry`)

- **Pre-Execution Phase:** `STEP_UP_AUTH`, `APPROVAL_REQUIREMENT`, `PURPOSE_RESTRICTION`.
- **Post-Execution Output Phase:** `FIELD_MASKING`, `FIELD_OMISSION`, `QUERY_RESTRICTION`, `EXPORT_RESTRICTION`, `AUDIT_LOG`.
- Unsupported or failed obligations reject the protected operation (`MANDATORY_OBLIGATION_UNSUPPORTED` / `MANDATORY_OBLIGATION_FAILED`).
- `ExecutionMode.SHADOW` and `ExecutionMode.SIMULATION` never execute production obligation handlers.

## Policy Release Distribution (`PolicyDistributionService`)

- Verifies SHA-256 `manifestDigest`, evaluator version (`2.0.0`), adapter compatibility, and obligation support before acknowledging releases.
- Enforces monotonic sequence numbers (`sequenceNumber >= acknowledgedSequence`) to prevent delayed events from restoring superseded releases.
- Enforces 15-minute snapshot freshness (`SNAPSHOT_MAX_AGE`) and reconciles stale consumers (`STALE`, `INCOMPATIBLE`, `FAILED`).
