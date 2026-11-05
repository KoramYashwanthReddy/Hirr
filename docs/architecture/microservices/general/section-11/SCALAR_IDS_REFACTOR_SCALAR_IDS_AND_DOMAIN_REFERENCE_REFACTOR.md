# Module 16 — Scalar IDs & Domain Reference Refactor

## Architectural Severance of Cross-Domain JPA Coupling into Canonical Scalar Identifiers

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 16 of 50  
**Status:** Complete & Certified  

---

## 1. Executive Summary

Module 16 implements the core phase of Domain-Driven Persistence Decoupling by refactoring verified high-risk cross-domain JPA associations into stable scalar primitive identifiers.
This refactoring permanently eliminates the monolithic Hibernate entity-session coupling between disparate bounded contexts, prepares HirrApp for independent per-service database provisioning (Module 17), and preserves 100% of existing API, authorization, and Dynamic Job Form Engine functionality.

### Key Achievements in Module 16:
1. **Elimination of Cross-Domain Cascade Hazard (REL-026 / CPL-03):** Completely severed `@OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true) private List<Interview> interviews;` from `JobApplication.java`. Deletion of a job application can no longer recursively destroy interview records in the Interview domain.
2. **Canonical Scalar Accessors on Core Aggregates:** Introduced canonical scalar ID mappings (`@Column(name = "...")`) and accessors across `JobApplication` (`userId`, `jobId`, `companyId`, `resumeDocumentId`, `formVersionId`), `Interview` (`applicationId`), `CompanyMember` (`userId`, `companyId`, `invitedByUserId`, `removedByUserId`), `UserProfile` (`userId`), and profile detail entities (`UserExperience`, `UserSkill`, `UserEducation`, `UserDocument`).
3. **Preservation of Same-Domain Persistence Aggregates:** Legitimate domain-local JPA mappings (`CompanyMember.reportsTo`, `JobApplication.statusHistory`, `JobApplication.evaluations`, `UserSkill.skill`) were explicitly preserved to avoid breaking local relational aggregate boundaries.
4. **Dynamic Job Form Engine Invariants Guarded:** Verified that `JobForm` and `JobFormVersion` use scalar `companyId`, `jobId`, and `formId`, and that `JobApplication` records scalar `formVersionId` alongside immutable `formAnswersJson` snapshots.

---

## 2. Refactored Persistence Architecture

```mermaid
classDiagram
    class JobApplication {
        +Long id
        +Long userId
        +Long jobId
        +Long companyId
        +Long resumeDocumentId
        +Long formVersionId
        +String formAnswersJson
        +List~ApplicationStatusHistory~ statusHistory
        +List~CandidateEvaluation~ evaluations
    }
    class Interview {
        +Long id
        +Long applicationId
        +InterviewRound round
        +InterviewStatus status
    }
    class CompanyMember {
        +Long id
        +Long userId
        +Long companyId
        +Long invitedByUserId
        +CompanyMember reportsTo
    }
    class UserProfile {
        +Long id
        +Long userId
        +String firstName
        +String lastName
    }
    JobApplication ..> Interview : Referenced via applicationId (No Cascade)
    JobApplication ..> UserProfile : Referenced via userId
    CompanyMember ..> UserProfile : Referenced via userId
```
