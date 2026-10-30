# HirrApp Module 10 — Implementation Handoff Standard & Execution Protocol

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-implementation-handoff-standard.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Technical Program Manager & Engineering Governance Lead  

---

## 1. Operating Protocol for Downstream Implementation Agents

Beginning in **Module 11**, engineering work shifts from architectural analysis and specification to hands-on software implementation across backend Java, PostgreSQL migrations, and frontend JavaScript.

To maintain architectural integrity, prevent regressions, and ensure traceable execution, every coding agent assigned to Modules 11 through 45 MUST follow the **Fifteen-Step Execution Protocol**:

```
[ STEP 01: Read Canonical Module Prompt & Context ]
                       |
                       v
[ STEP 02: Read Relevant Upstream Module Documents (Modules 01 - 10) ]
                       |
                       v
[ STEP 03: Inspect Current Repository & Working-Tree Changes ]
                       |
                       v
[ STEP 04: Identify Existing Implementations, Entities & Repositories to REUSE ]
                       |
                       v
[ STEP 05: Confirm Approved Scope, Exclusions, and Preconditions ]
                       |
                       v
[ STEP 06: Check for Unresolved Decisions or Blockers (STOP IF BLOCKED) ]
                       |
                       v
[ STEP 07: Plan the Smallest Coherent Change Set ]
                       |
                       v
[ STEP 08: Implement ONLY the Approved Module Scope (Zero Premature Scope Creep) ]
                       |
                       v
[ STEP 09: Author Automated Unit, MockMvc & Concurrency Tests ]
                       |
                       v
[ STEP 10: Verify Security, Multi-Tenant Isolation & Data Integrity Rules ]
                       |
                       v
[ STEP 11: Execute Safe Verification Commands (mvn clean test-compile / mvn test) ]
                       |
                       v
[ STEP 12: Inspect Git Diff (git status / git diff) ]
                       |
                       v
[ STEP 13: Report All Changed Files, Exact Commands & Real Exit Codes ]
                       |
                       v
[ STEP 14: Author Required Module Documentation Deliverables ]
                       |
                       v
[ STEP 15: Record Residual Risks & Handoff to Next Sequential Module ]
```

---

## 2. Mandatory Scope-Control & Boundary Rules

1. **Strict Sequential Progression:** Modules must be implemented in numerical order (Module 11, then 12, then 13, etc.). Skipping ahead or bundling multiple modules together without explicit user authorization is strictly forbidden.
2. **Reuse Before Re-implementing:** If a repository, DTO, entity, or service already exists (e.g. `JobApplicationRepository`, `TransactionalOutboxService`, `IdempotencyService`), the agent MUST reuse it. Creating redundant shadow classes (e.g. `Application2Controller`, `NewJobApplication`) is prohibited.
3. **Preserve Working Functionality:** Existing working features and the compilation baseline (`627 test sources`) must remain green. Any changes that break existing tests must be resolved before completing the module.

---

## 3. Mandatory Completion Report Schema

Every implementation module must output a standardized completion report (`docs/architecture/recruitment/module-XX/module-XX-completion-report.md`) containing the following sections:

```markdown
# Module XX Completion Report: [Canonical Module Name]

## 1. Executive Summary & Scope Completed
- Detailed summary of work performed within approved scope.
- Explicit list of excluded downstream capabilities.

## 2. Existing Code Reused vs. New Implementations
- Reused classes, entities, and services.
- Newly added entities, DTOs, controllers, and services.

## 3. Database & Migration Impact
- DDL scripts created or executed.
- Confirmation of PostgreSQL port 5432 preservation.
- Zero DROP or TRUNCATE verification.

## 4. Security & Tenant Isolation Verification
- Proof of company_id enforcement on new queries.
- Role-based authorization and anti-IDOR checks applied.

## 5. Empirical Verification Evidence
- Exact CLI commands executed (e.g. `mvn test -Dtest=...`).
- Exact exit codes (must be 0).
- Test counts: Total, Passed, Failed, Skipped.

## 6. Changed Files Register
- Complete list of added, modified, or deleted files.

## 7. Residual Risks & Next Module Handoff
- Known limitations.
- Confirmation of handoff to next sequential module.
```

---

**Next Artifact:** `module-10-architecture-and-implementation-acceptance-checklist.md`

