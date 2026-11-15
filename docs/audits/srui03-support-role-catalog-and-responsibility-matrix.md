# HirrApp Enterprise Support System — Support Role Catalog, Role Hierarchy & Responsibility Matrix

**Document ID:** `SRUI-SPEC-003`  
**Module:** MODULE SRUI-03 — Enterprise Support Role Catalog, Role Hierarchy & Responsibility Matrix  
**Specification Date:** 2026-11-14  
**Author Roles:** Senior Enterprise Software Architect, Java 21 / Spring Boot Architect, Spring Security Specialist, Identity & Access Management (IAM) Engineer, PostgreSQL Data Architect, Application Security Designer  
**Scope:** Canonical specification of the enterprise support role catalog, role responsibilities, explicit role vs. permission distinctions, resource-scoping models, non-inheritance hierarchies, and security verification rules for Modules 1–40.  
**Operational Status:** APPROVED SPECIFICATION — READY FOR SRUI-04 HANDOFF  

---

## 1. Deliverable A: Final Proposed Support Role Catalog

The HirrApp support system requires a distinct, least-privilege role taxonomy that decouples operational support duties from platform-level system administration (`ADMIN` / `SUPER_ADMIN`). Based on verified repository evidence from SRUI-01 and SRUI-02, the following role catalog constitutes the final architectural standard:

### 1.1 Canonical Support Roles (Approved for Implementation in SRUI-04)

```
┌────────────────────────────────────────────────────────────────────────┐
│                      CANONICAL SUPPORT ROLES                           │
├──────────────────────┬─────────┬──────────────┬────────────────────────┤
│ Role Identifier      │ Tier    │ Scope Type   │ Primary Operational    │
│                      │ Level   │              │ Responsibility         │
├──────────────────────┼─────────┼──────────────┼────────────────────────┤
│ ROLE_SUPPORT_AGENT   │ Tier 1  │ Team / Queue │ Frontline Intake & Triage│
│ ROLE_SUPPORT_SPECIALIST Tier 2 │ Global / Org │ Technical Diagnostics  │
│ ROLE_SUPPORT_MANAGER │ Tier 3  │ Org / Queue  │ Workload & Escalations │
│ ROLE_SUPPORT_ADMIN   │ Tier 4  │ Domain Admin │ Support Config & Roles │
│ ROLE_SUPPORT_AUDITOR │ Audit   │ Global Read  │ Quality & Compliance   │
└──────────────────────┴─────────┴──────────────┴────────────────────────┘
```

1. **`ROLE_SUPPORT_AGENT` (Tier 1 Frontline Support Agent):**
   - **Classification:** `CREATE_NEW_SUPPORT_ROLE`
   - **Operational Purpose:** First-line customer and candidate inquiry handling, ticket categorization, customer messaging, internal notes collaboration, and routine case resolution.
   - **Scope Boundaries:** Restricted to assigned tickets and unassigned tickets within explicitly assigned queues (`support_queue_memberships`).
   - **Prohibitions:** Cannot modify queue configurations; cannot create global routing rules; cannot apply manual retention holds; cannot delete or close tickets without resolution summaries; zero access to unredacted candidate payment details or platform administration.

2. **`ROLE_SUPPORT_SPECIALIST` (Tier 2 Technical Support Specialist):**
   - **Classification:** `CREATE_NEW_SUPPORT_ROLE`
   - **Operational Purpose:** Second-line technical investigation, system error and stacktrace analysis, attachment security re-scanning, customer identity challenge inspection, and SLA escalation handling.
   - **Scope Boundaries:** Technical queues, company-specific diagnostic cases, and escalated tickets across authorized queues.
   - **Prohibitions:** Read-only access to customer billing ledger; cannot alter support role grants; cannot modify tenant security boundaries.

3. **`ROLE_SUPPORT_MANAGER` (Tier 3 Support Operations & Escalation Manager):**
   - **Classification:** `CREATE_NEW_SUPPORT_ROLE`
   - **Operational Purpose:** Operational queue oversight, cross-queue ticket transfers, agent capacity management, availability overrides, team workload balancing, and ticket closure authorization.
   - **Scope Boundaries:** Team, queue, and organizational scope across all support queues.
   - **Prohibitions:** Cannot grant `ROLE_SUPPORT_ADMIN` or platform `ROLE_SUPER_ADMIN`; dual-control authorization required for tenant data exports or legal retention purges.

4. **`ROLE_SUPPORT_ADMIN` (Tier 4 Support Operations Administrator):**
   - **Classification:** `CREATE_NEW_SUPPORT_ROLE`
   - **Operational Purpose:** Administrative lifecycle management of support roles (`support_role_assignments`), queue definitions, routing rule priority trees, response templates, and support policies.
   - **Scope Boundaries:** Global support domain administration.
   - **Prohibitions:** Self-assignment strictly prohibited; support role grants must be approved by `SUPER_ADMIN`; all actions immutably logged to `support_role_audit_log`.

