# Module 25: Offer Generation, Compensation Rules & Approval Management

## 1. Executive Summary

Module 25 implements enterprise-grade offer generation, compensation validation, and offer approval workflows in HirrApp. Building upon the verified hiring decisions produced by Module 24, Module 25 establishes a robust, auditable bridge between final hiring authority and candidate offer delivery (Module 26).

Key capabilities delivered by Module 25 include:
- **Strict Offer Eligibility**: Direct verification against Module 24's `OfferEligibilityResponse`, ensuring only candidates in `ApplicationStatus.OFFER` backed by an approved, active `HiringDecision` can receive an offer.
- **Authoritative Compensation Validation**: Formal rules engine verifying base salary, currency, pay period, sign-on bonus, variable compensation, equity grants, and expiration dates against the job posting's configured salary ranges (`salaryMin` to `salaryMax`).
- **Compensation Exception Workflow**: Mandatory justification and executive approval required whenever proposed compensation deviates from established pay bands or currencies.
- **Multi-Level Approval & Separation of Duties**: Strict anti-self-approval rule prohibiting recruiters or hiring managers from approving offers they authored, requiring review by authorized company administrators (`COMPANY_ADMIN`, `COMPANY_OWNER`).
- **Immutable Audit Trail & Versioning**: Complete action ledger tracking drafts, submissions, approvals, rejections, revisions, and supersession with bidirectional lineage pointers.
- **Pure-Java PDF Offer Letter Generation**: Generation of standard PDF-1.4 employment agreements integrated seamlessly into HirrApp's Module 19 document storage.
- **Downstream Readiness Contract**: Dedicated delivery eligibility contract (`OfferDeliveryEligibilityResponse`) governing Module 26 offer distribution.

---

## 2. Architectural Placement & System Dependencies

```mermaid
flowchart TD
    subgraph Predecessor Modules
        M14[Module 14: Job Postings & Salary Ranges]
        M15[Module 15: Candidate Applications]
        M23[Module 23: Interview Scorecards & Evaluations]
        M24[Module 24: Hiring Decisions & Approvals]
    end

    subgraph Module 25: Offer Engine
        Eligibility[Offer Eligibility Engine]
        CompEngine[Compensation Rules Engine]
        OfferService[Job Offer Service]
        ApprovalEngine[Separation of Duties & Approval Flow]
        PdfGen[Offer Letter PDF-1.4 Generator]
        AuditLedger[Job Offer Action Ledger]
    end

    subgraph Shared & Downstream Modules
        M19[Module 19: Application Document Store]
        M26[Module 26: Candidate Offer Delivery & Signatures]
    end

    M24 -->|OfferEligibility Contract| Eligibility
    M14 -->|Salary Min / Max & Currency| CompEngine
    Eligibility --> OfferService
    CompEngine --> OfferService
    OfferService --> ApprovalEngine
    ApprovalEngine --> AuditLedger
    OfferService --> PdfGen
    PdfGen --> M19
    OfferService -->|OfferDeliveryEligibility Contract| M26
```

---

## 3. High-Level Architecture Components

1. **`CompensationRulesEngine` & `CompensationRulesEngineImpl`**:
   - Validates total target compensation, positive monetary amounts, date validity, and band adherence.
   - Detects out-of-band packages and mandates documented exception reasons.

2. **`JobOfferService` & `JobOfferServiceImpl`**:
   - Manages draft creation, formal submission, approvals, rejections, revision returns, and supersessions.
   - Enforces company isolation and separation-of-duties rules.

3. **`OfferLetterPdfGenerator`**:
   - Zero-dependency, pure-Java PDF-1.4 binary engine generating structured, branded offer letters with compensation breakdown, contingency clauses, and signature blocks.

4. **`JobOfferController`**:
   - Dual-mapped REST endpoints (`/api/recruitment/offers` and `/api/v1/recruitment/offers`) protected by Spring Security method authorization.

5. **`job-offers.api.js`**:
   - Vanilla JS client adapter with full token handling, company scoping, and blob downloading.

