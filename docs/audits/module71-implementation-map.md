# HirrApp Module 71 — Implementation Map
## Trust and Safety Service & Restricted Investigation Management

**Phase:** Phase 15 — Trust, Safety & Confidential Investigations  
**Module:** 71 of 120 (Phase 15 Foundational Anchor)  
**Status:** IN PROGRESS  
**Dependencies:** Existing support core infrastructure, user accounts, company accounts, job listings, and authorization framework  
**Downstream Boundary:** Modules 72–75 (No premature creation of fraudulent job engines, harassment reporting, evidence custody, or appeal analytics)

---

### 1. Architectural Overview & Deliverables Map

Module 71 establishes HirrApp's foundational Trust and Safety case-management capability. It provides a secure, auditable, and restricted investigation system for receiving, registering, classifying, assigning, investigating, tracking, and resolving trust-and-safety cases concerning users, companies, recruiters, job listings, and platform entities.

```
+---------------------------------------------------------------------------------------------------+
| Module 71: Trust and Safety Service & Restricted Investigation Management                         |
+---------------------------------------------------------------------------------------------------+
|  1. Foundational Case Registration & Lifecycle Management:                                        |
|     - Unique investigation reference format: TSI-YYYY-XXXX                                        |
|     - 10 Discrete investigation states: OPEN, AWAITING_TRIAGE, ASSIGNED, IN_INVESTIGATION,        |
|       AWAITING_INTERNAL_REVIEW, AWAITING_EXTERNAL_INFO, ESCALATED, RESOLVED, CLOSED, REOPENED      |
|     - Controlled transition validation matrix enforcing valid state progression                   |
|     - Controlled classification (Recruitment Integrity, User Safety, Company Conduct, etc.)       |
|     - Severity (LOW, MEDIUM, HIGH, CRITICAL) and Priority (LOW, MEDIUM, HIGH, URGENT)             |
|     - Confidentiality tiering (STANDARD_INTERNAL, CONFIDENTIAL, HIGHLY_RESTRICTED)               |
|                                                                                                   |
|  2. Strict Object-Level Authorization & Access Control:                                           |
|     - Dedicated Trust & Safety roles: ROLE_TRUST_SAFETY_SPECIALIST, ROLE_TRUST_AND_SAFETY_SPECIALIST|
|     - Elevated support roles: ROLE_SUPPORT_MANAGER, ROLE_SUPPORT_ADMIN, ROLE_SUPER_ADMIN          |
|     - Strict isolation: general support agents, company owners, recruiters, and candidates        |
|       have ZERO visibility or access into restricted Trust & Safety investigations                |
|     - Auditor Zero-Mutation Guard: ROLE_SUPPORT_AUDITOR and ROLE_SUPPORT_QUALITY_AUDITOR          |
|       have read-only access (no creation, assignment, transition, closure, notes, overrides)      |
|                                                                                                   |
|  3. Conflict-of-Interest Safeguards & Audited Overrides:                                          |
|     - Detection when an investigator is assigned to an investigation involving themselves or a    |
|       company they own or administer                                                              |
|     - Hard block on conflicting assignment unless accompanied by explicit manager-level override  |
|     - Comprehensive audit logging of flagged conflicts and override justifications                |
|                                                                                                   |
|  4. Restricted Queues & Investigator Workspaces:                                                  |
|     - 8 Dedicated queues: UNASSIGNED, MY_ASSIGNMENTS, TEAM_INVESTIGATIONS, AWAITING_REVIEW,       |
|       ESCALATED, OVERDUE, RECENTLY_UPDATED, REOPENED                                              |
|     - Dynamic SLA tracking, due date monitoring, and overdue investigation detection              |
|                                                                                                   |
|  5. Investigation Notes & Evidence Reference Tracking:                                            |
|     - Confidential, immutable investigation notes with sensitive credential/secret redaction      |
|     - Related platform entity tracking (USER, COMPANY, JOB, RECRUITER, SUPPORT_CASE)              |
|     - Preliminary evidence reference cataloging (URI, hash, metadata) without duplicating blobs   |
|                                                                                                   |
|  6. Controlled Closure & Authorized Reopening:                                                    |
|     - Mandatory closure categorization (POLICY_ENFORCED, NO_VIOLATION_FOUND, etc.) and resolution |
|     - Authorized reopening workflow preserving historical closure details and auditing reasons    |
|                                                                                                   |
|  7. Tamper-Resistant Audit Trail & Confidential Notifications:                                    |
|     - Append-only audit events tracking every assignment, note, status change, and escalation      |
|     - Minimalist notifications without leaking sensitive victim or investigation details          |
+---------------------------------------------------------------------------------------------------+
```