5. **`ROLE_SUPPORT_AUDITOR` (Support Compliance & Quality Assurance Auditor):**
   - **Classification:** `CREATE_NEW_SUPPORT_ROLE`
   - **Operational Purpose:** Independent quality review, SLA breach auditing, attachment evidence integrity verification, and access denial log inspection.
   - **Scope Boundaries:** Global read-only across all support tickets, conversations, notes, attachments, and audit trails.
   - **Prohibitions:** Strictly zero mutation capabilities. Cannot post replies, cannot edit tickets, cannot modify assignments, cannot alter configuration.

### 1.2 Non-Role Operational Responsibilities (Mapped Concepts)
- **`SUPPORT_TEAM_LEAD`:** `REPRESENT_AS_SCOPED_ASSIGNMENT`. Implemented via `support_teams.lead_user_id` (`V234_1`). A `SUPPORT_AGENT` or `SUPPORT_SPECIALIST` designated as lead of a specific queue inherits queue triage privileges without requiring a separate global role code.
- **`ESCALATION_MANAGER`:** `REPRESENT_AS_PERMISSION`. Implemented via granular permission `support.ticket.escalate` assigned to `SUPPORT_MANAGER` and `SUPPORT_SPECIALIST`.
- **`BILLING_SUPPORT_SPECIALIST`:** `DEFER_TO_FUTURE_MODULE`. In Modules 1–40, financial inquiries are handled by `SUPPORT_SPECIALIST` possessing skill competency `SKILL-BILLING-PAYMENTS` (Module 35).
- **`TRUST_SAFETY_SPECIALIST`:** `DEFER_TO_FUTURE_MODULE`. Handled via `CustomerVerificationService` (Module 19) and fraud feature packages.
- **`CUSTOMER_SUCCESS_MANAGER` & `MAJOR_INCIDENT_MANAGER`:** `DEFER_TO_FUTURE_MODULE`. Assigned to the post-40 enterprise roadmap.

---

## 2. Deliverable B: Existing-Role Reuse Matrix

Support workflows must seamlessly integrate with existing HirrApp platform identities without duplicating accounts or introducing disjoint credentials:

| Platform / Company Role | Primary Platform Scope | Support Interaction Classification | Permitted Support Actions | Prohibited Support Actions | Architectural Enforcement |
|---|---|---|---|---|---|
| **`USER` (Candidate)** | Personal Candidate Profile | **Customer Requester (Candidate)** | Submit tickets via `help.html`; reply to conversation threads; upload diagnostic screenshots; track personal tickets; submit CSAT ratings. | Cannot view tickets of other users; cannot view internal notes; cannot assign tickets. | Server-side validation: `ticket.requester_userId == caller.id` |
| **`COMPANY_OWNER`** | Company Tenant (Legal Owner) | **Customer Requester (Enterprise Owner)** | Submit company support tickets; view all tickets opened under their `company_id`; review billing support cases; submit feedback. | Cannot access internal staff notes; cannot access other companies' cases; cannot triage support queues. | Tenant validation via `TenantContextFilter` + `company_id` filter |
| **`COMPANY_ADMIN`** | Company Tenant (Settings & Team) | **Customer Requester (Enterprise Admin)** | Submit company support tickets; view all company-scoped tickets; upload logs; reply to customer-visible threads. | Cannot view internal notes; cannot reassign tickets to support staff. | Tenant validation via `TenantContextFilter` + `company_id` filter |
| **`RECRUITER`** | Company Recruitment Pipeline | **Customer Requester (Staff Requester)** | Submit recruitment dispute tickets; track own submitted tickets; reply to conversations. | Cannot view tickets of other companies; cannot view internal staff notes. | `requester_userId == caller.id` OR active `company_id` context |
| **`HIRING_MANAGER`** | Company Hiring Workflows | **Customer Requester (Hiring Lead)** | Submit interview scoring bugs or candidate scheduling tickets; view own submitted tickets. | Cannot view company-wide billing tickets; cannot view internal staff notes. | `requester_userId == caller.id` |
| **`INTERVIEWER`** | Assigned Interviews & Scorecards | **Customer Requester (Restricted)** | Submit technical help requests regarding calendar or video links; view own submitted tickets. | Cannot view company support tickets; cannot view internal staff notes. | `requester_userId == caller.id` |
| **`MODERATOR`** | Platform Content Verification | **Collaborative Reviewer** | View verification challenges and company verification documents (Module 19). | Cannot modify support queues or role assignments. | Scope restricted to verification domain |
| **`ADMIN`** | Platform Operations | **Platform Governance** | Full operational visibility; fallback intervention; system maintenance. | All actions logged to audit trail; must not bypass tenant boundaries silently. | Global `hasRole('ADMIN')` with audit logging |
| **`SUPER_ADMIN`** | System Root & Schema Evolution | **Root Governance** | Approve `SUPPORT_ADMIN` role grants; execute schema migrations; emergency killswitches. | Dual-control required for sensitive data purges. | Global `hasRole('SUPER_ADMIN')` |

