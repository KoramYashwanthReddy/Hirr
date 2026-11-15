# HirrApp Enterprise Support System — Support Role Implementation Specification, UI Scope Definition & Acceptance Criteria

**Document ID:** `SRUI-SPEC-005`  
**Module:** MODULE SRUI-05 — Support Role Implementation Specification, UI Scope Definition & Acceptance Criteria  
**Specification Date:** 2026-11-14  
**Author Roles:** Senior Enterprise Software Architect, Java 21 / Spring Boot Engineer, Spring Security Specialist, PostgreSQL Database Architect, Frontend Integration Architect, RBAC Security Engineer, Quality Assurance Architect  
**Scope:** Canonical, implementation-ready contract governing support roles, granular permissions, multi-tenant scopes, backend authorization enforcement, frontend UI integration, database evolution, security test matrices, and execution sequencing for SRUI-06 through SRUI-20 across Modules 1–40.  
**Operational Status:** APPROVED IMPLEMENTATION CONTRACT — PLANNING & SPECIFICATION ONLY (NO CODE MUTATIONS)  

---

## 1. Executive Summary & Evidence Classification Baseline

This specification establishes the authoritative implementation contract for integrating enterprise support roles, fine-grained permissions, and role-aware UI surfaces across the **HirrApp recruitment platform**. It consolidates, validates, and refines the findings and design artifacts delivered in **SRUI-01**, **SRUI-02**, **SRUI-03**, and **SRUI-04**.

### 1.1 Strict Evidence Classification Standard
Every architectural decision, role definition, permission concept, and implementation requirement in this specification is tagged with an authoritative classification:

| Evidence Tag | Definition | Usage Context |
|---|---|---|
| `VERIFIED_EXISTING` | Backed by explicit repository code, database schema, or automated tests in Modules 1–40. | Production entities, controllers, migrations, frontend views. |
| `APPROVED_DESIGN` | Formally approved in SRUI-01 through SRUI-04 as the target implementation standard. | Canonical 5-role catalog, 25-permission taxonomy, scope engine. |
| `PROPOSED_NOT_APPROVED` | Candidate proposal requiring architectural resolution before implementation. | Experimental or unverified role variations. |
| `MISSING_IMPLEMENTATION` | Essential capability required for enterprise operation that does not yet exist. | `UserPrincipal` support role bridge, company ticket endpoint. |
| `UNVERIFIED` | Inconclusive repository evidence; runtime behavior cannot be proven from code alone. | External SMTP mail delivery, live ClamAV daemon connectivity. |
| `DEFERRED_TO_FUTURE_MODULE` | Belongs to original Modules 41–120; explicitly excluded from prerequisite track. | Billing dispute triage, fraud investigations, live chat, SLAs. |
| `NOT_REQUIRED` | Documented analysis proves the capability is redundant or contraindicated. | Standalone `HR` role, standalone `ESCALATION_MANAGER` role. |

---

## 2. Repository & Documentation Reconciliation

### 2.1 Reconciled Codebase Facts (Modules 1–40)
- **Monolithic Topology (`VERIFIED_EXISTING`):** HirrApp operates as a modular monolith in `careertrack-backend` (`src/main/java/com/hyrrapp/modules/`) with 15 optional reactor submodules in `services/`.
- **Runtime Environment (`VERIFIED_EXISTING`):** OpenJDK 21 LTS, Spring Boot 4.1.1, Spring Security 6.x, JJWT 0.12.6, Hibernate 6.x, PostgreSQL JDBC 42.x, HikariCP (`pom.xml`).
- **Support Domain Package (`VERIFIED_EXISTING`):** `com.hyrrapp.modules.support` spanning 30 functional subpackages, 42 REST controllers exposing 120+ endpoints, and 53 backend test suites.
- **Persistence Foundation (`VERIFIED_EXISTING`):** 48 relational support tables established across 26 versioned migrations (`V228_1` through `V253_1`) in strict parity with `schema.sql`.
- **Frontend Workspaces (`VERIFIED_EXISTING`):** Static ES-modules in `frontend/`:
  1. `frontend/app/admin/support-tickets/`: Production Agent Workspace and Unified Inbox (`index.html`, `script.js`, `api.js`, `style.css`).
  2. `frontend/app/user/help/`: Production Customer Help Center Portal (`help.html`, `help.js`, `customer-support-portal.api.js`).
  3. `frontend/app/admin/support/`: Platform Support Audit Dashboard (`index.html`, `script.js`, `api.js`).

### 2.2 Critical Pre-Implementation Blockers Identified
1. **`UserPrincipal` Authority Disconnect (`MISSING_IMPLEMENTATION` - SEC-01):** The canonical `Role` enum in `[Role.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/entity/Role.java)` lacks support roles. `[UserPrincipal.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java)` does not resolve authorities from `support_role_assignments`, forcing support agents to rely on platform `ADMIN` privileges. Handed off to **SRUI-07**.
2. **Missing Server-Side Company Verification (`MISSING_IMPLEMENTATION` - SEC-02):** `SupportTicketServiceImpl.createTicket()` accepts client-supplied `companyId` without asserting that caller holds an active `CompanyMember` record for that tenant. Handed off to **SRUI-10**.
3. **Company Owner Support Visibility Gap (`MISSING_IMPLEMENTATION` - SEC-03):** Ticket retrieval only checks `isOwner = ticket.requesterUserId == caller.id`. Company owners have no endpoint to inspect company-wide cases. Handed off to **SRUI-12**.

---

## 3. Final Support Role Catalog Specification

### 3.1 Reconciled Platform Identities (`VERIFIED_EXISTING`)

```
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                        PLATFORM IDENTITIES & SUPPORT PARTICIPATION                     │
├────────────────────┬──────────────┬─────────────────────────────┬──────────────────────┤
│ Platform Role      │ Scope Level  │ Support Interaction Mode    │ Permitted Support Ops│
├────────────────────┼──────────────┼─────────────────────────────┼──────────────────────┤
│ USER (Candidate)   │ Personal     │ Customer Requester          │ Intake, reply, CSAT  │
│ COMPANY_OWNER      │ Company      │ Enterprise Customer Owner   │ Company case intake  │
│ COMPANY_ADMIN      │ Company      │ Enterprise Customer Admin   │ Company case intake  │
│ RECRUITER          │ Company      │ Staff Customer Requester    │ Recruiter disputes   │
│ HIRING_MANAGER     │ Company      │ Hiring Customer Requester   │ Interview tech cases │
│ INTERVIEWER        │ Resource     │ Restricted Customer         │ Video/calendar help  │
│ MODERATOR          │ Global       │ Verification Reviewer       │ Mod 19 challenge read│
│ ADMIN              │ Global       │ Platform Operator           │ Full audit logging   │
│ SUPER_ADMIN        │ Root         │ Root Governance             │ Approve Admin grants │
│ HR                 │ NONE         │ ABSENT — NOT IMPLEMENTED    │ Absorbed by Recruiter│
└────────────────────┴──────────────┴─────────────────────────────┴──────────────────────┘
```

