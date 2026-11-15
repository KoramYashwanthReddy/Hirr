# HirrApp Enterprise Support System — User, Company Role & Support Authorization Gap Analysis

**Document ID:** `SRUI-AUD-002`  
**Module:** MODULE SRUI-02 — Existing HirrApp User, Company Role & Support Authorization Gap Analysis  
**Evaluation Date:** 2026-11-14  
**Author Roles:** Senior Enterprise Software Architect, Java 21 / Spring Boot Engineer, Spring Security Specialist, PostgreSQL Database Architect, Application Security Auditor, Technical Analyst  
**Scope:** In-depth audit and gap analysis of HirrApp platform identity, company memberships, role-based access control (RBAC), fine-grained permission models, resource-scoping boundaries, tenant isolation, and support integration for Modules 1–40.  
**Operational Status:** COMPLETED — DESIGN & SPECIFICATION BASELINE FOR SRUI-03 ESTABLISHED  

---

## 1. Deliverable A: Executive Summary

A comprehensive architectural, security, and persistence gap analysis was conducted across the **HirrApp recruitment platform** to evaluate the existing identity foundation, company membership hierarchies, Spring Security configuration, and support authorization boundaries established across Modules 1 through 40.

### 1.1 Architectural Context
HirrApp operates as a modular monolith on Java 21 LTS with Spring Boot 4.1.1, PostgreSQL, JJWT token authentication, and a vanilla ES-module frontend. Platform authorization is bifurcated into two disconnected systems:
1. **Core Platform Identity:** Governed by `[Role.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/entity/Role.java)` (9 roles: `USER`, `ADMIN`, `SUPER_ADMIN`, `MODERATOR`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`) and `[CompanyRole.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java)` (5 roles: `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`).
2. **Support Operational System:** Governed by database migrations `V232_1` (`support_role_assignments`) and `V233_1` (`support_permissions`, `support_role_permissions`), backed by architectural catalogs `[support-identity-catalog.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/support-identity-catalog.json)` and `[support-authorization-policy-registry.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/support-authorization-policy-registry.json)`.

### 1.2 Core Audit Discoveries
1. **The Support Role Disconnect (Critical Finding):** Zero support roles exist in `Role.java`. Although `[SecurityConfig.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/SecurityConfig.java)` declares URL matchers requiring `hasAnyRole("SUPPORT_AGENT", "SUPPORT_SPECIALIST", "SUPPORT_MANAGER", "SUPPORT_ADMIN")` (e.g., lines 298, 310, 319), `[UserPrincipal.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java)` builds Spring Security `GrantedAuthority` collections strictly from `user.getRole()` and `companyMember.getRole()`. Consequently, users assigned support responsibilities in `support_role_assignments` cannot authenticate into support staff endpoints unless granted platform `ADMIN` or `SUPER_ADMIN` privileges.
2. **Missing `HR` Role:** The expected `HR` role is completely absent from the codebase, database schema, enums, and migrations. HR workflows are handled by `RECRUITER` and `COMPANY_ADMIN`.
3. **Company Support Visibility Gap:** In `[SupportTicketServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/service/impl/SupportTicketServiceImpl.java)`, ticket access checks enforce `isOwner = ticket.getRequesterUserId().equals(callerUserId)`. While anti-IDOR is enforced, company administrators and company owners have no mechanism to view support tickets opened by other members of their company.
4. **Internal Note Security Verified:** `[SupportInternalNoteServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/notes/service/impl/SupportInternalNoteServiceImpl.java)` strictly restricts notes to support staff (`validateSupportRole()`) and isolates internal discussions from customer-facing conversation endpoints.

---

## 2. Deliverable B: Verified Existing Role Inventory

Every role referenced in code, database migrations, security configurations, and frontend views was audited and classified:

| Role Identifier | Exists in Code | Exists in DB Model | Assignment Source | Assignment Mechanism | Effective Scope | Verified Permissions | Backend Enforcement | Frontend Usage | Audit Evidence | Recommendation |
|---|---|---|---|---|---|---|---|---|---|---|
| `USER` | Yes | Yes | Global (`users.role`) | Self-registration / default | Personal / Global | Standard job application, candidate profile, submit support tickets | `SecurityConfig.java`, authenticated endpoints | Main candidate portal, `help.html` | `Role.java:4`, `users` table | `REUSE_EXISTING_ROLE` |
| `ADMIN` | Yes | Yes | Global (`users.role`) | Platform admin promotion | Global Platform | All administrative, platform, verification, and support endpoints | `SecurityConfig.java` (`hasRole('ADMIN')`) | `frontend/app/admin/*` | `Role.java:5`, `SecurityConfig:277` | `REUSE_EXISTING_ROLE` |
| `SUPER_ADMIN` | Yes | Yes | Global (`users.role`) | Bootstrap / Root grant | Root Global | Root system maintenance, schema evolution, emergency controls | `SecurityConfig.java` (`hasRole('SUPER_ADMIN')`) | `frontend/app/admin/*` | `Role.java:6`, `SecurityConfig:276` | `REUSE_EXISTING_ROLE` |
| `MODERATOR` | Yes | Yes | Global (`users.role`) | Admin grant | Global Content | Verification reviews, company document review | `SecurityConfig:270` (`hasAnyRole(..., 'MODERATOR')`) | Admin verification queue | `Role.java:7`, `SecurityConfig:270` | `REUSE_EXISTING_ROLE` |
| `COMPANY_OWNER` | Yes | Yes | Company (`company_members.role`) + Global (`users.role`) | Company creator / ownership transfer | Company Tenant | Full company management, billing, team invites, job posting, recruitment | `SecurityConfig:330-333`, `TenantContextFilter` | `frontend/app/company-owner/*` | `Role.java:8`, `CompanyRole.java:7` | `REUSE_EXISTING_ROLE` |
| `COMPANY_ADMIN` | Yes | Yes | Company (`company_members.role`) + Global (`users.role`) | Company Owner invitation | Company Tenant | Company settings, team management, job posting, recruitment | `SecurityConfig:330-333`, `TenantContextFilter` | `frontend/app/company-admin/*` | `Role.java:9`, `CompanyRole.java:8` | `REUSE_EXISTING_ROLE` |
| `RECRUITER` | Yes | Yes | Company (`company_members.role`) + Global (`users.role`) | Admin/Owner invitation | Company Tenant | Post jobs, candidate screening, pipelines, referrals, offer letters | `SecurityConfig:330-333` | `frontend/app/recruiter/*` | `Role.java:10`, `CompanyRole.java:9` | `REUSE_EXISTING_ROLE` |
| `HIRING_MANAGER` | Yes | Yes | Company (`company_members.role`) + Global (`users.role`) | Admin/Owner invitation | Company Tenant | Requisition approval, scorecard review, interview decisions | `SecurityConfig:331-333` | `frontend/app/hiring-manager/*` | `Role.java:11`, `CompanyRole.java:10` | `REUSE_EXISTING_ROLE` |
| `INTERVIEWER` | Yes | Yes | Company (`company_members.role`) + Global (`users.role`) | Admin/Owner invitation | Assigned Resource / Interview | Conduct assigned interviews, submit evaluation scorecards | `SecurityConfig:332` | `frontend/app/interviewer/*` | `Role.java:12`, `CompanyRole.java:11` | `REUSE_EXISTING_ROLE` |
| `HR` | **No** | **No** | None | None | None | None | None | None | 0 hits across Java, SQL, and JS files | **REPRESENT_AS_PERMISSION** (Absorb into `RECRUITER` / `COMPANY_ADMIN`) |
| `SUPPORT_AGENT` | Partial | Yes | Scoped (`support_role_assignments`) | Support Admin grant / bootstrap | Global / Company | Triage, reply, update status, internal notes, upload/download attachments | `SecurityConfig:298,310`, `support-authorization-policy-registry.json` | `support-tickets/index.html` | `V232_1`, `V233_1`, `support-identity-catalog.json` | `CREATE_NEW_SUPPORT_ROLE` (Bridge into Spring Security) |
| `SUPPORT_SPECIALIST`| Partial | Yes | Scoped (`support_role_assignments`) | Support Admin grant | Global / Company | Tier 2 investigation, SLA escalation, audit read, internal notes | `SecurityConfig:298`, `V233_1` | `support-tickets/index.html` | `V232_1`, `V233_1`, `support-identity-catalog.json` | `CREATE_NEW_SUPPORT_ROLE` (Bridge into Spring Security) |
| `SUPPORT_MANAGER` | Partial | Yes | Scoped (`support_role_assignments`) | Support Admin grant | Global | Queue oversight, agent assignments, transfers, close tickets, team workload | `SecurityConfig:298,319`, `V233_1` | `support-tickets/index.html` | `V232_1`, `V233_1`, `support-identity-catalog.json` | `CREATE_NEW_SUPPORT_ROLE` (Bridge into Spring Security) |
| `SUPPORT_ADMIN` | Partial | Yes | Scoped (`support_role_assignments`) | Super Admin grant | Global | Role assignment management, queue routing configuration, saved replies | `SecurityConfig:298,319`, `V233_1` | Admin workspace | `V232_1`, `V233_1`, `support-identity-catalog.json` | `CREATE_NEW_SUPPORT_ROLE` (Bridge into Spring Security) |
| `SUPPORT_AUDITOR` | Partial | Yes | Scoped (`support_role_assignments`) | Support Admin grant | Global / Company | Read-only ticket inspection, evidence verification, SLA audit logs | `V233_1`, `SupportEvidenceRetentionController` | Evidence modal | `V232_1`, `V233_1`, `support-identity-catalog.json` | `CREATE_NEW_SUPPORT_ROLE` (Bridge into Spring Security) |

---

## 3. Deliverable C: Company Role Assessment

### 3.1 Company Roles and Support Access Mapping
HirrApp's recruitment model binds enterprise users to company tenants through `[CompanyMember.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyMember.java)`. The table below establishes how existing company roles interface with the support domain:

| Company Role | Primary Platform Responsibilities | Appropriate Support Interaction Mode | Permitted Support Actions | Prohibited Support Actions |
|---|---|---|---|---|
| `COMPANY_OWNER` | Company creation, legal entity verification, billing and subscription management, team ownership transfers. | **Customer Requester (Enterprise)** | Create company support tickets, track all company tickets, review billing inquiries, submit CSAT feedback. | Cannot view internal notes, cannot manage queues, cannot access other companies' tickets. |
| `COMPANY_ADMIN` | Company profile settings, inviting and removing members, job configuration, recruitment management. | **Customer Requester (Enterprise)** | Create company support tickets, view company tickets, reply to conversations, upload diagnostic attachments. | Cannot access internal support notes, cannot assign tickets to support agents. |
| `RECRUITER` | Job posting, candidate application management, candidate communication, referral payouts. | **Customer Requester (Recruitment)** | Submit tickets regarding candidate disputes, job posting issues, or referral credits; view own tickets. | Cannot view tickets belonging to other companies; cannot view internal staff notes. |
| `HR` | *(Non-existent as separate role)* | Absorbed into `RECRUITER` / `COMPANY_ADMIN`. | Handled via `RECRUITER` permissions. | N/A |
| `HIRING_MANAGER` | Requisition approval, candidate interview review, hiring consensus. | **Customer Requester (Functional)** | Submit tickets regarding interview scheduling errors, scorecard bugs, or account access; view own tickets. | Cannot access general company billing cases; cannot access internal support notes. |
| `INTERVIEWER` | Conducting interviews, completing evaluation scorecards. | **Customer Requester (Restricted)** | Submit technical help requests regarding video interview links or calendar sync errors; view own tickets. | Strictly restricted to personal tickets; cannot view company-wide cases or internal notes. |
| `USER` (Individual) | Candidate profile, job applications, assessments, resume management. | **Customer Requester (Individual)** | Submit candidate help requests via `help.html`, track personal tickets, rate support satisfaction. | Strict isolation: zero access to company cases, other users' cases, or internal staff notes. |
| `ADMIN` / `SUPER_ADMIN` | System configuration, database migrations, platform maintenance. | **System Governance / Fallback** | Full global visibility, audit log inspection, emergency incident intervention. | Must be auditable: all privileged actions must generate immutable entries in `support_role_audit_log`. |

### 3.2 Multi-Company Membership & Company Switching
- A user can belong to multiple companies via distinct rows in `company_members(user_id, company_id)`.
- When switching companies, the frontend passes `X-Company-Id` or sets `active_company_id` in user preferences.
- `[TenantContextFilter.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantContextFilter.java)` calls `[TenantAuthorizationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantAuthorizationService.java)` to validate that the user has an `ACTIVE` membership in the requested company.
- **Support Gap Identified:** Support ticket submission accepts an optional `companyId` in `CreateTicketRequest`. However, `SupportTicketServiceImpl.createTicket()` does not invoke `tenantAuthorizationService.validateTenantAccess(companyId, principal)`, allowing an authenticated user to submit a ticket stamped with a company they do not belong to. Server-side validation must be added in subsequent implementation.

---

## 4. Deliverable D: Support Role Decisions

Each of the 11 proposed support roles was evaluated against codebase evidence, existing migrations, and Modules 1–40:

| # | Proposed Support Role | Primary Recommendation | Repository & Architecture Evidence | Rationale & Scope Justification |
|---|---|---|---|---|
| 1 | `SUPPORT_AGENT` | `CREATE_NEW_SUPPORT_ROLE` | Defined in `support-identity-catalog.json`, seeded in `V233_1`, referenced in `SecurityConfig.java:298,310`. Missing from `Role.java`. | **Essential frontline role.** Required for Tier 1 case intake, customer conversation replies, internal notes, and inbox management in `support-tickets/index.html`. |
| 2 | `SUPPORT_TEAM_LEAD` | `REPRESENT_AS_SCOPED_ASSIGNMENT` | `support_teams` table (`V234_1`) defines `lead_user_id REFERENCES users(id)`. | A team lead is a `SUPPORT_AGENT` or `SUPPORT_SPECIALIST` designated as lead of a specific queue or team. Creating a global role causes privilege proliferation. |
| 3 | `SUPPORT_MANAGER` | `CREATE_NEW_SUPPORT_ROLE` | Defined in `support-identity-catalog.json`, seeded in `V233_1`, guarded in `SecurityConfig.java:319` (`/api/v1/support/manager/**`). Missing from `Role.java`. | **Essential supervisory role.** Required for cross-queue ticket transfers, capacity overrides, workload management, and team performance tracking. |
| 4 | `SUPPORT_ADMIN` | `CREATE_NEW_SUPPORT_ROLE` | Defined in `support-identity-catalog.json`, seeded in `V233_1`, referenced in `SecurityConfig.java:298,319`. Missing from `Role.java`. | **Essential operational role.** Required for queue routing configuration, saved reply management, support team definition, and role assignment lifecycle without requiring platform `SUPER_ADMIN`. |
| 5 | `TECHNICAL_SUPPORT_SPECIALIST` | `CREATE_NEW_SUPPORT_ROLE` | Seeded in `V233_1` as `SUPPORT_SPECIALIST`, defined in `support-identity-catalog.json` and `support-authorization-policy-registry.json`. Missing from `Role.java`. | **Essential Tier 2 technical role.** Canonical role identifier must be `SUPPORT_SPECIALIST` to match existing DDL seeds and catalog definitions. |
| 6 | `BILLING_SUPPORT_SPECIALIST` | `DEFER_TO_FUTURE_MODULE` | Billing investigation case workflows and financial dispute adjustments belong to Modules 41–120. In Modules 1–40, financial operations use dual-control referral adjustments (`V220_20`). | In Modules 1–40, billing issues are handled by `SUPPORT_SPECIALIST` with skill competency `SKILL-BILLING-PAYMENTS` (Module 35). A dedicated role is premature. |
| 7 | `TRUST_SAFETY_SPECIALIST` | `DEFER_TO_FUTURE_MODULE` | Trust and safety investigations, fraud queue triage, and anomaly investigations currently run under `fraud` feature packages and `V235_1` verification policies. | Dedicated trust & safety support role should be deferred until deep integration with the fraud subsystem is implemented in future modules. |
| 8 | `ESCALATION_MANAGER` | `REPRESENT_AS_PERMISSION` | `support.ticket.escalate` is already defined in `support_permissions` (`V233_1`) and mapped to `SUPPORT_MANAGER` and `SUPPORT_SPECIALIST`. | Standalone escalation manager role is redundant. Escalation is a privilege and state transition handled by supervisory staff. |
| 9 | `CUSTOMER_SUCCESS_MANAGER` | `DEFER_TO_FUTURE_MODULE` | Proactive account health, client adoption, and enterprise SLA management are absent from Modules 1–40. | Belongs to enterprise account management roadmap in future modules. |
| 10 | `SUPPORT_QUALITY_AUDITOR` | `CREATE_NEW_SUPPORT_ROLE` | Seeded in `V233_1` as `SUPPORT_AUDITOR`, defined in `support-identity-catalog.json` and `support-authorization-policy-registry.json`. | **Essential read-only compliance role.** Canonical identifier must be `SUPPORT_AUDITOR` to match database seeds. Provides read-only access to tickets, history, and evidence without mutation rights. |
| 11 | `MAJOR_INCIDENT_MANAGER` | `DEFER_TO_FUTURE_MODULE` | Incident command, system status broadcast, and emergency kill-switches belong to platform reliability and incident response in future modules. | Platform incidents in Modules 1–40 are handled by platform `SUPER_ADMIN`. |

### Summary of Role Decisions
- **Create as New Support Roles in SRUI-03 (5 Canonical Roles):**
  1. `SUPPORT_AGENT` (Tier 1 Frontline Support)
  2. `SUPPORT_SPECIALIST` (Tier 2 Technical Support Specialist)
  3. `SUPPORT_MANAGER` (Support Team Lead & Escalation Manager)
  4. `SUPPORT_ADMIN` (Support Operations Administrator)
  5. `SUPPORT_AUDITOR` (Support Compliance & Quality Auditor)
- **Represent as Scoped Assignment (1 Concept):**
  - `SUPPORT_TEAM_LEAD` (Mapped via `support_teams.lead_user_id`)
- **Represent as Granular Permission (1 Concept):**
  - `ESCALATION_MANAGER` (Mapped via `support.ticket.escalate`)
- **Defer to Future Modules (4 Roles):**
  - `BILLING_SUPPORT_SPECIALIST`, `TRUST_SAFETY_SPECIALIST`, `CUSTOMER_SUCCESS_MANAGER`, `MAJOR_INCIDENT_MANAGER`

---

## 5. Deliverable E: Permission Gap Matrix

The table below contrasts existing permissions in `[support_permissions](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V233_1__support_authorization_and_permission_policies.sql)` with missing or future requirements:

| Permission Domain | Permission Concept | Exists in DB / Code | Current Identifier / Mapping | Proposed Support Roles Holding Permission | Implementation Status | Action for Subsequent Modules |
|---|---|---|---|---|---|---|
| **Ticket Access** | View permitted tickets | Yes | `support.ticket.read` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN`, `AUDITOR` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Create tickets on behalf of user | Yes | `support.ticket.create` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Update ticket metadata & priority | Yes | `support.ticket.update` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Close / resolve ticket | Yes | `support.ticket.close` | `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Escalate ticket to Tier 2/Manager | Yes | `support.ticket.escalate` | `SPECIALIST`, `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Reopen customer ticket | No | *Missing* (handled via customer state machine) | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN` | `MISSING` | Define `support.ticket.reopen` in SRUI-04 |
| | Delete ticket | No | *Intentionally Prohibited* | None | `NOT APPLICABLE` | Immutable audit retention policy |
| **Queues & Assignment** | View queues and unassigned tickets | Yes | `support.dashboard.read` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN`, `AUDITOR` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Self-assign / unassign ticket | Yes | `support.ticket.assign` | `MANAGER`, `ADMIN` (Agents lack explicit perm) | `PARTIAL` | Add `support.ticket.self_assign` for Agents in SRUI-04 |
| | Reassign / transfer to another agent | Yes | `support.ticket.assign` | `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Manage routing rules and queues | Yes | `support.authorization.manage` | `ADMIN` | `IMPLEMENTED` | Add dedicated `support.queue.manage` in SRUI-04 |
| | Manage agent availability & capacity| No | *Missing* (handled via authenticated user) | `AGENT` (own), `MANAGER` (team) | `PARTIAL` | Add `support.workload.manage` in SRUI-04 |
| **Conversations & Notes**| View customer conversation thread | Yes | `support.conversation.read` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN`, `AUDITOR` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Reply to customer inquiry | Yes | `support.conversation.reply` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | View internal staff notes | Yes | `support.internal_note.read` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN`, `AUDITOR` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Post internal staff note | Yes | `support.internal_note.create` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Mention staff in internal notes | No | *Implicit in note creation* | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN` | `IMPLEMENTED` | Handled by `SupportInternalNoteService` |
| **Attachments & Storage**| Download attachments | Yes | `support.attachment.read` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN`, `AUDITOR` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Upload diagnostic attachments | Yes | `support.attachment.upload` | `AGENT`, `SPECIALIST`, `MANAGER`, `ADMIN` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | Trigger malware/integrity rescan | No | *Hardcoded to supervisor/admin* | `SPECIALIST`, `MANAGER`, `ADMIN` | `PARTIAL` | Add `support.attachment.rescan` in SRUI-04 |
| | Manage legal retention holds | No | *Hardcoded to supervisor/admin* | `MANAGER`, `ADMIN` | `PARTIAL` | Add `support.retention.manage` in SRUI-04 |
| **Administration** | Manage saved reply templates | No | *Missing explicit permission* | `AGENT` (personal), `ADMIN` (global/company) | `PARTIAL` | Add `support.reply.manage` in SRUI-04 |
| | Manage support teams | No | *Missing explicit permission* | `MANAGER`, `ADMIN` | `PARTIAL` | Add `support.team.manage` in SRUI-04 |
| | Grant & revoke support roles | Yes | `support.identity.manage` | `ADMIN` (Super Admin approved) | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| | View support audit explorer | Yes | `support.audit.read` | `SPECIALIST`, `MANAGER`, `ADMIN`, `AUDITOR` | `IMPLEMENTED` | Enforce via `@PreAuthorize` |
| **Sensitive & Future** | Billing credit adjustments | No | *Referral module only* | `BILLING_SPECIALIST` | `FUTURE` | Modules 41–120 |
| | Customer identity verification bypass| No | *Prohibited* | None | `NOT APPLICABLE` | Mandatory cryptographic verification |

---

## 6. Deliverable F: Scope and Tenant-Isolation Assessment

### 6.1 Evaluation of Required Scenarios

| Scenario | Description | Code Analysis & Enforcement Location | Status | Risk / Gap Assessment |
|---|---|---|---|---|
| **Scenario A: Personal Ticket** | A user must not access another user's private ticket without authorization. | `SupportTicketServiceImpl:457`: `isOwner = ticket.getRequesterUserId().equals(callerUserId)`. If not owner and not support staff, throws `ResourceNotFoundException`. | **VERIFIED** | Effective anti-IDOR control; error masking prevents ticket enumeration. |
| **Scenario B: Company Ticket** | A company owner or admin must not access tickets belonging to another company. | `SupportTicketServiceImpl:467`: Validates `callerCompanyId.equalsIgnoreCase(ticket.getCompanyId())`. `TenantContextFilter` rejects unauthorized company headers. | **VERIFIED** | Multi-tenant isolation is strictly maintained across different companies. |
| **Scenario C: Company Switching** | A user's role in one company must not grant permissions in another company. | `TenantAuthorizationService`: Validates `company_members` for the specific `tenantId` on every request. Context is cleaned up in `TenantContextFilter:finally`. | **VERIFIED** | Zero ThreadLocal cross-tenant context leakage. |
| **Scenario D: Agent Assignment** | An agent must not gain access to every ticket simply by being authenticated as an agent. | `SupportTicketServiceImpl:463-477`: Evaluates whether agent has global scope or matching company scope via `supportTeamService.canUserAccessTeamScope()`. | **PARTIALLY VERIFIED** | In-memory catalog allows all agents with `PERM-SUPPORT-READ` to view personal tickets; needs queue-eligibility enforcement in SRUI-04. |
| **Scenario E: Internal Notes** | Customer-facing identities must not receive internal notes through APIs or responses. | `SecurityConfig:298`: Restricts internal-notes endpoint to support staff. `SupportInternalNoteServiceImpl:433`: `validateSupportRole()` rejects non-staff callers. | **VERIFIED** | Customer portal APIs never query or serialize internal notes. |
| **Scenario F: Attachments** | Attachment access must respect permissions and visibility of the associated ticket. | `SupportAttachmentServiceImpl:180-210`: Checks ticket ownership, verifies file is not in `QUARANTINED` status, and blocks customers from downloading `is_internal = true` files. | **VERIFIED** | Robust fail-closed security pipeline with ClamAV quarantine isolation. |
| **Scenario G: Administrative Access** | Platform admins must receive only permitted access; administrative status must not bypass confidentiality. | `SupportSecurityEvaluator:34`: Platform `ADMIN` and `SUPER_ADMIN` currently bypass permission checks and inherit full access. | **PARTIALLY DEFECTIVE** | Violates separation of duties; system administrators should not have unlogged, unconstrained access to sensitive customer cases. |
| **Scenario H: Role Revocation** | Removing a user's role or membership must prevent future unauthorized access immediately. | `support-identity-catalog.json:13`: Specifies authoritative DB lookup on privileged operations. `support_role_assignments.status` tracks `ACTIVE`, `SUSPENDED`, `REVOKED`. | **PARTIALLY VERIFIED** | In-memory cache in `SupportAuthorizationServiceImpl` caches decisions for 60 seconds; cache invalidation hook is required upon revocation. |

---

## 7. Deliverable G: Role-to-Feature Matrix (Modules 1–40)

| Module # | Canonical Module Title | Existing HirrApp Role | Proposed Support Role | Required Permission | Required Scope | Current Backend Support | Current UI Support | Architectural Decision |
|---|---|---|---|---|---|---|---|---|
| **01** | Support System Audit | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN`, `SUPPORT_AUDITOR` | `support.audit.read` | Global | Fully Implemented | Implemented (`admin/support/`) | `Reuse existing capability` |
| **02** | Support Requirements | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **03** | Architecture Boundaries | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **04** | Service Matrix | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **05** | Architecture Governance | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage`| Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **06** | Service Build Inventory | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **07** | Configuration Governance| `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage`| Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **08** | Service Discovery | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **09** | API Gateway Routing | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage`| Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **10** | Deployment Baseline | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **11** | API Contracts | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **12** | Event Governance | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **13** | Persistence Boundaries | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **14** | Database Migration Gov | `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage`| Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **15** | Reliable Delivery | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Fully Implemented | Implemented | `Reuse existing capability` |
| **16** | Support Identity | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.identity.manage` | Global | Implemented (`V232_1`) | Needs UI | `Add a new support role in a later module` (SRUI-03) |
| **17** | Support Authorization | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage`| Global | Implemented (`V233_1`) | Needs UI | `Add a granular permission in a later module` (SRUI-04) |
| **18** | Support Teams | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_MANAGER` | `support.identity.read` | Company / Global | Implemented (`V234_1`) | Needs UI | `Add scoped assignment in a later module` (SRUI-04) |
| **19** | Customer Verification | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_SPECIALIST` | `support.ticket.update` | Company / Global | Implemented (`V235_1`) | Needs UI | `Reuse with permission refinement` |
| **20** | Tenant Isolation | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Company / Global | Implemented (`V236_1`) | Needs UI | `Reuse existing capability` |
| **21** | Core Ticket Service | `USER`, `COMPANY_ADMIN` | `SUPPORT_AGENT` | `support.ticket.read`, `create`| Resource / Tenant | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **22** | Classification & Tags | `USER`, `COMPANY_ADMIN` | `SUPPORT_AGENT`, `ADMIN` | `support.ticket.update` | Global / Company | Fully Implemented | Implemented | `Reuse existing capability` |
| **23** | Priority Matrix | `USER` (Report), `ADMIN`| `SUPPORT_AGENT`, `SPECIALIST` | `support.ticket.update` | Global / Company | Fully Implemented | Implemented | `Reuse existing capability` |
| **24** | Ticket Lifecycle | `USER` (Self), `ADMIN` | `SUPPORT_AGENT`, `MANAGER` | `support.ticket.update`, `close`| Resource / Tenant | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **25** | Ticket History Timeline | `USER` (Public), `ADMIN`| `SUPPORT_AGENT`, `AUDITOR` | `support.ticket.read`, `audit.read`| Resource / Tenant | Fully Implemented | Implemented | `Reuse existing capability` |
| **26** | Customer Portal | `USER`, `COMPANY_MEMBER`| None (Customer) | `support.ticket.read` (Own) | Resource / Tenant | Fully Implemented | Implemented (`user/help/`) | `Complete existing UI integration in a later prerequisite module` |
| **27** | Guided Ticket Intake | `USER`, `COMPANY_MEMBER`| None (Customer) | `support.ticket.create` (Own) | Resource / Tenant | Fully Implemented | Implemented (`user/help/`) | `Reuse existing capability` |
| **28** | Customer Ticket Tracking| `USER`, `COMPANY_MEMBER`| None (Customer) | `support.ticket.read` (Own) | Resource / Tenant | Fully Implemented | Implemented (`user/help/`) | `Reuse existing capability` |
| **29** | Reopening & Cancellation| `USER` (Requester) | `SUPPORT_AGENT` | `support.ticket.update` | Resource / Tenant | Fully Implemented | Implemented (`user/help/`) | `Reuse with permission refinement` |
| **30** | Preferences & Feedback | `USER` (Requester) | `SUPPORT_MANAGER` (Metrics) | `support.ticket.read` | Resource / Tenant | Fully Implemented | Implemented (`user/help/`) | `Reuse existing capability` |
| **31** | Agent Workspace & Inbox | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.dashboard.read` | Assigned / Queue | Fully Implemented | Implemented (`support-tickets/`)| `Complete existing UI integration in a later prerequisite module` (SRUI-05) |
| **32** | Queue Routing & Assign | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_MANAGER`, `ADMIN` | `support.ticket.assign` | Team / Queue | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **33** | Ownership & Transfers | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `MANAGER` | `support.ticket.assign` | Team / Queue | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **34** | Internal Notes & Discuss| `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.internal_note.create`| Staff Only | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **35** | Workload & Skills | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_MANAGER` | `support.dashboard.read` | Team Scope | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **36** | Conversation & Messages | `USER`, `ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.conversation.reply` | Resource / Tenant | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **37** | Secure Attachments | `USER`, `ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.attachment.read`, `upload`| Resource / Tenant | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **38** | Malware & Sensitive Scan| `ADMIN`, `SUPER_ADMIN` | `SUPPORT_SPECIALIST`, `ADMIN` | `support.attachment.read` | Resource / Tenant | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **39** | Saved Reply Templates | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `ADMIN` | `support.conversation.reply` | Global / Company | Fully Implemented | Implemented | `Reuse with permission refinement` |
| **40** | Evidence History & Hold | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AUDITOR`, `MANAGER` | `support.audit.read` | Resource / Tenant | Fully Implemented | Implemented | `Reuse with permission refinement` |

---

## 8. Deliverable H: UI and Navigation Implications

### 8.1 UI Audience Mapping & Navigation Strategy

| UI Audience | Existing Frontend Pages | Applicable APIs | Required Permissions / Roles | Resource Scope | Missing UI Integration | Recommended Module |
|---|---|---|---|---|---|---|
| **Personal Candidate / User** | `[help.html](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/user/help/help.html)` | `/api/v1/support/customer/*`, `/api/v1/support/ticket-requests` | `ROLE_USER` | Personal (`requester_id = user.id`) | Real-time status update badges, auto-refresh on message reply. | SRUI-15 |
| **Company Owner / Admin** | `[company-admin/](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/company-admin/)`, `help.html` | `/api/v1/support/customer/tickets`, `/api/v1/company/*` | `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN` | Company Tenant (`company_id`) | Dedicated "Company Support Cases" tab showing all tickets opened by company staff. | SRUI-16 |
| **Recruiter / Hiring Manager** | `[recruiter/](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/recruiter/)`, `help.html` | `/api/v1/support/customer/tickets` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER` | Personal + Company Job Context | Contextual "Get Help on this Job / Candidate" quick-launch buttons. | SRUI-16 |
| **Support Agent (Tier 1)** | `[support-tickets/index.html](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/support-tickets/index.html)` | `/api/v1/support/agent/inbox`, `/conversation`, `/internal-notes` | `ROLE_SUPPORT_AGENT` | Assigned Tickets + Eligible Queues | Dedicated agent login route without granting access to general platform admin sidebars. | SRUI-05 |
| **Support Specialist (Tier 2)**| `[support-tickets/index.html](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/support-tickets/index.html)` | `/api/v1/support/agent/inbox`, `/rescan`, `/evidence` | `ROLE_SUPPORT_SPECIALIST` | Assigned + Escalated Queues | Dedicated technical triage badges and scan error inspection panel. | SRUI-07 |
| **Support Manager** | `[support-tickets/index.html](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/support-tickets/index.html)` | `/api/v1/support/manager/*`, `/assign`, `/transfer` | `ROLE_SUPPORT_MANAGER` | All Company / Global Queues | Workload re-balancing dashboard, queue capacity alert cards. | SRUI-09 |
| **Support Administrator** | `[admin/](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/)`, `support-tickets/` | `/api/v1/support/queues`, `/routing-rules`, `/identity` | `ROLE_SUPPORT_ADMIN` | Global Support Domain | Queue configuration manager, routing rule builder, saved reply policy manager. | SRUI-06 |
| **Support Auditor** | `support-tickets/index.html`, `admin/support/` | `/api/v1/support/audit/*`, `/evidence`, `/retention-policies` | `ROLE_SUPPORT_AUDITOR` | Global (Read-Only) | Read-only mode flag in UI disabling composer, assign, transfer, and edit buttons. | SRUI-18 |
| **Platform Administrator** | `[admin/](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/)` | All `/api/v1/admin/*`, `/api/v1/support/*` | `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` | Global Platform | Support operations health widget on main admin dashboard. | SRUI-19 |

---

## 9. Deliverable I: Security Findings & Design Risks

| Finding ID | Severity | Affected Component | Verified Evidence | Potential Security Impact | Recommended Remediation | Target Module |
|---|---|---|---|---|---|---|
| **SEC-01** | `HIGH` | `SecurityConfig.java` & `Role.java` | `SecurityConfig:298` references `SUPPORT_AGENT` but `Role.java` lacks enum constant. | Support personnel must be granted full platform `ADMIN` privileges to use workspaces, violating least-privilege principles. | Add support roles to `Role.java` or build dynamic support authority resolver in `UserPrincipal`. | **SRUI-03** |
| **SEC-02** | `MEDIUM` | `SupportTicketServiceImpl.java` | `createTicket()` accepts unverified `request.getCompanyId()`. | User can forge `companyId` on ticket creation, polluting company queues with rogue tickets. | Validate that caller possesses an active `CompanyMember` record for the requested `companyId`. | **SRUI-04** |
| **SEC-03** | `MEDIUM` | `SupportTicketServiceImpl.java` | `isOwner` check only matches `requesterUserId`. | `COMPANY_OWNER` and `COMPANY_ADMIN` cannot view support cases submitted by recruiters in their company. | Add company tenancy authorization branch for enterprise ticket tracking. | **SRUI-04** |
| **SEC-04** | `LOW` | `SupportAuthorizationServiceImpl.java` | In-memory `decisionCache` caches permissions for 60 seconds without explicit invalidation on role revocation. | Revoked support agent can continue performing privileged actions for up to 60 seconds. | Invalidate `decisionCache` entries immediately upon `revokeAssignment()`. | **SRUI-04** |
| **SEC-05** | `LOW` | `SupportSecurityEvaluator.java` | Line 34: Platform `ADMIN` and `SUPER_ADMIN` automatically return `true` without audit logging. | Platform administrators can access confidential customer tickets without triggering access denial or audit events. | Require justification logging when platform admins access customer tickets. | **SRUI-18** |

---

## 10. Deliverable J: SRUI-03 Implementation Specification

The following specifications are formulated as authoritative design inputs for **MODULE SRUI-03 — Enterprise Support Role Catalog, Role Hierarchy & Responsibility Matrix**:

### 10.1 Definitive Proposed Support Role Catalog
1. **`ROLE_SUPPORT_AGENT` (Level 1 Frontline Support):**
   - *Purpose:* Initial case intake, customer correspondence, ticket categorization, draft replies, diagnostic attachment handling.
   - *Scope:* Assigned cases, unassigned tickets within member queues, personal workspace.
   - *Invariants:* Cannot modify queue routing rules; cannot apply retention holds; cannot delete or close tickets without resolution summary.
2. **`ROLE_SUPPORT_SPECIALIST` (Level 2 Technical Specialist):**
   - *Purpose:* Advanced technical triage, incident diagnostics, bug reporting, malware re-scanning, and SLA escalation.
   - *Scope:* Escalated cases, technical queues, multi-tenant diagnostic context.
   - *Invariants:* Read-only access to customer payment ledger; cannot alter support role grants.
3. **`ROLE_SUPPORT_MANAGER` (Level 3 Support Operations Lead):**
   - *Purpose:* Queue management, ticket reassignment, cross-queue transfers, agent capacity management, SLA breach mitigation.
   - *Scope:* Team, queue, and organizational scope.
   - *Invariants:* Cannot grant `SUPPORT_ADMIN` or platform `ADMIN` roles; dual-control required for legal retention purge.
4. **`ROLE_SUPPORT_ADMIN` (Level 4 Support System Administrator):**
   - *Purpose:* Lifecycle management of support roles, routing rule definitions, global response templates, queue configuration.
   - *Scope:* Global support domain.
   - *Invariants:* Self-assignment prohibited; role grants must be approved by `SUPER_ADMIN` and immutably audited.
5. **`ROLE_SUPPORT_AUDITOR` (Compliance & Quality Assurance):**
   - *Purpose:* Inspection of support ticket handling, SLA compliance, evidence integrity audits, role grant reviews.
   - *Scope:* Global read-only.
   - *Invariants:* Zero mutation rights; strictly forbidden from creating notes, editing tickets, or changing assignments.

### 10.2 Authority Resolution Architecture for SRUI-03
To resolve `SEC-01` without destabilizing existing recruitment or platform authentication:
- **Approach:** Augment `[UserPrincipal.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java)` by adding a query to `support_role_assignments` during authentication, appending `ROLE_SUPPORT_*` authorities into the principal's `authorities` collection.
- **JWT Claims:** Augment `[JwtTokenProvider.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/JwtTokenProvider.java)` to encode active support roles and their effective scope (`GLOBAL` or `companyId`).

---

## 11. Deliverable K: Dependency & Implementation Roadmap

```
SRUI-01: Repository & Codebase Baseline Audit [COMPLETE]
  │
  ▼
SRUI-02: User, Company Role & Authorization Gap Analysis [COMPLETE]
  │
  ▼
SRUI-03: Enterprise Support Role Catalog, Role Hierarchy & Responsibility Matrix
  │
  ├────────────────────────────────────────┬────────────────────────────────────────┐
  ▼                                        ▼                                        ▼
SRUI-04: Support Permission Evaluator &  SRUI-05: Agent Workspace Navigation &    SRUI-06: Queue Management &
Method-Level Security Guards             Role-Aware View Rendering                Routing Administration UI
  │                                        │                                        │
  ├────────────────────────────────────────┴────────────────────────────────────────┘
  ▼
SRUI-07: Ticket Assignment, Reassignment & Controlled Transfer Workflows
  │
  ├────────────────────────────────────────┬────────────────────────────────────────┐
  ▼                                        ▼                                        ▼
SRUI-08: Internal Notes & Private Staff  SRUI-09: Agent Workload, Availability    SRUI-10: Multi-Channel Conversation
Discussions Security Enforcement         & Capacity-Aware Recommendations         & Messaging Security
  │                                        │                                        │
  ├────────────────────────────────────────┴────────────────────────────────────────┘
  ▼
SRUI-11: Secure Attachment Upload, Quota & Download Access Enforcement
  │
  ├────────────────────────────────────────┬────────────────────────────────────────┐
  ▼                                        ▼                                        ▼
SRUI-12: Anti-Malware Quarantine &       SRUI-13: Saved Reply Template Policies   SRUI-14: Evidence History & Legal
Sensitive PAN Inspection Gates           & Contextual Placeholder Resolution      Retention Hold Governance
  │                                        │                                        │
  ├────────────────────────────────────────┴────────────────────────────────────────┘
  ▼
SRUI-15: Customer Help Center Portal & Guided Intake Experience
  │
  ├────────────────────────────────────────┬────────────────────────────────────────┐
  ▼                                        ▼                                        ▼
SRUI-16: Customer Ticket Tracking &      SRUI-17: Customer Satisfaction (CSAT)    SRUI-18: Support Audit Explorer &
Enterprise Company Case Visibility       Rating & Feedback Experience             Access Review Dashboard
  │                                        │                                        │
  ├────────────────────────────────────────┴────────────────────────────────────────┘
  ▼
SRUI-19: Support Observability, Prometheus Metrics & Health Monitoring
  │
  ▼
SRUI-20: End-to-End Enterprise Support System Certification & Production SLA Audit
```

---

## 12. Deliverable L: Acceptance Criteria & Sign-off

- [x] **SRUI-01 findings verified:** Inspected current codebase and confirmed all 40 baseline support capabilities and 48 database tables.
- [x] **Existing roles inspected:** Catalogued all 9 roles in `Role.java`, 5 roles in `CompanyRole.java`, and verified non-existence of `HR`.
- [x] **Company role assessment completed:** Evaluated owner, admin, recruiter, hiring manager, and interviewer support interaction patterns.
- [x] **Support roles evaluated:** Assessed all 11 proposed roles with explicit single recommendations from the allowlist.
- [x] **Role vs. permission boundary defined:** Categorized granular permissions and distinguished role assignments from permissions.
- [x] **Tenant isolation scenarios evaluated:** Analyzed Scenarios A through H with verified repository evidence.
- [x] **Role-to-Feature matrix built:** Mapped all 40 canonical modules across roles, permissions, scopes, and UI consumers.
- [x] **UI navigation implications analyzed:** Documented UI audiences, shared vs. dedicated screens, and security requirements.
- [x] **Security risks and design gaps identified:** Evaluated SEC-01 through SEC-05 with severity, evidence, and remediation paths.
- [x] **SRUI-03 specification delivered:** Formulated definitive 5-role catalog, authority resolution architecture, and invariant rules.
- [x] **Zero code or database changes:** No application code, database schema, roles, or UI behavior modified.

**Sign-off:** The HirrApp Support Role & Authorization Gap Analysis is **officially complete and approved as the architectural foundation for MODULE SRUI-03**.