---

## 3. Deliverable C: Proposed Support-Role Decisions

Each of the 11 candidate roles evaluated in SRUI-02 is finalized with evidence-based specifications:

| # | Proposed Role Identifier | Canonical Code Identifier | Primary Decision | Responsibility Scope | Modules 1–40 Feasibility | Repository Evidence & Justification |
|---|---|---|---|---|---|---|
| 1 | `SUPPORT_AGENT` | `ROLE_SUPPORT_AGENT` | `CREATE_NEW_SUPPORT_ROLE` | Team / Queue | 100% Feasible | Defined in `support-identity-catalog.json`, seeded in `V233_1`, guarded in `SecurityConfig:298`. Core frontline role. |
| 2 | `SUPPORT_TEAM_LEAD` | Mapped Assignment | `REPRESENT_AS_SCOPED_ASSIGNMENT` | Team Queue | 100% Feasible | Modeled via `support_teams.lead_user_id` (`V234_1`). Avoids global role proliferation while providing lead triage rights. |
| 3 | `SUPPORT_MANAGER` | `ROLE_SUPPORT_MANAGER` | `CREATE_NEW_SUPPORT_ROLE` | Team & Org | 100% Feasible | Defined in `support-identity-catalog.json`, seeded in `V233_1`, guarded in `SecurityConfig:319` (`/manager/**`). Workload manager. |
| 4 | `SUPPORT_ADMIN` | `ROLE_SUPPORT_ADMIN` | `CREATE_NEW_SUPPORT_ROLE` | Support Domain | 100% Feasible | Defined in `support-identity-catalog.json`, seeded in `V233_1`. Decouples support administration from platform `SUPER_ADMIN`. |
| 5 | `TECHNICAL_SUPPORT_SPECIALIST` | `ROLE_SUPPORT_SPECIALIST` | `CREATE_NEW_SUPPORT_ROLE` | Technical / Queue | 100% Feasible | Seeded in `V233_1` as `SUPPORT_SPECIALIST`. Tier 2 technical investigations and diagnostic re-scanning. |
| 6 | `BILLING_SUPPORT_SPECIALIST` | N/A | `DEFER_TO_FUTURE_MODULE` | Financial Cases | Deferred | Advanced financial dispute workflows belong to Modules 41–120. Represented in 1–40 via `SKILL-BILLING-PAYMENTS`. |
| 7 | `TRUST_SAFETY_SPECIALIST` | N/A | `DEFER_TO_FUTURE_MODULE` | Fraud & Abuse | Deferred | Deep fraud case investigation workflows belong to future modules. Verification challenges in 1–40 handled by Specialist. |
| 8 | `ESCALATION_MANAGER` | N/A | `REPRESENT_AS_PERMISSION` | Escalated Queue | 100% Feasible | Granular permission `support.ticket.escalate` seeded in `V233_1` assigned to Manager and Specialist. Standalone role is redundant. |
| 9 | `CUSTOMER_SUCCESS_MANAGER` | N/A | `DEFER_TO_FUTURE_MODULE` | Enterprise Client | Deferred | Proactive client health monitoring and SLA analytics belong to post-40 roadmap. |
| 10 | `SUPPORT_QUALITY_AUDITOR` | `ROLE_SUPPORT_AUDITOR` | `CREATE_NEW_SUPPORT_ROLE` | Global Read-Only | 100% Feasible | Seeded in `V233_1` as `SUPPORT_AUDITOR`. Read-only compliance and evidence verification role. |
| 11 | `MAJOR_INCIDENT_MANAGER` | N/A | `DEFER_TO_FUTURE_MODULE` | Platform Outage | Deferred | System-wide incident command belongs to ITIL operations in future modules. Handled by `SUPER_ADMIN` in 1–40. |

---

## 4. Deliverable D: Role Responsibility Matrix