### 3.2 Canonical Support Roles Specification (`APPROVED_DESIGN`)

#### Role 1: `ROLE_SUPPORT_AGENT` (Tier 1 Frontline Support Agent)
- **Classification:** `APPROVED_DESIGN` (`CREATE_NEW_SUPPORT_ROLE`)
- **Business Purpose:** Frontline case intake, ticket categorization, customer conversation replies, internal notes collaboration, and routine case resolution.
- **Allowed Scope:** Assigned cases and unassigned tickets within active queue memberships (`support_queue_memberships`).
- **Forbidden Actions:** Cannot modify queue configurations or routing rules; cannot transfer tickets across queues without managerial approval; cannot apply legal retention holds; cannot delete or close tickets without resolution summaries; zero access to unredacted credit card PANs or platform administration.
- **Permission Groups:** `support.ticket.read`, `support.ticket.create`, `support.ticket.update`, `support.ticket.self_assign`, `support.conversation.read`, `support.conversation.reply`, `support.internal_note.read`, `support.internal_note.create`, `support.attachment.read`, `support.attachment.upload`, `support.workload.self`, `support.reply.use`.
- **UI Surfaces:** `support-tickets/index.html` (Views: `assigned-me`, `unassigned`, `follow-up`, `closed`).
- **Backend Guard:** `@PreAuthorize("hasRole('SUPPORT_AGENT')")` + queue scoping in service layer.

#### Role 2: `ROLE_SUPPORT_SPECIALIST` (Tier 2 Technical Support Specialist)
- **Classification:** `APPROVED_DESIGN` (`CREATE_NEW_SUPPORT_ROLE`)
- **Business Purpose:** Technical issue investigation, stacktrace and error analysis, attachment malware and sensitive PAN re-scanning, customer identity challenge inspection, and SLA escalation handling.
- **Allowed Scope:** Technical queues, escalated cases, and company-scoped diagnostic contexts.
- **Forbidden Actions:** Read-only access to customer payment ledger; cannot alter support role grants; cannot alter tenant isolation security policies; cannot purge retention archives.
- **Permission Groups:** All Agent permissions plus `support.ticket.escalate`, `support.attachment.rescan`, `support.evidence.read`, `support.audit.read`.
- **UI Surfaces:** `support-tickets/index.html` (Views: `priority`, `escalated`, plus diagnostic inspection panels).
- **Backend Guard:** `@PreAuthorize("hasRole('SUPPORT_SPECIALIST')")`.

#### Role 3: `ROLE_SUPPORT_MANAGER` (Tier 3 Support Operations & Escalation Manager)
- **Classification:** `APPROVED_DESIGN` (`CREATE_NEW_SUPPORT_ROLE`)
- **Business Purpose:** Operational queue oversight, cross-queue ticket transfers, agent capacity management, availability status overrides, team workload balancing, ticket closure authorization, and legal retention holds.
- **Allowed Scope:** Department, team, and queue scope across all support operations.
- **Forbidden Actions:** Cannot grant `ROLE_SUPPORT_ADMIN` or platform `ROLE_SUPER_ADMIN`; dual-control authorization required for customer data purges; cannot bypass ClamAV malware quarantine.
- **Permission Groups:** All Specialist permissions plus `support.ticket.assign`, `support.ticket.close`, `support.workload.read`, `support.workload.manage`, `support.retention.manage`, `support.team.manage`.
- **UI Surfaces:** `support-tickets/index.html` (`tab-team-workload`, transfer dialog box, retention modal).
- **Backend Guard:** `@PreAuthorize("hasRole('SUPPORT_MANAGER')")`.

#### Role 4: `ROLE_SUPPORT_ADMIN` (Tier 4 Support Operations Administrator)
- **Classification:** `APPROVED_DESIGN` (`CREATE_NEW_SUPPORT_ROLE`)
- **Business Purpose:** Lifecycle management of support roles (`support_role_assignments`), queue definitions, routing rule priority trees, response templates, and team hierarchies.
- **Allowed Scope:** Global support domain administration.
- **Forbidden Actions:** Self-assignment strictly prohibited; role grants must be approved by `SUPER_ADMIN`; all operations immutably audited to `support_role_audit_log`.
- **Permission Groups:** All Manager permissions plus `support.queue.manage`, `support.reply.manage`, `support.identity.manage`, `support.authorization.manage`.
- **UI Surfaces:** Platform Admin workspace and support configuration modals.
- **Backend Guard:** `@PreAuthorize("hasRole('SUPPORT_ADMIN')")`.

#### Role 5: `ROLE_SUPPORT_AUDITOR` (Compliance & Quality Assurance Auditor)
- **Classification:** `APPROVED_DESIGN` (`CREATE_NEW_SUPPORT_ROLE`)
- **Business Purpose:** Independent quality inspection, SLA breach auditing, attachment evidence integrity verification, and access denial log reviews.
- **Allowed Scope:** Global read-only across all support tickets, conversations, notes, attachments, and audit trails.
- **Forbidden Actions:** Strictly ZERO mutation permissions. Cannot post replies or notes, cannot assign or close tickets, cannot alter configuration.
- **Permission Groups:** `support.dashboard.read`, `support.ticket.read`, `support.conversation.read`, `support.internal_note.read`, `support.attachment.read`, `support.evidence.read`, `support.audit.read`.
- **UI Surfaces:** Read-only mode across `support-tickets/index.html` and `admin/support/` with all mutation buttons hidden.
- **Backend Guard:** `@PreAuthorize("hasRole('SUPPORT_AUDITOR')")`.

