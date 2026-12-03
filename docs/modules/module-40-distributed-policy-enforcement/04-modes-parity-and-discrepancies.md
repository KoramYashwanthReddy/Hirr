# 4. Enforcement Modes, Shadow Evaluation, Parity & Discrepancies

## Governed Enforcement Mode Lifecycle

```mermaid
flowchart LR
    L["LEGACY_ONLY"] --> S["LEGACY_WITH_SHADOW"]
    S --> D["DUAL_RESTRICTIVE"]
    S --> P["CANONICAL_PILOT (Gated)"]
    P --> E["CANONICAL_ENFORCED (Future Modules)"]
    L --> R["RESTRICTED (Emergency)"]
    S --> R
    P --> R
    P -->|Safe Rollback| L
```

- **Mode Governance Rules (`EnforcementModeGovernanceService`):**
  - Promoting to `CANONICAL_PILOT` or `CANONICAL_ENFORCED` requires: compatible & parity-verified adapter, verified active policy release, zero unresolved `CRITICAL`/`HIGH` discrepancies, `comparabilityPct >= 80%`, and explicit `pilotCohort` for pilot mode.
  - `DISABLED` never removes authorization — `CanonicalPolicyEnforcementPoint` preserves verified legacy evaluation or denies.
  - `emergencyRestrict(...)` immediately locks the scope into `RESTRICTED` (all calls fail closed with HTTP 403).
  - Optimistic concurrency (`@Version`) prevents racing mode transitions.

## Shadow Evaluation & Decision-Parity Matrix

| Legacy Outcome | Canonical Outcome | Classification | Governance Handling |
|---|---|---|---|
| `ALLOW` | `ALLOW` | `EXACT_MATCH` or `OUTCOME_MATCH_RESTRICTION_DIFF` | Restrictions/obligations still compared; missing obligations create `HIGH` discrepancy. |
| `DENY` | `DENY` | `EXACT_MATCH` or `OUTCOME_MATCH_RESTRICTION_DIFF` | Completeness and explicit deny provenance verified. |
| `DENY` | `ALLOW` | `ACCESS_EXPANSION` | Logged as `HIGH` discrepancy (`UNAUTHORIZED_ACCESS_EXPANSION`); never auto-approved. |
| `ALLOW` | `DENY` | `ACCESS_REDUCTION` (or `LEGACY_SECURITY_DEFECT`) | If legacy ALLOW violated tenant/session/explicit deny, classified `CRITICAL` `LEGACY_SECURITY_DEFECT`. |
| Any | `INDETERMINATE` | `INCOMPLETE_COMPARISON` | Excluded from comparable parity denominator; reported as limitation. |
| `INDETERMINATE` | Any | `UNSUPPORTED_SEMANTICS` | Ambiguous legacy mapping rejected; never fabricated as equivalent. |

## Discrepancy Lifecycle (`EnforcementDiscrepancyService`)

- Deduplicated by `(domainId, adapterId, enforcementPointId, classification, companyId)`.
- Lifecycle: `DETECTED -> TRIAGED -> UNDER_INVESTIGATION -> REMEDIATION_REQUIRED -> REMEDIATED -> VERIFICATION_PENDING -> VERIFIED / APPROVED_INTENTIONAL_DIFFERENCE / REOPENED`.
- Mandatory security violations (`UNAUTHORIZED_CROSS_TENANT_ACCESS`, `PROTECTED_PERMISSION_BYPASS`, `MISSING_EXPLICIT_DENY`, `MISSING_MANDATORY_OBLIGATION`, `LEGACY_SECURITY_DEFECT`) and `CRITICAL` findings are **blocked** from `APPROVED_INTENTIONAL_DIFFERENCE`.
- Marking `VERIFIED` requires non-empty regression evidence; recurrence automatically transitions `VERIFIED` -> `REOPENED`.
