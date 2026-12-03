# Module 40 — Distributed Policy Enforcement, Domain Adapters & Decision-Parity Verification

**Phase:** Phase 08 — Enterprise Policy Management & Authorization Engine  
**Status:** Infrastructure Implemented & Unit/Integration Verified (H2 + MockMvc); Production Activation Gated (`NO_GO` on unverified prerequisite registries & live Redis/PostgreSQL runtime)

## Navigation

1. [Overview & Distributed Authorization Architecture](01-overview-and-architecture.md)
2. [Prerequisite Audit & Remediation](02-prerequisite-remediation.md)
3. [Contracts, Adapters, Obligations & Policy Distribution](03-adapters-obligations-and-distribution.md)
4. [Enforcement Modes, Shadow Evaluation, Decision Parity & Discrepancies](04-modes-parity-and-discrepancies.md)
5. [Cross-Cutting Enforcement: Service, Async, WebSocket, Search, Export, DB & Redis](05-cross-cutting-db-redis-and-api.md)
6. [Role-Specific Matrix, Phase 08 Verification & Module 41 Handoff](06-roles-phase08-and-module41-handoff.md)

## Quick Architecture Summary

```mermaid
flowchart TD
    Req["Authenticated Request / Internal Call / Async Job / WS Frame"] --> PEP["CanonicalPolicyEnforcementPoint (PEP)"]
    PEP --> Mode["EnforcementModeGovernanceService"]
    PEP --> PIP["TrustedContextResolutionService (PIP)"]
    PEP --> Adapter["DomainAdapterRegistryService (26 Domain Adapters)"]
    PEP --> PDP["CanonicalPolicyDecisionPoint (PDP)"]
    PDP --> PAP["PersistentPolicyGovernanceService (Module 38 V1_13)"]
    PDP --> Engine["PolicyEvaluationEngine (Module 37)"]
    PDP --> Cache["EnforcementCacheService (Namespace-Isolated Redis)"]
    PEP --> Ob["MandatoryObligationRegistry (8 Typed Handlers)"]
    PEP --> Parity["DecisionParityService + EnforcementDiscrepancyService"]
    Parity --> Sim["PolicySimulationSpringService (Module 39)"]
    PEP --> Audit["EnterpriseAuditIntegrityService + ProcessingOutbox"]
```