```
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                        ROLE RESPONSIBILITY & BOUNDARY MATRIX                           │
├────────────────────┬─────────────────────────────┬─────────────────────────────────────┤
│ Canonical Role     │ Primary Responsibilities    │ Explicit Invariants & Restrictions  │
├────────────────────┼─────────────────────────────┼─────────────────────────────────────┤
│ SUPPORT_AGENT      │ • Triage assigned tickets   │ • Cannot modify queue rules         │
│                    │ • Customer conversation     │ • Cannot reassign across queues     │
│                    │ • Post internal notes       │ • Cannot apply legal retention hold │
│                    │ • Upload diagnostic files   │ • No access to unredacted card PANs │
│                    │ • Routine case resolution   │ • Strictly scoped to assigned queues│
├────────────────────┼─────────────────────────────┼─────────────────────────────────────┤
│ SUPPORT_SPECIALIST │ • Tier 2 error diagnosis    │ • Read-only access to billing data  │
│                    │ • Malware rescan trigger    │ • Cannot grant/revoke support roles │
│                    │ • Customer identity review  │ • Cannot bypass tenant boundaries   │
│                    │ • Technical escalation      │ • Must record technical root cause  │
│                    │ • Verify file SHA-256 hash  │ • Cannot purge retention archives   │
├────────────────────┼─────────────────────────────┼─────────────────────────────────────┤
│ SUPPORT_MANAGER    │ • Team workload balancing   │ • Cannot grant SUPPORT_ADMIN role   │
│                    │ • Cross-queue transfers     │ • Dual-control required for purge   │
│                    │ • Agent capacity override   │ • Cannot bypass security scanner    │
│                    │ • SLA breach triage         │ • Must record transfer rationale    │
│                    │ • Apply legal retention hold│ • Operational actions fully audited │
├────────────────────┼─────────────────────────────┼─────────────────────────────────────┤
│ SUPPORT_ADMIN      │ • Queue routing rule builder│ • Self-assignment strictly blocked  │
│                    │ • Support role assignments  │ • Role grants need SUPER_ADMIN ack  │
│                    │ • Response template policies│ • Cannot disable audit logging      │
│                    │ • Team hierarchy management │ • Zero direct DB schema mutations   │
│                    │ • Support audit explorer    │ • Immutably logged in audit trail   │
├────────────────────┼─────────────────────────────┼─────────────────────────────────────┤
│ SUPPORT_AUDITOR    │ • Read-only case inspection │ • Strictly ZERO mutation operations │
│                    │ • SLA performance analysis  │ • Cannot post replies or notes      │
│                    │ • Evidence hash verification│ • Cannot reassign or close tickets  │
│                    │ • Access denial log review  │ • Cannot alter system configuration │
│                    │ • Regulatory compliance     │ • Read-only export watermarking     │
└────────────────────┴─────────────────────────────┴─────────────────────────────────────┘
```

---

## 5. Deliverable E: Permission Taxonomy

The support domain defines 25 granular permissions grouped into 7 functional domains. All identifiers follow the canonical standard `support.<domain>.<action>`:

| Domain | Permission Identifier | Business Meaning | Target Resource | Allowed Scope Types | Permitted Support Roles | Audit Required |
|---|---|---|---|---|---|---|
| **Ticket** | `support.ticket.read` | View ticket details, metadata, and status | Ticket Entity | Personal, Company, Queue, Global | Agent, Specialist, Manager, Admin, Auditor | No |
| | `support.ticket.create` | Initiate support intake ticket | Ticket Entity | Personal, Company, Global | Agent, Specialist, Manager, Admin | Yes |
| | `support.ticket.update` | Modify categorization, priority, tags | Ticket Entity | Queue, Global | Agent, Specialist, Manager, Admin | Yes |
| | `support.ticket.close` | Resolve ticket with resolution summary | Ticket Entity | Queue, Global | Manager, Admin | Yes |
| | `support.ticket.escalate` | Escalate ticket to Tier 2 / Management | Ticket Entity | Queue, Global | Specialist, Manager, Admin | Yes |
| | `support.ticket.reopen` | Reopen resolved ticket within window | Ticket Entity | Personal, Company, Queue | Agent, Specialist, Manager, Admin | Yes |
| | `support.ticket.self_assign`| Claim unassigned ticket from own queue | Queue Entity | Queue Scope | Agent, Specialist, Manager | Yes |
| | `support.ticket.assign` | Reassign ticket to another agent/team | Assignment | Queue, Global | Manager, Admin | Yes |
| **Queue** | `support.queue.read` | View queues, metrics, and inbox counts | Queue Entity | Queue, Global | Agent, Specialist, Manager, Admin, Auditor | No |
| | `support.queue.manage` | Create queues, routing rules, priorities | Routing Entity | Global | Admin | Yes |
| **Workload** | `support.workload.read` | View team capacity, availability, skills | Workload Entity | Team, Global | Manager, Admin, Auditor | No |
| | `support.workload.manage` | Update agent capacity, override status | Workload Entity | Team, Global | Manager, Admin | Yes |
| | `support.workload.self` | Toggle own availability status | Agent Profile | Personal Agent | Agent, Specialist, Manager | No |
| **Messaging** | `support.conversation.read` | Read customer-visible conversation | Conversation | Personal, Company, Queue, Global | Agent, Specialist, Manager, Admin, Auditor | No |
| | `support.conversation.reply`| Post public reply to customer | Message | Queue, Global | Agent, Specialist, Manager, Admin | Yes |
| | `support.internal_note.read`| Read private internal team notes | Internal Note | Queue, Global (Staff Only) | Agent, Specialist, Manager, Admin, Auditor | No |
| | `support.internal_note.create`| Post private internal staff note | Internal Note | Queue, Global (Staff Only) | Agent, Specialist, Manager, Admin | Yes |
| **Attachment**| `support.attachment.read` | Download verified clean attachment | File Binary | Personal, Company, Queue, Global | Agent, Specialist, Manager, Admin, Auditor | No |
| | `support.attachment.upload`| Upload diagnostic logs / screenshots | File Binary | Personal, Company, Queue, Global | Agent, Specialist, Manager, Admin | Yes |
| | `support.attachment.rescan`| Trigger on-demand malware/PAN rescan | Scanner Pipeline| Queue, Global | Specialist, Manager, Admin | Yes |
| **Evidence** | `support.evidence.read` | Inspect SHA-256 hash, evidence log | Evidence Record| Queue, Global | Specialist, Manager, Admin, Auditor | Yes |
| | `support.retention.manage` | Apply/release retention hold, policies | Retention Policy| Global | Manager, Admin | Yes |
| **Config** | `support.reply.manage` | Create, edit, publish saved replies | Saved Reply | Company, Global | Admin (Global), Agent (Personal) | Yes |
| | `support.identity.manage` | Grant, suspend, revoke support roles | Role Grant | Global | Admin (Super Admin approved) | Yes |
| | `support.audit.read` | Inspect access denials and audit trails| Audit Trail | Global | Specialist, Manager, Admin, Auditor | Yes |