### 3.3 Reconciled Role Candidates Summary
- **`SUPPORT_TEAM_LEAD`:** `APPROVED_DESIGN` (`REPRESENT_AS_SCOPED_ASSIGNMENT` via `support_teams.lead_user_id`).
- **`ESCALATION_MANAGER`:** `APPROVED_DESIGN` (`REPRESENT_AS_PERMISSION` via `support.ticket.escalate`).
- **`BILLING_SUPPORT_SPECIALIST`:** `DEFERRED_TO_FUTURE_MODULE` (Handled in 1–40 via `SKILL-BILLING-PAYMENTS`).
- **`TRUST_SAFETY_SPECIALIST`:** `DEFERRED_TO_FUTURE_MODULE` (Handled via Module 19 verification policies).
- **`CUSTOMER_SUCCESS_MANAGER` & `MAJOR_INCIDENT_MANAGER`:** `DEFERRED_TO_FUTURE_MODULE` (Post-40 roadmap).

---

## 4. Final Permission Catalog Specification

Every permission conforms to the canonical standard `support.<domain>.<action>`:

```
┌────────────────────────────────────────────────────────────────────────┐
│                      SUPPORT PERMISSION DOMAINS                        │
├─────────────────┬───────────┬──────────────────────────────────────────┤
│ Domain          │ Count     │ Functional Scope                         │
├─────────────────┼───────────┼──────────────────────────────────────────┤
│ TICKET          │ 8 Perms   │ Creation, reading, updates, resolutions  │
│ QUEUE           │ 2 Perms   │ Queue viewing, routing administration    │
│ WORKLOAD        │ 3 Perms   │ Capacity tracking, availability toggles  │
│ CONVERSATION    │ 2 Perms   │ Customer message threads and replies     │
│ NOTE            │ 2 Perms   │ Private internal staff collaboration     │
│ ATTACHMENT      │ 3 Perms   │ File upload, download, security rescans  │
│ EVIDENCE/RET    │ 2 Perms   │ SHA-256 verification, retention holds    │
│ CONFIG/ADMIN    │ 3 Perms   │ Saved replies, role grants, audit explorer│
└─────────────────┴───────────┴──────────────────────────────────────────┘
```

### 4.1 Exhaustive Permission Specification Table

| # | Permission Identifier | Resource | Action | Business Purpose | Eligible Roles | Scope | Ownership Rule | Preconditions | Backend Enforcement | UI Consumers | Negative Cases | Audit Required | Status |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | `support.ticket.read` | Ticket | READ | View ticket metadata, timeline, status | Agent, Spec, Mgr, Admin, Auditor | Personal, Co, Queue, Global | Requester owns or Staff in queue | Ticket exists | Controller `@PreAuthorize` + Service anti-IDOR | `help.html`, `support-tickets/` | Non-owner non-staff blocked | No | `APPROVED_DESIGN` |
| 2 | `support.ticket.create` | Ticket | CREATE | Submit support inquiry | User, CoAdmin, Agent, Spec, Mgr, Admin | Personal, Co, Global | Stamped with caller ID | Valid category/subject | Controller `@PreAuthorize` + Service validation | `help.html` intake wizard | Unauthenticated blocked | Yes | `APPROVED_DESIGN` |
| 3 | `support.ticket.update` | Ticket | UPDATE | Update category, priority, custom fields | Agent, Spec, Mgr, Admin | Queue, Global | Staff in member queue | Ticket not CLOSED | Controller `@PreAuthorize` | `support-tickets/` drawer | Customer editing defect severity blocked | Yes | `APPROVED_DESIGN` |
| 4 | `support.ticket.close` | Ticket | CLOSE | Resolve ticket with resolution summary | Mgr, Admin | Org, Global | Ticket in RESOLVED state | Summary non-empty | Controller `@PreAuthorize` | `support-tickets/` drawer | Closing OPEN ticket directly blocked | Yes | `APPROVED_DESIGN` |
| 5 | `support.ticket.escalate` | Ticket | ESCALATE| Escalate ticket to Tier 2 / Manager | Spec, Mgr, Admin | Queue, Global | Ticket in member queue | Escalation reason non-empty | Controller `@PreAuthorize` | `support-tickets/` drawer | Tier 1 self-escalating unassigned blocked | Yes | `APPROVED_DESIGN` |
| 6 | `support.ticket.reopen` | Ticket | REOPEN | Reopen ticket within cooldown window | User (Requester), Agent, Mgr | Personal, Queue | Original requester only | Within 7 days of resolve | Controller `@PreAuthorize` | `help.html` tracking view | Reopening ticket past cooldown blocked | Yes | `APPROVED_DESIGN` |
| 7 | `support.ticket.self_assign`| Queue | CLAIM | Claim unassigned ticket from own queue | Agent, Spec, Mgr | Queue Scope | Agent in queue membership | Ticket unassigned | Controller `@PreAuthorize` + Queue check | `support-tickets/` inbox | Claiming ticket in unassigned queue blocked | Yes | `APPROVED_DESIGN` |
| 8 | `support.ticket.assign` | Ticket | ASSIGN | Reassign / transfer ticket to agent/queue| Mgr, Admin | Org, Global | Manager of source/target | Agent available & eligible| Controller `@PreAuthorize` | Transfer modal dialog | Transfer to non-member agent blocked | Yes | `APPROVED_DESIGN` |
| 9 | `support.queue.read` | Queue | READ | View queues, inbox pills, metrics | Agent, Spec, Mgr, Admin, Auditor | Queue, Global | Agent in queue membership | Queue active | Controller `@PreAuthorize` | Workspace header pills | Viewing unassigned queue metrics blocked | No | `APPROVED_DESIGN` |
| 10 | `support.queue.manage` | Queue | MANAGE | Create queues, routing priority rules | Admin | Global Support | None | Valid rule conditions | Controller `@PreAuthorize` | Admin Queue modal | Non-admin queue reconfiguration blocked | Yes | `APPROVED_DESIGN` |
| 11 | `support.workload.read` | Workload | READ | View agent capacity, active tickets | Mgr, Admin, Auditor | Org, Global | Manager jurisdiction | Team defined | Controller `@PreAuthorize` | `tab-team-workload` | Frontline agent viewing peer metrics blocked | No | `APPROVED_DESIGN` |
| 12 | `support.workload.manage`| Workload | MANAGE | Update capacity limit, force status | Mgr, Admin | Org, Global | Target agent in team | Capacity between 1-50 | Controller `@PreAuthorize` | Workload table actions | Exceeding max 50 capacity blocked | Yes | `APPROVED_DESIGN` |
| 13 | `support.workload.self` | Workload | SELF | Toggle personal availability status | Agent, Spec, Mgr | Personal Agent | Stamped with caller ID | Valid status enum | Controller `@PreAuthorize` | Status toggle dropdown | Toggling other agent status blocked | No | `APPROVED_DESIGN` |
| 14 | `support.conversation.read`| Message | READ | Read public conversation messages | User, Agent, Spec, Mgr, Admin, Auditor| Personal, Co, Queue, Global | Participant or queue staff | Conversation exists | Controller `@PreAuthorize` | `help.html` & `support-tickets/` | Non-participant reading thread blocked | No | `APPROVED_DESIGN` |
| 15 | `support.conversation.reply`| Message | REPLY | Post public reply to customer | User, Agent, Spec, Mgr, Admin | Personal, Co, Queue, Global | Participant or queue staff | Content non-empty | Controller `@PreAuthorize` | Composer textarea | Posting empty message blocked | Yes | `APPROVED_DESIGN` |
| 16 | `support.internal_note.read`| Note | READ | Read private internal support notes | Agent, Spec, Mgr, Admin, Auditor (Staff)| Queue, Global (Staff Only) | Caller holds support role | Note not soft-deleted | `validateSupportRole()` in Service | `support-tickets/` drawer | Customer role reading note blocked (403) | No | `APPROVED_DESIGN` |
| 17 | `support.internal_note.create`| Note | CREATE | Post private internal staff note | Agent, Spec, Mgr, Admin (Staff) | Queue, Global (Staff Only) | Caller holds support role | Content non-empty | `validateSupportRole()` in Service | `support-tickets/` drawer | Customer posting internal note blocked | Yes | `APPROVED_DESIGN` |
| 18 | `support.attachment.read`| Attachment| READ | Download verified clean attachment | User, Agent, Spec, Mgr, Admin, Auditor| Personal, Co, Queue, Global | Resource ownership verified| Scan status == 'CLEAN' | Storage service fail-closed filter | File links on both views | Downloading QUARANTINED file blocked | No | `APPROVED_DESIGN` |
| 19 | `support.attachment.upload`| Attachment| UPLOAD | Upload diagnostic screenshot / log | User, Agent, Spec, Mgr, Admin | Personal, Co, Queue, Global | Associated with valid ticket| File size <= 15MB | Multipart filter + Magic byte check | File upload dropzone | Disallowed file extension blocked | Yes | `APPROVED_DESIGN` |
| 20 | `support.attachment.rescan`| Scanner | RESCAN | Trigger on-demand malware/PAN scan | Spec, Admin | Security Pipeline | File exists | Attachment in system | Controller `@PreAuthorize` | Attachment scan badge | Frontline agent triggering rescan blocked | Yes | `APPROVED_DESIGN` |
| 21 | `support.evidence.read` | Evidence | READ | Verify SHA-256 hash & evidence log | Spec, Mgr, Admin, Auditor | Queue, Global | Ticket in member queue | Evidence record exists | Controller `@PreAuthorize` | Evidence modal dialog | Tampered file hash assertion failure | Yes | `APPROVED_DESIGN` |
| 22 | `support.retention.manage`| Policy | MANAGE | Apply / release legal retention hold | Mgr, Admin | Global Support | Ticket exists | Reason non-empty | Controller `@PreAuthorize` | Retention modal dialog | Frontline agent applying hold blocked | Yes | `APPROVED_DESIGN` |
| 23 | `support.reply.manage` | Template | MANAGE | Create, edit, publish saved replies | Admin (Global), Agent (Personal) | Global / Personal | Personal or Global Admin | Placeholders validated | Controller `@PreAuthorize` | Template editor modal | Injecting unapproved placeholders blocked | Yes | `APPROVED_DESIGN` |
| 24 | `support.identity.manage`| Role | MANAGE | Grant, suspend, revoke support roles | Admin | Global Support | Cannot self-assign | Approved by SUPER_ADMIN| Controller `@PreAuthorize` | Admin Identity view | Self-promotion blocked | Yes | `APPROVED_DESIGN` |
| 25 | `support.audit.read` | Audit | READ | Inspect access denials & security log | Spec, Mgr, Admin, Auditor | Global Support | None | Timestamp bounded | Controller `@PreAuthorize` | Audit explorer view | Non-auditor modifying audit record blocked | Yes | `APPROVED_DESIGN` |

