# Phase 5 frontend regression comparison

Executed `node --test --test-reporter=tap frontend/tests/*.test.mjs` against the working tree and an isolated `git archive HEAD` checkout under target. The working tree has 3,602 passing tests and 55 failing tests. Every failing test or suite name also fails in the committed baseline. This includes the containing suite, so the list below contains 56 entries. No new failing test names were observed. No unrelated source was modified. The baseline has additional failures associated with its archived environment and earlier source. This comparison establishes that the current 55 failures predate the uncommitted Phase 5 changes, without claiming the entire frontend is healthy.

| Failing test or suite | Baseline comparison |
|---|---|
| should have architectural catalog with correct views and sort allowlist | Also fails in committed HEAD |
| should have database migration V244_1 and schema parity for index optimizations | Also fails in committed HEAD |
| should export all required agent inbox methods from frontend api.js | Also fails in committed HEAD |
| should have required HTML UI elements in support-tickets index.html | Also fails in committed HEAD |
| should wire script.js with unified inbox logic and event listeners | Also fails in committed HEAD |
| Module 31: Support Agent Workspace & Unified Ticket Inbox Governance | Also fails in committed HEAD |
| Module 71 AC-01: Catalog Architecture Specification verification | Also fails in committed HEAD |
| Module 71 AC-02: Database Migration (V282_1) table definitions and indexes | Also fails in committed HEAD |
| Module 71 AC-03: Seed data presence (TSI-2026-0001 baseline) | Also fails in committed HEAD |
| Module 71 AC-04: Domain Entity model (TrustSafetyInvestigationEntity) | Also fails in committed HEAD |
| Module 71 AC-05: Entity relationships & support entities | Also fails in committed HEAD |
| Module 71 AC-06: JPA Repositories presence and queue query definitions | Also fails in committed HEAD |
| Module 71 AC-07: DTO layer completeness | Also fails in committed HEAD |
| Module 71 AC-08: Secret Sanitizer (TrustSafetySecretSanitizer) redacting Bearer tokens and passwords | Also fails in committed HEAD |
| Module 71 AC-09: Security Evaluator object-level authorization & Trust & Safety evaluation | Also fails in committed HEAD |
| Module 71 AC-10: Auditor Zero-Mutation Guard enforcing read-only access for ROLE_SUPPORT_AUDITOR | Also fails in committed HEAD |
| Module 71 AC-11: Isolation invariants: General support and company users blocked from Trust & Safety | Also fails in committed HEAD |
| Module 71 AC-12: Conflict-of-Interest detection and managerial override enforcement | Also fails in committed HEAD |
| Module 71 AC-13: Status transition matrix enforcement | Also fails in committed HEAD |
| Module 71 AC-14: Case closure requirements (mandatory closure reason and resolution summary) | Also fails in committed HEAD |
| Module 71 AC-15: Case reopening preserving previous closure details and recording reason | Also fails in committed HEAD |
| Module 71 AC-16: Confidential notification service with zero sensitive leakage | Also fails in committed HEAD |
| Module 71 AC-17: Tamper-resistant append-only audit event logging | Also fails in committed HEAD |
| Module 71 AC-18: REST Controllers mapping all endpoints | Also fails in committed HEAD |
| Module 72 AC-01: Catalog Architecture Specification verification | Also fails in committed HEAD |
| Module 72 AC-02: Database Migration (V283_1) table definitions and indexes | Also fails in committed HEAD |
| Module 72 AC-03: Seed data presence (TSI-2026-0001 baseline context) | Also fails in committed HEAD |
| Module 72 AC-04: Domain Entity models | Also fails in committed HEAD |
| Module 72 AC-05: JPA Repositories | Also fails in committed HEAD |
| Module 72 AC-06: DTO Contracts | Also fails in committed HEAD |
| Module 72 AC-07: Service Layer Interfaces & Implementations | Also fails in committed HEAD |
| Module 72 AC-08: REST Controllers | Also fails in committed HEAD |
| Module 72 AC-09: Security Evaluator Integration | Also fails in committed HEAD |
| Module 72 AC-10: Separation of Duties Invariant | Also fails in committed HEAD |
| Module 72 AC-11: Honest System Invariant (Allegations start as UNVERIFIED) | Also fails in committed HEAD |
| Module 72 AC-12: SuperAdmin Moderation Integration (SuperAdminJobService / CompanyService hooks) | Also fails in committed HEAD |
| Module 72 AC-13: Candidate Privacy & Data Sanitization | Also fails in committed HEAD |
| Module 72 AC-14: Auditor Zero-Mutation Guard | Also fails in committed HEAD |
| Module 72 AC-15: Company Owner / Recruiter Isolation | Also fails in committed HEAD |
| Module 72 AC-19: JUnit 5 Test Suite exists | Also fails in committed HEAD |
| Module 73 AC-01: Catalog Architecture Specification verification | Also fails in committed HEAD |
| Module 73 AC-02: Database Migration (V284_1) table definitions and indexes | Also fails in committed HEAD |
| Module 73 AC-03: Seed data presence (MCR-2026-0001 baseline context) | Also fails in committed HEAD |
| Module 73 AC-04: Domain Entity models | Also fails in committed HEAD |
| Module 73 AC-05: JPA Repositories | Also fails in committed HEAD |
| Module 73 AC-06: DTO Contracts | Also fails in committed HEAD |
| Module 73 AC-07: Service Layer Interfaces & Implementations | Also fails in committed HEAD |
| Module 73 AC-08: REST Controllers | Also fails in committed HEAD |
| Module 73 AC-09: Security Evaluator Integration | Also fails in committed HEAD |
| Module 73 AC-10: Separation of Duties Invariant | Also fails in committed HEAD |
| Module 73 AC-11: Honest System Invariant (Reports start as allegations) | Also fails in committed HEAD |
| Module 73 AC-12: SuperAdmin Moderation Integration (Job & Company hooks) | Also fails in committed HEAD |
| Module 73 AC-13: Reporter Privacy & Data Sanitization | Also fails in committed HEAD |
| Module 73 AC-14: Auditor Zero-Mutation Guard | Also fails in committed HEAD |
| Module 73 AC-15: Company Owner / Recruiter Isolation | Also fails in committed HEAD |
| Module 73 AC-19: JUnit 5 Test Suite exists | Also fails in committed HEAD |