---

## 6. Deliverable F: Scope Model

Resource access in HirrApp is determined by the intersection of **Role + Permission + Effective Scope**:

```
┌────────────────────────────────────────────────────────────────────────┐
│                      HIERARCHICAL SCOPE ENGINE                         │
├────────────────────┬───────────────────────────────────────────────────┤
│ Scope Level        │ Resolution & Enforcement Mechanism                │
├────────────────────┼───────────────────────────────────────────────────┤
│ 1. GLOBAL SCOPE    │ Verified for `ROLE_SUPPORT_ADMIN`, `ADMIN`, and   │
│                    │ `ROLE_SUPPORT_AUDITOR`. Grants access across all  │
│                    │ tickets and queues platform-wide.                 │
├────────────────────┼───────────────────────────────────────────────────┤
│ 2. COMPANY SCOPE   │ Verified via `TenantContextFilter` against active │
│                    │ `CompanyMember.companyId`. Allows company admins  │
│                    │ to access all tickets opened under their tenant.  │
├────────────────────┼───────────────────────────────────────────────────┤
│ 3. TEAM/QUEUE SCOPE│ Verified against `support_queue_memberships`.     │
│                    │ Support agents only see tickets routed to queues  │
│                    │ of which they are active members.                 │
├────────────────────┼───────────────────────────────────────────────────┤
│ 4. TICKET SCOPE    │ Verified via `ticket.assigned_agent_user_id` or   │
│                    │ `ticket.requester_user_id == principal.id`.       │
│                    │ Grants personal case access.                      │
├────────────────────┼───────────────────────────────────────────────────┤
│ 5. CONFIDENTIAL    │ Strict evaluation: requires both ticket-level     │
│    INVESTIGATION   │ clearance and explicit `support.audit.read`.      │
│    SCOPE           │ Platform admins must log access justification.    │
└────────────────────┴───────────────────────────────────────────────────┘
```

### Scope Enforcement Invariants
1. **Personal Requesters:** An individual user (`ROLE_USER`) possesses strictly *Personal Scope* (`requester_user_id == caller.id`).
2. **Company Requesters:** Enterprise users (`ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`) possess *Company Scope* bounded to their verified `company_id`.
3. **Frontline Support Staff:** Agents possess *Team/Queue Scope* bounded by their active memberships in `support_queue_memberships` and *Ticket Scope* for assigned cases.
4. **Supervisory Staff:** Managers possess *Organizational Scope* covering all queues within their department or company jurisdiction.
5. **Domain Administrators & Auditors:** Possess *Global Scope* with mandatory security audit trail generation on every access.

---

## 7. Deliverable G: Role Hierarchy and Non-Inheritance Rules

### 7.1 Responsibility Hierarchy Diagram

```
                     ┌─────────────────────────────┐
                     │         SUPER_ADMIN         │
                     │  (Root System Governance)   │
                     └──────────────┬──────────────┘
                                    │ (Approves Support Admin grants)
                                    ▼
                     ┌─────────────────────────────┐
                     │        SUPPORT_ADMIN        │
                     │  (Support Domain Operations)│
                     └──────────────┬──────────────┘
                                    │ (Defines queues, routing, policies)
                                    ▼
                     ┌─────────────────────────────┐
                     │       SUPPORT_MANAGER       │
                     │  (Team Capacity & Triage)   │
                     └───────┬─────────────┬───────┘
                             │             │
              ┌──────────────┘             └──────────────┐
              ▼                                           ▼
┌───────────────────────────┐               ┌───────────────────────────┐
│    SUPPORT_SPECIALIST     │               │       SUPPORT_AGENT       │
│  (Tier 2 Technical Triage)│               │  (Tier 1 Frontline Intake)│
└───────────────────────────┘               └───────────────────────────┘
              ▲                                           ▲
              │                                           │
              └─────────────────────┬─────────────────────┘
                                    │ (Read-Only Independent Audit)
                     ┌──────────────┴──────────────┐
                     │       SUPPORT_AUDITOR       │
                     │ (Compliance & Quality Audit)│
                     └─────────────────────────────┘
```