---

## 5. Resource Scope and Authorization Contract

### 5.1 The 6 Supported Scope Boundaries (`APPROVED_DESIGN`)

```
┌────────────────────────────────────────────────────────────────────────┐
│                      RESOURCE SCOPE TAXONOMY                           │
├────────────────────┬───────────────────────────────────────────────────┤
│ Scope Boundary     │ Deterministic Evaluation Rule                     │
├────────────────────┼───────────────────────────────────────────────────┤
│ 1. PERSONAL        │ caller.userId == ticket.requesterUserId           │
│ 2. COMPANY         │ caller.activeCompanyId == ticket.companyId        │
│ 3. TEAM / QUEUE    │ ticket.queueId IN caller.assignedQueueIds         │
│ 4. ASSIGNED_RES    │ caller.userId == ticket.assignedAgentUserId       │
│ 5. RESTRICTED_RES  │ requires explicit clearance tag + security audit  │
│ 6. GLOBAL          │ caller holds ROLE_SUPPORT_ADMIN / SUPER_ADMIN     │
└────────────────────┴───────────────────────────────────────────────────┘
```

### 5.2 10-Step Authorization Evaluation Algorithm (`APPROVED_DESIGN`)
Every incoming request to a protected support resource executes the following 10-step pipeline:
1. **Authentication Check:** Assert principal is non-null and authenticated (`SecurityContextHolder`). Fail -> `401 Unauthorized`.
2. **Platform Maintenance Check:** Evaluate `PlatformMaintenanceFilter`. If maintenance mode active and non-admin -> `503 Service Unavailable`.
3. **Role Authority Resolution:** Extract `GrantedAuthority` set from `UserPrincipal` (including bridged `ROLE_SUPPORT_*` authorities).
4. **Endpoint Role Match:** Evaluate URL security rules in `SecurityConfig`. Fail -> `403 Forbidden`.
5. **Tenant Context Verification:** If request contains company scoping, validate caller membership via `TenantAuthorizationService`. Fail -> `403 Forbidden`.
6. **Resource Existence Check:** Retrieve target resource (ticket, attachment, note) from database. Missing -> `404 Not Found`.
7. **Resource Scope Resolution:** Determine effective resource scope (`PERSONAL`, `COMPANY`, `QUEUE`, `GLOBAL`).
8. **Permission Evaluation:** Invoke `SupportSecurityEvaluator.hasPermission(permissionId, scopeType, scopeId)`. Fail -> `403 Forbidden`.
9. **State Precondition Check:** Assert resource is in valid state (e.g., ticket not CLOSED for editing; file not QUARANTINED for download). Fail -> `400 Bad Request` or `403 Forbidden`.
10. **Immutable Audit Trail:** If permission specifies `requires_audit == true`, record immutable entry in `support_role_audit_log` or `support_access_denials`.

