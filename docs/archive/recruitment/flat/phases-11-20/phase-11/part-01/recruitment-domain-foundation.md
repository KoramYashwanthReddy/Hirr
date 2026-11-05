# HirrApp Recruitment Architecture — Module 11
## Recruitment Domain Foundation & Architectural Baseline

### 1. Executive Summary & Context
Module 11 marks the transition from conceptual architecture and governance (Modules 01–10) to active implementation for the HirrApp enterprise recruitment platform. It operationalizes the core domain ownership boundaries, entity lifecycles, and database constraints required for reliable, multi-tenant recruitment workflows.

This module remediates critical baseline vulnerabilities identified during repository audits:
- **AUD-RISK-001**: Missing `job_offers` entity and persistence tables in the core recruitment subsystem.
- **AUD-RISK-005**: Missing explicit `company_id` column and tenant-scoping foreign keys on `interviews`.
- **AUD-RISK-004**: Lack of database-level enforcement for active application uniqueness and 90-day re-application cooldowns.
- **AUD-RISK-006**: Missing optimistic concurrency controls (`@Version`) across mutable recruitment workflow aggregates.

All implementations strictly adhere to non-destructive database evolution ("Expand & Contract"), preserving PostgreSQL port 5432 and maintaining 100% backward compatibility with existing services.

---

### 2. Domain Bounded Context & Aggregates

```mermaid
classDiagram
    class JobPosting {
        +Long id
        +Long companyId
        +String title
        +String status
    }
    class JobApplication {
        +Long id
        +Long companyId
        +Long jobId
        +Long userId
        +ApplicationStatus status
        +Long version
    }
    class Interview {
        +Long id
        +Long companyId
        +Long applicationId
        +InterviewRound round
        +InterviewStatus status
        +Long version
    }
    class HiringDecision {
        +Long id
        +Long companyId
        +Long applicationId
        +HiringDecisionStatus decision
        +ApprovalStatus approvalStatus
        +Long version
    }
    class JobOffer {
        +Long id
        +Long companyId
        +Long applicationId
        +Long candidateId
        +OfferStatus status
        +BigDecimal baseSalary
        +Long version
    }

    JobPosting "1" --> "*" JobApplication : receives
    JobApplication "1" --> "*" Interview : stages
    JobApplication "1" --> "0..1" HiringDecision : concludes
    JobApplication "1" --> "0..*" JobOffer : generates
```

#### Core Aggregate Roots:
1. **JobApplication**: The central transactional record linking a Candidate (`User`), a Vacancy (`JobPosting`), and an Employer (`Company`). Maintains optimistic concurrency via `@Version` and status transition auditing.
2. **Interview**: Represents scheduled evaluation sessions. Enhanced with explicit `company_id` and `@Version` to guarantee tenant isolation and prevent race conditions during scheduling.
3. **HiringDecision**: Represents committee or hiring manager determinations. Armed with `@Version` and explicit tenant boundaries.
4. **JobOffer**: Represents the commercial employment proposition, compensation details, equity, bonuses, expiry deadlines, and candidate response lifecycles.

---

### 3. Tenant Isolation & Access Invariants
Every recruitment aggregate root enforces strict multi-tenant boundaries:
- **Tenant Context Assertion**: No query or mutation may execute without verifying that `entity.companyId == TenantContext.getTenantId()`.
- **Compound Lookup Conventions**: Repositories expose explicit tenant-guarded methods (`findByIdAndCompanyId`, `findByCompanyIdAndStatus`, `findByCompanyIdAndApplicationId`).
- **Composite Integrity**: Relationships between applications, interviews, decisions, and offers validate that all related records share identical `company_id` coordinates.

---

### 4. Implementation Boundary & Non-Goals
Module 11 establishes the relational foundation and repository contracts. In accordance with architectural boundaries:
- Full candidate profile management is deferred to **Module 12**.
- Application submission policies are handled in **Module 13**.
- Complete Kanban board UI state synchronization belongs to **Module 15**.
- Advanced video interview providers and webhooks belong to **Modules 19–22**.
- Offer negotiation approval chains are executed in **Modules 27–33**.
