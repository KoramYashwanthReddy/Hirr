# 1. Overview & Distributed Authorization Architecture

## Canonical Architecture (PDP / PEP / PIP / PAP)

- **Policy Decision Point (PDP):** `com.hyrrapp.common.policy.enforcement.pdp.CanonicalPolicyDecisionPoint`
- **Policy Enforcement Point (PEP):** `com.hyrrapp.common.policy.enforcement.pep.CanonicalPolicyEnforcementPoint`
- **Policy Information Point (PIP):** `com.hyrrapp.common.policy.enforcement.context.TrustedContextResolutionService`
- **Policy Administration Point (PAP):** `com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService` (backed by Flyway `V1_13__policy_governance_lifecycle.sql`)

```mermaid
sequenceDiagram
    participant Caller as Authenticated Caller
    participant PEP as CanonicalPolicyEnforcementPoint
    participant Mode as EnforcementModeGovernanceService
    participant PIP as TrustedContextResolutionService
    participant PDP as CanonicalPolicyDecisionPoint
    participant Ob as MandatoryObligationRegistry

    Caller->>PEP: EnforcementRequest (contractVersion=1.0)
    PEP->>Mode: resolveEffectiveMode(domain, service, op, resource, tenant)
    alt Mode == RESTRICTED
        PEP-->>Caller: 403 ENFORCEMENT_SECURITY_GATE_FAILED
    end
    PEP->>PIP: resolve(request)
    alt Context Incomplete / Ineligible
        PEP-->>Caller: 403 AUTHORIZATION_CONTEXT_INCOMPLETE
    end
    PEP->>PDP: evaluate(request, mode)
    PDP-->>PEP: EnforcementDecision (outcome, completeness, obligations, revisions)
    PEP->>PEP: assertDecisionNotReplayed(decision)
    PEP->>Ob: enforce(obligations, PRE_EXECUTION -> POST_EXECUTION_OUTPUT)
    PEP-->>Caller: Enforced Result + Audit Evidence
```

## Canonical Contracts & Decision Boundaries

- Request contract (`CanonicalEnforcementModels.EnforcementRequest`) captures `requestId`, `correlationId`, `authenticatedPrincipalId`, `actingPrincipalId`, `machineIdentity`, `sessionReference`, `authenticationAssurance`, `tenantId`, `companyId`, `organizationScopeId`, `domainId`, `enforcementPointId`, `resourceType`, `resourceId`, `expectedResourceRevision`, `requestedAction`, `canonicalPermission`, `expectedPolicyRevision`, `expectedSecurityRevisions`, `executionMode`, and `contractVersion = "1.0"`.
- Decisions are valid only within `[validFrom, validUntil]` (60s), strictly scoped to principal, tenant, resource, action, policy revision, composite security revisions, and `ExecutionMode.AUTHORITATIVE`.
- `ExecutionMode.SIMULATION` and `ExecutionMode.SHADOW` are rejected if presented to authoritative enforcement paths.