### 5.3 Mandatory Security Invariants (`APPROVED_DESIGN`)
- **INV-01 (Anti-IDOR):** A user cannot access another user's personal ticket without explicit authorization. Violations return `404 Not Found` to prevent enumeration.
- **INV-02 (Tenant Boundary):** Company membership in Company A grants zero access to Company B.
- **INV-03 (Staff Isolation):** Internal notes and discussion replies are never exposed through customer-facing APIs or responses.
- **INV-04 (Fail-Closed Quarantine):** Attachments flagged as `QUARANTINED` or `INFECTED` cannot be downloaded by agents or customers under any circumstances.
- **INV-05 (Staff Download Guard):** Attachments flagged as `is_internal = true` can only be downloaded by verified support staff.
- **INV-06 (Queue Confinement):** Frontline agents can only view tickets routed to queues of which they are active members in `support_queue_memberships`.
- **INV-07 (No Unlogged Admin Bypass):** Platform administrators (`ADMIN`, `SUPER_ADMIN`) accessing customer cases generate an immutable audit log entry.
- **INV-08 (Auditor Read-Only):** `ROLE_SUPPORT_AUDITOR` possesses zero write or mutation privileges.
- **INV-09 (Self-Assignment Prohibition):** An administrator cannot assign support roles to their own account.
- **INV-10 (Instant Revocation):** Role revocation immediately invalidates cached authorization decisions in `SupportAuthorizationService`.
- **INV-11 (UI Non-Authoritative):** UI button visibility is never treated as a substitute for server-side authorization enforcement.

---

## 6. Modules 1–40 Implementation Readiness Classifications

Every canonical module from Phase 1 through Phase 8 was evaluated and classified:

| Module # | Canonical Title | Readiness Classification | Verified Backend Evidence | Identified Gap | Implementation Owner |
|---|---|---|---|---|---|
| **01** | Support System Audit Baseline | `READY_FOR_INTEGRATION` | `SupportAuditController.java`, `V228_1` | None | SRUI-05 |
| **02** | Support Requirements Specification | `READY_FOR_INTEGRATION` | `SupportRequirementsController.java`, `V229_1` | None | SRUI-05 |
| **03** | Architecture Boundaries & Contexts | `READY_FOR_INTEGRATION` | `SupportArchitectureController.java` | None | SRUI-05 |
| **04** | Service Responsibility Matrix | `READY_FOR_INTEGRATION` | `ServiceMatrixController.java` | None | SRUI-05 |
| **05** | Architecture Governance Engine | `READY_FOR_INTEGRATION` | `ArchitectureGovernanceController.java` | None | SRUI-05 |
| **06** | Service Build Inventory & Packaging| `READY_FOR_INTEGRATION` | `ServiceBuildController.java` | None | SRUI-05 |
| **07** | Configuration Governance & Flags | `READY_FOR_INTEGRATION` | `ConfigurationGovernanceController.java` | None | SRUI-05 |
| **08** | Service Discovery & Registry | `READY_FOR_INTEGRATION` | `ServiceDiscoveryController.java` | None | SRUI-05 |
| **09** | API Gateway Routing & Filters | `READY_FOR_INTEGRATION` | `GatewayGovernanceController.java` | None | SRUI-05 |
| **10** | Deployment Topology & Baselines | `READY_FOR_INTEGRATION` | `DeploymentBaselineController.java` | None | SRUI-05 |
| **11** | API Contract Inventory & OAS | `READY_FOR_INTEGRATION` | `ContractGovernanceController.java` | None | SRUI-05 |
| **12** | Event Governance & Schemas | `READY_FOR_INTEGRATION` | `EventGovernanceController.java` | None | SRUI-05 |
| **13** | Persistence Boundaries & DDL | `READY_FOR_INTEGRATION` | `PersistenceGovernanceController.java` | None | SRUI-05 |
| **14** | Database Migration Governance | `READY_FOR_INTEGRATION` | `MigrationGovernanceController.java`, `V230_1` | None | SRUI-06 |
| **15** | Reliable Event Delivery (Outbox/DLQ)| `READY_FOR_INTEGRATION` | `ReliableDeliveryController.java`, `V231_1` | None | SRUI-05 |
| **16** | Support Identity & Role Lifecycle | `AUTHORIZATION_GAP` | `SupportIdentityController.java`, `V232_1` | UserPrincipal authority bridge | SRUI-07 |
| **17** | Support Authorization Policies | `AUTHORIZATION_GAP` | `SupportAuthorizationController.java`, `V233_1`| Decision cache eviction | SRUI-08 |
| **18** | Support Team Hierarchy | `READY_FOR_INTEGRATION` | `SupportTeamController.java`, `V234_1` | Team lead UI assignment | SRUI-09 |
| **19** | Customer Identity Verification | `READY_FOR_INTEGRATION` | `CustomerVerificationController.java`, `V235_1`| Dedicated specialist view | SRUI-10, 17 |
| **20** | Tenant Isolation Boundaries | `AUTHORIZATION_GAP` | `TenantSecurityBoundaryController.java`, `V236_1`| Server companyId validation | SRUI-10 |
| **21** | Core Ticket Service & Ref Engine | `READY_FOR_INTEGRATION` | `SupportTicketController.java`, `V237_1` | None | SRUI-11, 13 |
| **22** | Classification, Categories & Tags | `READY_FOR_INTEGRATION` | `TicketClassificationController.java`, `V238_1`| None | SRUI-11, 13 |
| **23** | Priority & Severity Matrix | `READY_FOR_INTEGRATION` | `TicketPriorityClassificationController.java` | None | SRUI-11, 13 |
| **24** | Ticket Lifecycle State Machine | `READY_FOR_INTEGRATION` | `TicketLifecycleController.java`, `V240_1` | None | SRUI-12, 13 |
| **25** | Ticket History Timeline & Audits | `READY_FOR_INTEGRATION` | `TicketHistoryController.java`, `V241_1` | None | SRUI-12, 13 |
| **26** | Customer Support Portal | `READY_FOR_INTEGRATION` | `CustomerSupportPortalController.java`, `help.html`| Status update badge polling | SRUI-11 |
| **27** | Guided Ticket Creation Intake | `READY_FOR_INTEGRATION` | `GuidedTicketCreationController.java`, `help.js` | Server-side company check | SRUI-11 |
| **28** | Customer Ticket Tracking & Search | `UI_GAP` | `customer-support-portal.api.js`, `help.js` | Company-wide case tab | SRUI-12 |
| **29** | Ticket Reopening & Cancellation | `READY_FOR_INTEGRATION` | `TicketLifecycleMutationController.java` | None | SRUI-11 |
| **30** | Preferences & Satisfaction (CSAT) | `READY_FOR_INTEGRATION` | `CustomerSupportFeedbackController.java` | None | SRUI-11 |
| **31** | Agent Workspace & Unified Inbox | `AUTHORIZATION_GAP` | `AgentWorkspaceController.java`, `index.html` | Native role check without ADMIN| SRUI-13 |
| **32** | Support Queue Management & Routing | `UI_GAP` | `SupportQueueController.java`, `V245_1` | Queue manager admin modal | SRUI-16 |
| **33** | Ticket Ownership & Transfers | `READY_FOR_INTEGRATION` | `SupportAssignmentController.java`, `V246_1` | Workload transfer advice | SRUI-13 |
| **34** | Internal Notes & Discussions | `READY_FOR_INTEGRATION` | `SupportInternalNoteController.java`, `V247_1` | User mention notifications | SRUI-14 |
| **35** | Agent Workload, Availability & Skills| `READY_FOR_INTEGRATION` | `AgentWorkloadController.java`, `V248_1` | Workload header widget wiring | SRUI-13, 16 |
| **36** | Support Conversation & Messages | `READY_FOR_INTEGRATION` | `SupportConversationController.java`, `V249_1` | None | SRUI-14 |
| **37** | Secure Attachment Service & Storage| `READY_FOR_INTEGRATION` | `SupportAttachmentController.java`, `V250_1` | None | SRUI-14 |
| **38** | Malware & Sensitive Data Scanning | `READY_FOR_INTEGRATION` | `ClamAvScannerClient.java`, `V251_1` | Rescan button role guard | SRUI-14, 17 |
| **39** | Saved Replies & Response Templates | `READY_FOR_INTEGRATION` | `SupportSavedReplyController.java`, `V252_1` | Template manager UI permissions| SRUI-15 |
| **40** | Evidence History & Retention Holds | `READY_FOR_INTEGRATION` | `SupportEvidenceRetentionController.java` | Retention modal role guard | SRUI-14, 15 |