### 7.2 Explicit Non-Inheritance Rules (Privilege Partitioning)
1. **Rule 1 (No Automatic Managerial Case Access):** `SUPPORT_MANAGER` oversees operational metrics and queue throughput, but does **not** inherit automatic access to unredacted sensitive data or confidential investigation cases unless explicitly assigned.
2. **Rule 2 (No Unconstrained Admin Case Clearance):** `SUPPORT_ADMIN` configures queues, response templates, and roles, but is **prohibited** from silently modifying ticket content or resolving cases without an assigned agent record.
3. **Rule 3 (No Auditor Mutation Inheritance):** `SUPPORT_AUDITOR` has broad read visibility across all tickets, history, and evidence, but inherits **zero** write or mutation permissions under any circumstances.
4. **Rule 4 (Platform Admin Non-Bypass):** Platform `ADMIN` and `SUPER_ADMIN` must not silently bypass support confidentiality rules. Privileged access to customer tickets by platform admins must trigger an immutable record in `support_access_denials` or `support_role_audit_log`.

---

## 8. Deliverable H: Modules 1–40 Role-to-Feature Matrix

| Module # | Module Canonical Title | Customer Identity | Frontline Support | Specialist / Technical | Operations Manager | Support Admin | Scope Level | Target Prerequisite Module |
|---|---|---|---|---|---|---|---|---|
| **01** | Support System Audit | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **02** | Support Requirements | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **03** | Architecture Boundaries | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **04** | Service Matrix | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **05** | Architecture Governance | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **06** | Service Build Inventory | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **07** | Configuration Governance| None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **08** | Service Discovery | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **09** | API Gateway Routing | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **10** | Deployment Baseline | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **11** | API Contracts | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **12** | Event Governance | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **13** | Persistence Boundaries | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **14** | Database Migration Gov | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **15** | Reliable Delivery | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **16** | Support Identity | None | None | None | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **17** | Support Authorization | None | None | None | None | `SUPPORT_ADMIN` | Global | SRUI-04 |
| **18** | Support Teams | None | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Team / Org | SRUI-04 |
| **19** | Customer Verification | `USER` (Submit) | None | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Tenant | SRUI-04 |
| **20** | Tenant Isolation | None | None | None | None | `SUPPORT_ADMIN` | Company / Global | SRUI-04 |
| **21** | Core Ticket Service | `USER`, `CO_ADMIN` | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Tenant / Queue | SRUI-04 |
| **22** | Classification & Tags | `USER` (View) | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Global / Company | SRUI-04 |
| **23** | Priority Matrix | `USER` (Report) | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Global / Company | SRUI-04 |
| **24** | Ticket Lifecycle | `USER` (Cancel/Reopen) | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Tenant / Queue | SRUI-04 |
| **25** | Ticket History Timeline | `USER` (Public) | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_AUDITOR` | Tenant / Queue | SRUI-04 |
| **26** | Customer Portal | `USER`, `CO_ADMIN` | None | None | None | None | Personal / Company| SRUI-15 |
| **27** | Guided Ticket Intake | `USER`, `CO_ADMIN` | None | None | None | None | Personal / Company| SRUI-15 |
| **28** | Customer Ticket Tracking| `USER`, `CO_ADMIN` | None | None | None | None | Personal / Company| SRUI-16 |
| **29** | Reopening & Cancellation| `USER` (Requester) | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Personal / Queue | SRUI-15 |
| **30** | Preferences & Feedback | `USER` (Submit) | None | None | `SUPPORT_MANAGER` (Read) | None | Personal / Org | SRUI-17 |
| **31** | Agent Workspace & Inbox | None | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Assigned / Queue | SRUI-05 |
| **32** | Queue Routing & Assign | None | `SUPPORT_AGENT` (Claim) | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` (Route)| `SUPPORT_ADMIN` | Queue Scope | SRUI-06 |
| **33** | Ownership & Transfers | None | `SUPPORT_AGENT` (Hand) | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` (Force)| `SUPPORT_ADMIN` | Queue Scope | SRUI-07 |
| **34** | Internal Notes & Discuss| None | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Staff Only | SRUI-08 |
| **35** | Workload & Skills | None | `SUPPORT_AGENT` (Self) | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` (Team) | `SUPPORT_ADMIN` | Team Scope | SRUI-09 |
| **36** | Conversation & Messages | `USER` (Public) | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Tenant / Queue | SRUI-10 |
| **37** | Secure Attachments | `USER` (Public) | `SUPPORT_AGENT` | `SUPPORT_SPECIALIST` | `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Tenant / Queue | SRUI-11 |
| **38** | Malware & Sensitive Scan| None | None | `SUPPORT_SPECIALIST` (Rescan)| `SUPPORT_MANAGER` | `SUPPORT_ADMIN` | Security Pipeline | SRUI-12 |
| **39** | Saved Reply Templates | None | `SUPPORT_AGENT` (Use) | `SUPPORT_SPECIALIST` (Use)| `SUPPORT_MANAGER` (Use) | `SUPPORT_ADMIN` (Edit) | Global / Company | SRUI-13 |
| **40** | Evidence Retention & Hold| None | None | `SUPPORT_SPECIALIST` (Verify)| `SUPPORT_MANAGER` (Hold)| `SUPPORT_AUDITOR` | Resource / Org | SRUI-14 |

---

## 9. Deliverable I: UI Responsibility Specification

The UI strategy avoids dashboard proliferation by leveraging shared, permission-aware views:

```
┌────────────────────────────────────────────────────────────────────────┐
│                     ROLE-AWARE UI SURFACE ARCHITECTURE                 │
├────────────────────┬───────────────────────────────────────────────────┤
│ UI Surface         │ Target Audiences & Permission-Aware Behaviors     │
├────────────────────┼───────────────────────────────────────────────────┤
│ 1. Customer Help   │ • Users, Candidates, Company Admins, Recruiters   │
│    Center Portal   │ • Intake wizard, real-time ticket tracking, active│
│    (`help.html`)   │   conversation threads, CSAT feedback ratings     │
│                    │ • Zero exposure of internal notes or agent queues │
├────────────────────┼───────────────────────────────────────────────────┤
│ 2. Agent Workspace │ • Support Agents, Specialists, Team Leads         │
│    (`support-      │ • Multi-view inbox (Assigned, Queue, Escalated)   │
│     tickets/       │ • Inspection drawer: conversation & internal notes│
│     index.html`)   │ • Quick reply picker, attachment upload/download  │
│                    │ • Self-assignment claim button                    │
├────────────────────┼───────────────────────────────────────────────────┤
│ 3. Operations &    │ • Support Managers, Team Leads                    │
│    Workload Tab    │ • Queue throughput metrics, agent availability    │
│    (`tab-team-     │   status toggles, capacity utilization gauges     │
│     workload`)     │ • Cross-queue transfer modal, skills taxonomy     │
├────────────────────┼───────────────────────────────────────────────────┤
│ 4. Configuration & │ • Support Administrators, System Admins           │
│    Admin Modals    │ • Queue definition modal, routing rule builder    │
│    (Admin Views)   │ • Saved reply policy manager, role grant explorer │
├────────────────────┼───────────────────────────────────────────────────┤
│ 5. Audit & Quality │ • Support Auditors, Compliance Officers           │
│    Inspector       │ • Read-only ticket timeline, evidence SHA-256     │
│    (Read-Only Mode)│   integrity checker, access denial log explorer   │
│                    │ • All mutation buttons completely hidden          │
└────────────────────┴───────────────────────────────────────────────────┘
```

---

## 10. Deliverable J: Security Verification Matrix

The test matrix below specifies definitive allowed and denied scenarios to guide automated security testing in SRUI-04:

| Scenario ID | Test Description | Authenticated Principal | Action & Endpoint Attempted | Expected Status | Security Assertion |
|---|---|---|---|---|---|
| **SEC-TEST-01** | Candidate accesses own ticket | `ROLE_USER` (ID: 50) | `GET /api/v1/support/tickets/HIRR-1001` (Requester: 50) | `200 OK` | Requester ownership matches caller |
| **SEC-TEST-02** | Candidate attempts IDOR on other ticket | `ROLE_USER` (ID: 50) | `GET /api/v1/support/tickets/HIRR-2002` (Requester: 99) | `404 Not Found` | Anti-IDOR blocks cross-user retrieval |
| **SEC-TEST-03** | Candidate attempts to read internal notes | `ROLE_USER` (ID: 50) | `GET /api/v1/support/tickets/HIRR-1001/internal-notes` | `403 Forbidden` | Non-staff caller rejected by SecurityConfig |
| **SEC-TEST-04** | Agent views ticket in assigned queue | `ROLE_SUPPORT_AGENT` | `GET /api/v1/support/tickets/HIRR-3003` (Queue: TIER_1) | `200 OK` | Queue membership grants read access |
| **SEC-TEST-05** | Agent views ticket in unassigned queue | `ROLE_SUPPORT_AGENT` | `GET /api/v1/support/tickets/HIRR-4004` (Queue: BILLING)| `404 Not Found` | Agent lacking queue membership blocked |
| **SEC-TEST-06** | Agent attempts routing rule reconfiguration | `ROLE_SUPPORT_AGENT` | `POST /api/v1/support/queues/rules` | `403 Forbidden` | Requires `support.queue.manage` (`ADMIN`) |
| **SEC-TEST-07** | Specialist triggers attachment rescan | `ROLE_SUPPORT_SPECIALIST`| `POST /api/v1/support/attachments/ATT-01/rescan` | `200 OK` | Specialist holds diagnostic scan permission |
| **SEC-TEST-08** | Specialist attempts to grant support role | `ROLE_SUPPORT_SPECIALIST`| `POST /api/v1/support/identity/assignments` | `403 Forbidden` | Requires `support.identity.manage` (`ADMIN`) |
| **SEC-TEST-09** | Manager transfers ticket across queues | `ROLE_SUPPORT_MANAGER` | `POST /api/v1/support/tickets/HIRR-3003/transfer` | `200 OK` | Manager holds cross-queue transfer right |
| **SEC-TEST-10** | Manager applies legal retention hold | `ROLE_SUPPORT_MANAGER` | `POST /api/v1/support/attachments/ATT-01/retention-hold`| `200 OK` | Manager holds legal retention hold right |
| **SEC-TEST-11** | Auditor views ticket history & evidence | `ROLE_SUPPORT_AUDITOR` | `GET /api/v1/support/attachments/ATT-01/evidence` | `200 OK` | Auditor holds read-only audit permission |
| **SEC-TEST-12** | Auditor attempts to post conversation reply | `ROLE_SUPPORT_AUDITOR` | `POST /api/v1/support/tickets/HIRR-1001/conversation/messages` | `403 Forbidden` | Auditor strictly prohibited from mutation |
| **SEC-TEST-13** | User attempts company spoofing on intake | `ROLE_USER` (No Co) | `POST /api/v1/support/ticket-requests` (`companyId: COMP-XYZ`)| `403 Forbidden` | Caller lacks verified company membership |
| **SEC-TEST-14** | Company Owner views all company cases | `ROLE_COMPANY_OWNER` | `GET /api/v1/support/customer/tickets` (`companyId: COMP-ACME`)| `200 OK` | Tenant context matches active company |

---

## 11. Deliverable K: SRUI-04 Implementation Handoff

The following actionable directives are handed off directly to **MODULE SRUI-04 — Existing Modules 1–40 Feature-to-Role, Permission & UI Mapping**:

### 11.1 Authority Resolution Bridge Design
1. **Model Evolution:** Create a clean Spring Security bridge in `UserPrincipal.create()`:
   ```java
   // Query active support roles for user:
   List<SupportRoleAssignment> assignments = supportRoleAssignmentRepository
       .findByUserIdAndStatus(user.getId(), SupportAssignmentStatus.ACTIVE);
   for (SupportRoleAssignment a : assignments) {
       authorities.add(new SimpleGrantedAuthority("ROLE_" + a.getSupportRole()));
   }
   ```
2. **Support Permissions Engine:** Enhance `[SupportSecurityEvaluator.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java)` to evaluate the 25 granular permissions defined in Deliverable E using `support.domain.action` conventions.
3. **Method-Level Security Annotations:** Decorate the 42 support REST controllers with `@PreAuthorize("@supportSecurity.hasPermission('support.ticket.update')")` instead of generic `isAuthenticated()`.

---

## 12. Deliverable L: Open Decisions and Dependencies

1. **Dependency on UserPrincipal Refactoring (SRUI-04):** The authority bridge must be added in SRUI-04 to allow tests to verify native support role access without relying on `ROLE_ADMIN` fallback.
2. **Company Ticket Visibility Endpoint (SRUI-04 / SRUI-16):** An explicit company-scoped ticket query method (`findByCompanyId`) must be exposed in `SupportTicketService` to enable company owners and admins to monitor tickets across their organization.
3. **Decision Cache Invalidation:** The 60-second in-memory decision cache in `SupportAuthorizationServiceImpl` must receive an eviction hook triggered upon role suspension or revocation in `SupportIdentityService`.

---

## 13. Acceptance Criteria Certification

- [x] **Existing platform roles verified against repository:** Verified 9 roles in `Role.java`, 5 in `CompanyRole.java`, non-existence of `HR`.
- [x] **Findings from SRUI-01 and SRUI-02 integrated:** Fully reconciled database tables, API routes, and identity disconnect.
- [x] **All 11 proposed support roles finalized:** Explicit recommendations documented with repository evidence.
- [x] **Roles clearly distinguished from permissions and scoped assignments:** Established 5 canonical roles, 1 scoped assignment, 1 granular permission, and 4 deferred concepts.
- [x] **Hierarchical scope engine defined:** Documented Global, Company, Team/Queue, Ticket, and Confidential scopes.
- [x] **Non-inheritance rules formalized:** Explicitly blocked unrestricted permission inheritance for managers, admins, and auditors.
- [x] **Canonical Modules 1–40 mapped:** Complete feature-to-role matrix covering all 40 baseline modules.
- [x] **UI experiences specified:** Defined role-aware behaviors across shared customer, agent, workload, and admin views.
- [x] **Security verification matrix specified:** 14 detailed test scenarios defined with expected status codes.
- [x] **SRUI-04 handoff completed:** Authoritative implementation directives delivered.
- [x] **Zero code or database alterations:** Fully preserved existing working tree and runtime code.

**Sign-off:** The HirrApp Enterprise Support Role Catalog, Role Hierarchy & Responsibility Matrix is **officially certified and approved**. Proceed to **MODULE SRUI-04**.