---

### 2. Component Deliverable Mapping

| Component | Target File | Responsibility |
|:---|:---|:---|
| **Architecture Specification** | `src/main/resources/architecture/trust-safety-investigation-catalog.json` | Formal specification, state machine, classifications, and security policies |
| **Database Migration** | `src/main/resources/db/manual/V282_1__trust_and_safety_service_and_restricted_investigation_management.sql` | Tables: `trust_safety_investigations`, `trust_safety_investigation_assignments`, `trust_safety_investigation_notes`, `trust_safety_related_entities`, `trust_safety_evidence_references`, `trust_safety_audit_events` |
| **Domain Entities** | `com.hyrrapp.modules.support.trustsafety.entity.*` | `TrustSafetyInvestigationEntity`, `TrustSafetyInvestigationAssignmentEntity`, `TrustSafetyInvestigationNoteEntity`, `TrustSafetyRelatedEntity`, `TrustSafetyEvidenceReferenceEntity`, `TrustSafetyAuditEventEntity` |
| **JPA Repositories** | `com.hyrrapp.modules.support.trustsafety.repository.*` | `TrustSafetyInvestigationRepository`, `TrustSafetyInvestigationAssignmentRepository`, `TrustSafetyInvestigationNoteRepository`, `TrustSafetyRelatedEntityRepository`, `TrustSafetyEvidenceReferenceRepository`, `TrustSafetyAuditEventRepository` |
| **DTO Layer** | `com.hyrrapp.modules.support.trustsafety.dto.*` | Registration, assignment, note, status transition, closure, reopening, dashboard stats, queue search DTOs |
| **Secret Sanitizer** | `com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer.java` | Redacts Bearer tokens, passwords, API keys, and sensitive auth data in notes & summaries |
| **Security Evaluator** | `com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator.java` | Trust & Safety authorization checks, Auditor Zero-Mutation Guard, and Confidentiality evaluation |
| **Service Layer** | `com.hyrrapp.modules.support.trustsafety.service.*` | `TrustSafetyInvestigationService`, `TrustSafetyAuditService`, `TrustSafetyNotificationService` & implementations |
| **REST Controllers** | `com.hyrrapp.modules.support.trustsafety.controller.*` | `TrustSafetyInvestigationController`, `TrustSafetyDashboardController` |
| **Frontend Workspace** | `frontend/app/trust-safety-specialist/*` | KPI dashboard, 8 queue tabs, search & filter bar, investigation detail drawer, assignment/closure/note modals |
| **Automated Tests** | `src/test/java/com/hyrrapp/modules/support/trustsafety/TrustAndSafetyInvestigationTest.java` | 10 unit & security test cases verifying registration, transitions, conflict detection, auditor guard, isolation |
| **Acceptance Suite** | `frontend/tests/module71-trust-safety-restricted-investigations.test.mjs` | 20 executable acceptance criteria verifying full-stack contract and workflows |
| **Implementation Report** | Artifact `module71-final-implementation-report.md` | Formal Section 24 report detailing architecture, security, API endpoints, schema, and test outcomes |