---

## 7. UI Implementation Specification (SRUI-11 through SRUI-18)

### 7.1 Master UI Changes Specification Table (17-Field Requirements)

| UI Component / Control | Existing Page & File Path | Intended Role | Required Permission | Scope | Target API Endpoint | Request / Response Behavior | Loading State | Empty State | Validation Behavior | Success Behavior | Error Behavior | Unauthorized Behavior | Accessibility | Responsive Behavior | Test Suite | Module |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| **Intake Wizard Submit Button** | `help.html` (`user/help/`) | Candidate / CoAdmin | `support.ticket.create` | Personal / Co | `POST /api/v1/support/ticket-requests` | Sends JSON; receives `SupportTicketDto` | Disables button; shows spinner | N/A | Validates required subject & category | Shows success card with ref `HIRR-XXXX` | Inline red validation error text | Redirects to login (`401`) | `aria-busy="true"` on submit | Collapses to single column on mobile | `guided-ticket-creation-governance.test.mjs` | **SRUI-11** |
| **Company Cases Filter Tab** | `help.html` (`user/help/`) | `ROLE_COMPANY_OWNER`, `CO_ADMIN` | `support.ticket.read` | Company Tenant | `GET /api/v1/support/customer/company-tickets` | Sends `companyId`; receives `List<TicketDto>` | Shimmer table rows | "No tickets filed for this company" | Validates active company membership | Populates table rows with requester name | Error alert banner | Tab hidden for standard candidates | `role="tab"` `aria-selected` | Horizontal scroll on small viewports | `customer-ticket-tracking-governance.test.mjs` | **SRUI-12** |
| **Multi-View Inbox Tabs** | `support-tickets/index.html` | Support Agents (`ROLE_SUPPORT_AGENT+`)| `support.dashboard.read` | Assigned / Queue | `GET /api/v1/support/agent/inbox` | Sends `view, page, size`; receives paged tickets | Shimmer skeleton cards | "Your inbox is clear" graphic | Validates view allowlist parameter | Renders ticket rows with priority badges | Red alert card | Redirects to 403 access denied view | Keyboard arrow navigation | Stacks vertically on mobile | `agent-workspace-governance.test.mjs` | **SRUI-13** |
| **Claim Ticket Button** | `support-tickets/index.html` | Frontline Agent | `support.ticket.self_assign`| Queue Scope | `POST /api/v1/support/tickets/{ref}/assign` | Sends agent ID; receives assignment DTO | Button spinner | N/A | Asserts ticket unassigned | Row moves from Unassigned to Assigned | Toast error on concurrent claim | Button hidden if already assigned | `aria-label="Claim ticket"` | Inline button in table action cell | `agent-workspace-governance.test.mjs` | **SRUI-13** |
| **Transfer Ticket Modal** | `support-tickets/index.html` | Operations Manager | `support.ticket.assign` | Cross-Queue | `POST /api/v1/support/tickets/{ref}/transfer` | Sends target queue/agent; receives assignment | Modal loader | Disables submit if 0 eligible agents | Requires transfer reason | Toast success; drawer refreshes | Toast error on capacity overflow | Action button hidden for Tier 1 agents | `aria-modal="true"` focus trapped | Fullscreen modal on mobile | `agent-ownership-transfer-governance.test.mjs`| **SRUI-13** |
| **Internal Notes Composer** | `support-tickets/index.html` | Support Staff Only | `support.internal_note.create`| Staff Only | `POST /api/v1/support/tickets/{ref}/internal-notes` | Sends note text; receives note DTO | Spinner on post button | "No private notes recorded yet" | Rejects empty text | Appends note with yellow staff badge | Toast on network failure | Composer hidden & endpoint rejects customer | High-contrast yellow theme | Full-width textarea | `support-internal-notes-catalog.json` | **SRUI-14** |
| **File Rescan Trigger** | `support-tickets/index.html` | Specialist / Admin | `support.attachment.rescan` | Security Pipeline | `POST /api/v1/support/attachments/{ref}/rescan` | Path: `ref`; receives scan DTO | Badge changes to `SCANNING...` | N/A | Asserts file exists on disk | Badge changes to green `CLEAN` | Badge changes to red `INFECTED` | Button hidden for frontline agents | `aria-live="polite"` on badge | Icon-only button on mobile | `support-attachment-security-scan-governance.test.mjs`| **SRUI-14** |
| **Saved Reply Picker Modal**| `support-tickets/index.html` | Support Staff | `support.reply.manage` | Global / Company | `GET /api/v1/support/saved-replies` | Sends category; receives template list | Modal search skeleton | "No matching templates found" | Search query sanitized | Inserts draft into active composer | Toast on load error | Button hidden for non-staff | `role="dialog"` focus trap | Auto-resizing list drawer | `support-saved-reply-governance.test.mjs` | **SRUI-15** |
| **Retention Hold Modal** | `support-tickets/index.html` | Operations Manager | `support.retention.manage` | Global Support | `POST /api/v1/support/attachments/{ref}/retention-hold`| Sends hold reason; receives retention DTO | Modal spinner | N/A | Requires explicit legal hold reason | Blue `LEGAL HOLD` badge in drawer | Toast on 403 non-manager | Button hidden for frontline agents | `aria-modal="true"` | Responsive dialog | `support-evidence-retention-governance.test.mjs`| **SRUI-15** |
| **Workload Manager Tab** | `support-tickets/index.html` | Operations Manager | `support.workload.read` | Org Scope | `GET /api/v1/support/manager/agents/workload` | Receives workload summary DTO | KPI card shimmer | "No agents registered in queue" | Validates manager clearance | Renders capacity utilization progress bars| Red error banner | Tab navigation button completely hidden | Table `scope="col"` headers | Horizontal table scroll | `agent-workload-availability-governance.test.mjs`| **SRUI-16** |
| **Queue Admin Modal** | `admin/` workspace | Support Admin | `support.queue.manage` | Global Support | `POST /api/v1/support/queues` | Sends queue DTO; receives created queue | Modal spinner | N/A | Asserts unique queue code | Adds queue to routing priority tree | Field validation error text | Modal trigger hidden for non-admins | Form field label associations | Responsive grid layout | `support-queue-routing-catalog.json` | **SRUI-16** |
| **Specialist Rescan Panel** | `support-tickets/index.html` | Specialist | `support.attachment.rescan` | Technical Queue | `GET /api/v1/support/attachments/{ref}/scan-logs` | Path: `ref`; receives scan details | Telemetry skeleton | "No scan telemetry available" | Asserts technical clearance | Displays ClamAV socket & PAN logs | Toast on network error | Panel hidden for Tier 1 agents | Monospace log text font | Collapsible drawer section | `support-attachment-security-scan-governance.test.mjs`| **SRUI-17** |
| **Read-Only Auditor Mode** | Both Portals | Support Auditor | `support.audit.read` | Global Read | `GET /api/v1/support/tickets/{ref}` | Receives ticket; sets read-only UI flag | Normal loading | Normal empty state | N/A | Disables all inputs, buttons, composers | Normal error banner | Watermark banner: `AUDIT READ-ONLY` | Screen reader read-only alerts | Responsive layout preserved | `support-evidence-retention-governance.test.mjs`| **SRUI-18** |

---

## 8. Database and Backend Implementation Contract

### 8.1 Database Migration Contract (`SRUI-06`)
- **Migration ID:** `V254_1__support_role_and_authority_bridge.sql`
- **Target Changes:**
  1. Add check constraints and unique indexes on `support_role_assignments`:
     ```sql
     ALTER TABLE support_role_assignments
         ADD CONSTRAINT chk_sra_role_valid
         CHECK (support_role IN ('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR'));
     ```
  2. Maintain strict DDL parity in `schema.sql` to ensure Hibernate `ddl-auto: validate` compatibility.
  3. Zero structural mutations to existing `users` or `company_members` tables.

### 8.2 Role Initialization and Lifecycle Contract (`SRUI-07`)
- **Idempotency Invariant:** Seeding must use `ON CONFLICT DO NOTHING` or programmatic upserts.
- **Authority Resolver:** Enhance `[UserPrincipal.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java)`:
  ```java
  public static UserPrincipal create(User user, List<CompanyMember> memberships, List<SupportRoleAssignment> supportRoles) {
      Set<GrantedAuthority> authorities = new HashSet<>();
      // 1. Existing platform role:
      if (user.getRole() != null) authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
      // 2. Existing company roles:
      if (memberships != null) {
          for (CompanyMember m : memberships) {
              if (m.getStatus() == CompanyMemberStatus.ACTIVE && m.getRole() != null) {
                  authorities.add(new SimpleGrantedAuthority("ROLE_" + m.getRole().name()));
              }
          }
      }
      // 3. Native Support Roles Bridge:
      if (supportRoles != null) {
          for (SupportRoleAssignment s : supportRoles) {
              if ("ACTIVE".equalsIgnoreCase(s.getStatus())) {
                  authorities.add(new SimpleGrantedAuthority("ROLE_" + s.getSupportRole()));
              }
          }
      }
      return buildPrincipal(user, authorities);
  }
  ```
- **JWT Claim Augmentation:** Enhance `JwtTokenProvider` to encode `supportRoles` as an array of strings in token claims.

### 8.3 Backend API Authorization Contract (`SRUI-10`)
- Decorate all 42 controllers with method-level annotations:
  - `@PreAuthorize("@supportSecurity.hasPermission('support.ticket.read', #companyId)")`
  - `@PreAuthorize("@supportSecurity.hasPermission('support.ticket.update')")`
  - `@PreAuthorize("@supportSecurity.hasPermission('support.internal_note.create')")`
- Enforce server-side anti-IDOR checks in service implementation layers.

---

## 9. Security and Testing Contract

### 9.1 Mandatory Negative Authorization Test Matrix

| Test Scenario ID | Actor Context | Attempted Operation | Target Endpoint | Expected Status | Security Assertion |
|---|---|---|---|---|---|
| **NEG-TEST-01** | Unauthenticated | Create ticket | `POST /api/v1/support/ticket-requests` | `401 Unauthorized` | Rejected before reaching controller |
| **NEG-TEST-02** | Candidate (User 50) | Retrieve User 99's ticket | `GET /api/v1/support/tickets/HIRR-9999` | `404 Not Found` | Anti-IDOR masks resource existence |
| **NEG-TEST-03** | Candidate (User 50) | Read internal staff notes | `GET /api/v1/support/tickets/HIRR-1001/internal-notes` | `403 Forbidden` | Non-staff caller rejected by SecurityConfig |
| **NEG-TEST-04** | Candidate (User 50) | Forge companyId on intake | `POST /api/v1/support/ticket-requests` (`co: COMP-ROGUE`) | `403 Forbidden` | Server asserts active company membership |
| **NEG-TEST-05** | Frontline Agent | View unassigned queue ticket | `GET /api/v1/support/tickets/HIRR-BILLING-01` | `404 Not Found` | Out-of-queue ticket retrieval blocked |
| **NEG-TEST-06** | Frontline Agent | Reconfigure queue routing rules | `POST /api/v1/support/queues/rules` | `403 Forbidden` | Agent lacks `support.queue.manage` |
| **NEG-TEST-07** | Frontline Agent | Trigger file malware rescan | `POST /api/v1/support/attachments/ATT-01/rescan` | `403 Forbidden` | Requires `ROLE_SUPPORT_SPECIALIST` |
| **NEG-TEST-08** | Frontline Agent | Apply legal retention hold | `POST /api/v1/support/attachments/ATT-01/retention-hold` | `403 Forbidden` | Requires `ROLE_SUPPORT_MANAGER` |
| **NEG-TEST-09** | Technical Specialist | Promote self to Support Admin | `POST /api/v1/support/identity/assignments` | `403 Forbidden` | Requires `ROLE_SUPPORT_ADMIN` |
| **NEG-TEST-10** | Support Manager | Download quarantined file | `GET /api/v1/support/attachments/ATT-VIRUS/download` | `403 Forbidden` | Fail-closed quarantine blocks all roles |
| **NEG-TEST-11** | Support Auditor | Post conversation message | `POST /api/v1/support/tickets/HIRR-1001/conversation/messages`| `403 Forbidden` | Auditor strictly prohibited from mutation |
| **NEG-TEST-12** | Revoked Support Agent | Access unified inbox with stale token| `GET /api/v1/support/agent/inbox` | `403 Forbidden` | Database lookup asserts assignment is REVOKED |
| **NEG-TEST-13** | Company Owner (Co A) | Access Company B support case | `GET /api/v1/support/customer/tickets` (`co: COMP-B`)| `403 Forbidden` | TenantContextFilter rejects cross-tenant header |
| **NEG-TEST-14** | Company Admin | View internal support notes | `GET /api/v1/support/tickets/HIRR-CO-01/internal-notes` | `403 Forbidden` | Internal notes restricted to support staff |

---

## 10. Implementation Sequencing and Module Handoff Plan

```
┌────────────────────────────────────────────────────────────────────────┐
│                   PREREQUISITE IMPLEMENTATION ROADMAP                  │
├─────────┬──────────────────────────────────────────────────────────────┤
│ Phase   │ Modules & Functional Boundaries                              │
├─────────┼──────────────────────────────────────────────────────────────┤
│ Phase 1 │ SRUI-06: Schema Migration & Database Integrity (V254)        │
│         │ SRUI-07: Role Initialization & UserPrincipal Authority Bridge │
│         │ SRUI-08: Fine-Grained Permissions & Decision Cache Engine    │
├─────────┼──────────────────────────────────────────────────────────────┤
│ Phase 2 │ SRUI-09: Support Team Membership & Queue Scoping             │
│         │ SRUI-10: Backend API Authorization & Anti-IDOR Enforcement   │
├─────────┼──────────────────────────────────────────────────────────────┤
│ Phase 3 │ SRUI-11: Customer Support Portal Experience & CSAT Ratings   │
│         │ SRUI-12: Customer Ticket Tracking & Enterprise Company Views │
│         │ SRUI-13: Support Agent Workspace & Unified Inbox Role UI     │
│         │ SRUI-14: Messaging, Internal Notes & Secure File Controls    │
│         │ SRUI-15: Saved Replies, History Timeline & Retention UI      │
├─────────┼──────────────────────────────────────────────────────────────┤
│ Phase 4 │ SRUI-16: Manager Workload Dashboard & Queue Admin UI         │
│         │ SRUI-17: Specialist Diagnostic Panels & Security Rescan UI   │
│         │ SRUI-18: Audit Explorer, Access Denials & Consistency Review │
├─────────┼──────────────────────────────────────────────────────────────┤
│ Phase 5 │ SRUI-19: Comprehensive Multi-Role Integration Test Suite     │
│         │ SRUI-20: Security Certification & Module 41 Cutover Audit    │
└─────────┴──────────────────────────────────────────────────────────────┘
```

### Module Handoff Contract for SRUI-06
- **Input Document:** [srui05-support-role-implementation-specification.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/audits/srui05-support-role-implementation-specification.md)
- **Target Deliverable:** `V254_1__support_role_and_authority_bridge.sql` and `schema.sql` DDL parity.
- **Allowed Modifications:** Database manual migration SQL script, `schema.sql` append.
- **Forbidden Modifications:** Modifying Java controllers, services, entities, or frontend screens.
- **Acceptance Criteria:** `mvn test-compile` succeeds; Hibernate `ddl-auto: validate` passes; schema parity asserted.

---

## 11. Acceptance Criteria Certification

- [x] **SRUI-01 through SRUI-04 findings reconciled:** Validated all 40 baseline modules, 48 tables, and 120+ REST endpoints.
- [x] **Repository evidence verified:** Confirmed existence of `Role.java`, `CompanyRole.java`, `SecurityConfig.java`, and absence of `HR`.
- [x] **All 11 proposed support roles finalized:** Explicit single classifications assigned with repository evidence.
- [x] **Role vs. permission vs. assignment vs. scope separated:** Established clear architectural definitions and boundaries.
- [x] **25 granular permissions fully specified:** 14-field specification completed for every permission.
- [x] **Modules 1–40 readiness classified:** Categorized all 40 modules with one of 8 readiness tags.
- [x] **UI scope defined for SRUI-11..18:** 13 detailed UI component specifications completed with all 17 fields.
- [x] **Database and backend contracts formulated:** Clear specifications for SRUI-06 (`V254_1`), SRUI-07 (bridge), and SRUI-10 (security).
- [x] **Security and testing contract established:** 14 negative test scenarios and multi-layer test plan defined.
- [x] **Sequencing plan finalized:** Frozen SRUI-06 through SRUI-20 roadmap with strict handoff boundaries.
- [x] **Future Modules 41–120 excluded:** Prerequisite track strictly limited to baseline support functionality.
- [x] **Zero code or database changes:** Planning and specification only; runtime codebase preserved.

**Sign-off:** MODULE SRUI-05 is **officially certified and approved**. Proceed to **MODULE SRUI-06 — Support Role Database Integration, Schema Migration & Existing Identity Reuse**.

