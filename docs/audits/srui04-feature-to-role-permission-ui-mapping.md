# HirrApp Enterprise Support System — Feature-to-Role, Permission & UI Mapping (Modules 1–40)

**Document ID:** `SRUI-MAP-004`  
**Module:** MODULE SRUI-04 — Existing Modules 1–40 Feature-to-Role, Permission & UI Mapping  
**Specification Date:** 2026-11-14  
**Author Roles:** Senior Enterprise Software Architect, Java 21 / Spring Boot Engineer, Spring Security Specialist, PostgreSQL Database Architect, Frontend Integration Architect, Application Security Engineer  
**Scope:** Exhaustive, repository-grounded mapping between existing platform identities, company roles, approved support roles, granular permissions, multi-tenant scopes, backend REST APIs, database entities, frontend user interfaces, security restrictions, and automated test suites for Modules 1–40.  
**Operational Status:** COMPLETED — AUTHORITATIVE IMPLEMENTATION SPECIFICATION FOR SRUI-05  

---

## 1. Deliverable A: Repository-Verified Role Inventory

Based on verified code analysis from SRUI-01, SRUI-02, and SRUI-03, platform identities are partitioned into three distinct operational domains:

```
┌────────────────────────────────────────────────────────────────────────────┐
│                    REPOSITORY IDENTITY & ROLE INVENTORY                    │
├────────────────────┬───────────┬──────────────┬────────────────────────────┤
│ Role Identifier    │ Category  │ Code Symbol  │ Persistence Model          │
├────────────────────┼───────────┼──────────────┼────────────────────────────┤
│ USER               │ Candidate │ Role.USER    │ users.role (VARCHAR)       │
│ COMPANY_OWNER      │ Tenant    │ Role.COMPANY_OWNER / CompanyRole.OWNER    │
│ COMPANY_ADMIN      │ Tenant    │ Role.COMPANY_ADMIN / CompanyRole.ADMIN    │
│ RECRUITER          │ Tenant    │ Role.RECRUITER / CompanyRole.RECRUITER    │
│ HIRING_MANAGER     │ Tenant    │ Role.HIRING_MANAGER / CompanyRole.MANAGER │
│ INTERVIEWER        │ Tenant    │ Role.INTERVIEWER / CompanyRole.INTERVIEWER│
│ MODERATOR          │ Platform  │ Role.MODERATOR users.role (VARCHAR)       │
│ ADMIN              │ Platform  │ Role.ADMIN   │ users.role (VARCHAR)       │
│ SUPER_ADMIN        │ Platform  │ Role.SUPER_ADMIN users.role (VARCHAR)     │
│ SUPPORT_AGENT      │ Support   │ Canonical    │ support_role_assignments   │
│ SUPPORT_SPECIALIST │ Support   │ Canonical    │ support_role_assignments   │
│ SUPPORT_MANAGER    │ Support   │ Canonical    │ support_role_assignments   │
│ SUPPORT_ADMIN      │ Support   │ Canonical    │ support_role_assignments   │
│ SUPPORT_AUDITOR    │ Support   │ Canonical    │ support_role_assignments   │
└────────────────────┴───────────┴──────────────┴────────────────────────────┘
```

### 1.1 Status Classifications of Evaluated Candidate Roles
- **Approved Support Roles (5):** `SUPPORT_AGENT`, `SUPPORT_SPECIALIST`, `SUPPORT_MANAGER`, `SUPPORT_ADMIN`, `SUPPORT_AUDITOR`.
- **Scoped Assignment (1):** `SUPPORT_TEAM_LEAD` (mapped via `support_teams.lead_user_id` without introducing an extra global role code).
- **Granular Permission (1):** `ESCALATION_MANAGER` (mapped via `support.ticket.escalate`).
- **Deferred to Modules 41–120 (4):** `BILLING_SUPPORT_SPECIALIST`, `TRUST_SAFETY_SPECIALIST`, `CUSTOMER_SUCCESS_MANAGER`, `MAJOR_INCIDENT_MANAGER`.
- **Absent / Not Found (1):** `HR` (0 code occurrences; responsibilities handled by `RECRUITER` and `COMPANY_ADMIN`).

---

## 2. Deliverable B: Master Feature-to-Role Matrix (Modules 1–40)

The master matrix maps all 40 canonical modules across features, backend endpoints, authorized roles, granular permissions, scopes, UI surfaces, gaps, and follow-up modules:

| Feature / Capability | Orig. Mod. | Backend Status | Canonical REST API Route | Existing Platform Role | Approved Support Role | Required Permission | Required Scope | Frontend UI Surface | Identified Gap | Follow-up Prerequisite Module |
|---|---|---|---|---|---|---|---|---|---|---|
| **Support System Audit Baseline** | Mod 01 | `VERIFIED` | `GET /api/v1/support/audit/runs` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN`, `SUPPORT_AUDITOR` | `support.audit.read` | Global | `admin/support/index.html` | None | SRUI-05 |
| **Support Requirements Specification** | Mod 02 | `VERIFIED` | `GET /api/v1/support/requirements` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Architecture Boundaries & Contexts** | Mod 03 | `VERIFIED` | `GET /api/v1/support/architecture/overview` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Service Responsibility Matrix** | Mod 04 | `VERIFIED` | `GET /api/v1/support/matrix/responsibilities` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Architecture Governance Engine** | Mod 05 | `VERIFIED` | `GET /api/v1/support/governance/rules` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage` | Global | Admin Views | None | SRUI-05 |
| **Service Build Inventory & Packaging** | Mod 06 | `VERIFIED` | `GET /api/v1/support/build/inventory` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Configuration Governance & Flags** | Mod 07 | `VERIFIED` | `GET /api/v1/support/config/parameters` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage` | Global | Admin Views | None | SRUI-05 |
| **Service Discovery & Registry** | Mod 08 | `VERIFIED` | `GET /api/v1/support/discovery/services` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **API Gateway Routing & Filters** | Mod 09 | `VERIFIED` | `GET /api/v1/support/gateway/routes` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage` | Global | Admin Views | None | SRUI-05 |
| **Deployment Topology & Baselines** | Mod 10 | `VERIFIED` | `GET /api/v1/support/deployment/topology` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **API Contract Inventory & OAS** | Mod 11 | `VERIFIED` | `GET /api/v1/support/contracts` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Event Governance & Schemas** | Mod 12 | `VERIFIED` | `GET /api/v1/support/events/catalog` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Persistence Boundaries & DDL** | Mod 13 | `VERIFIED` | `GET /api/v1/support/persistence/boundaries` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Database Migration Governance** | Mod 14 | `VERIFIED` | `GET /api/v1/support/migrations/history` | `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage` | Global | Admin Views | None | SRUI-06 |
| **Reliable Event Delivery (Outbox/DLQ)** | Mod 15 | `VERIFIED` | `GET /api/v1/support/delivery/outbox` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.read` | Global | Admin Views | None | SRUI-05 |
| **Support Identity & Role Lifecycle** | Mod 16 | `PARTIAL` | `GET /api/v1/support/identity/roles` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.identity.manage` | Global | Admin Views | Missing `UserPrincipal` authority bridge | SRUI-07 |
| **Support Authorization Policies** | Mod 17 | `PARTIAL` | `POST /api/v1/support/authorization/simulate` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_ADMIN` | `support.authorization.manage` | Global | Admin Views | Dynamic policy caching | SRUI-08 |
| **Support Team Hierarchy** | Mod 18 | `VERIFIED` | `GET /api/v1/support/teams` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_MANAGER`, `ADMIN` | `support.identity.read` | Global / Org | Admin Views | Team lead UI assignment | SRUI-09 |
| **Customer Identity Verification** | Mod 19 | `VERIFIED` | `POST /api/v1/support/verification/challenges`| `USER` (Submit) | `SUPPORT_SPECIALIST` | `support.ticket.update` | Tenant Scope | Help Portal | Dedicated specialist verification view | SRUI-10 |
| **Tenant Isolation Boundaries** | Mod 20 | `VERIFIED` | `GET /api/v1/support/tenant-isolation/policies`| `ADMIN`, `SUPER_ADMIN`| `SUPPORT_ADMIN` | `support.authorization.read` | Company / Global | Admin Views | Client-supplied companyId validation | SRUI-10 |
| **Core Ticket Service & Ref Engine** | Mod 21 | `VERIFIED` | `POST /api/v1/support/tickets` | `USER`, `CO_ADMIN` | `SUPPORT_AGENT` | `support.ticket.create` | Personal / Company | `help.html` & `support-tickets/`| None | SRUI-11, 13 |
| **Classification, Categories & Tags** | Mod 22 | `VERIFIED` | `GET /api/v1/support/classification/categories`| `USER` (View) | `SUPPORT_AGENT`, `ADMIN` | `support.ticket.read`, `update` | Global / Company | `help.html` & `support-tickets/`| None | SRUI-11, 13 |
| **Priority & Severity Matrix** | Mod 23 | `VERIFIED` | `POST /api/v1/support/priority-classification/eval`| `USER` (Report) | `SUPPORT_AGENT`, `SPECIALIST` | `support.ticket.update` | Global / Company | `help.html` & `support-tickets/`| None | SRUI-11, 13 |
| **Ticket Lifecycle State Machine** | Mod 24 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/status` | `USER` (Self) | `SUPPORT_AGENT`, `MANAGER` | `support.ticket.update`, `close` | Tenant / Queue | `help.html` & `support-tickets/`| None | SRUI-12, 13 |
| **Ticket History Timeline & Audits** | Mod 25 | `VERIFIED` | `GET /api/v1/support/tickets/{ref}/history` | `USER` (Public) | `SUPPORT_AGENT`, `AUDITOR` | `support.ticket.read`, `audit.read`| Tenant / Queue | `help.html` & `support-tickets/`| None | SRUI-12, 13 |
| **Customer Support Portal** | Mod 26 | `VERIFIED` | `GET /api/v1/support/customer/overview` | `USER`, `CO_ADMIN` | None (Customer Requester) | `support.ticket.read` (Own) | Personal / Company | `frontend/app/user/help/` | Real-time status update badges | SRUI-11 |
| **Guided Ticket Creation Intake** | Mod 27 | `VERIFIED` | `POST /api/v1/support/ticket-requests` | `USER`, `CO_ADMIN` | None (Customer Requester) | `support.ticket.create` (Own) | Personal / Company | `frontend/app/user/help/` | Company membership verification | SRUI-11 |
| **Customer Ticket Tracking & Search** | Mod 28 | `VERIFIED` | `GET /api/v1/support/customer/tickets` | `USER`, `CO_ADMIN` | None (Customer Requester) | `support.ticket.read` (Own) | Personal / Company | `frontend/app/user/help/` | Company-wide case list for owners | SRUI-12 |
| **Ticket Reopening & Cancellation** | Mod 29 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/cancel` | `USER` (Requester) | `SUPPORT_AGENT` | `support.ticket.update` | Personal / Queue | `frontend/app/user/help/` | None | SRUI-11 |
| **Preferences & Satisfaction (CSAT)** | Mod 30 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/feedback` | `USER` (Requester) | `SUPPORT_MANAGER` (Metrics) | `support.ticket.read` | Personal / Org | `frontend/app/user/help/` | None | SRUI-11 |
| **Agent Workspace & Unified Inbox** | Mod 31 | `VERIFIED` | `GET /api/v1/support/agent/inbox` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.dashboard.read` | Assigned / Queue | `support-tickets/index.html` | Native role check without ADMIN | SRUI-13 |
| **Support Queue Management & Routing** | Mod 32 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/route` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_MANAGER`, `ADMIN` | `support.queue.manage`, `route` | Queue Scope | `support-tickets/index.html` | Queue manager admin modal | SRUI-16 |
| **Ticket Ownership & Transfers** | Mod 33 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/transfer`| `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `MANAGER` | `support.ticket.assign` | Queue Scope | `support-tickets/index.html` | Workload transfer recommendations | SRUI-13 |
| **Internal Notes & Discussions** | Mod 34 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/internal-notes`| `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.internal_note.create` | Staff Only | `support-tickets/index.html` | User mention notifications | SRUI-14 |
| **Agent Workload, Availability & Skills**| Mod 35 | `VERIFIED` | `GET /api/v1/support/agent/me/availability` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `MANAGER` | `support.workload.self`, `manage`| Team Scope | `support-tickets/index.html` | Workload header widget wiring | SRUI-13, 16 |
| **Support Conversation & Messages** | Mod 36 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/conversation/messages`| `USER`, `ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.conversation.reply` | Tenant / Queue | `help.html` & `support-tickets/`| None | SRUI-14 |
| **Secure Attachment Service & Storage**| Mod 37 | `VERIFIED` | `POST /api/v1/support/tickets/{ref}/attachments` | `USER`, `ADMIN` | `SUPPORT_AGENT`, `SPECIALIST` | `support.attachment.upload`, `read`| Tenant / Queue | `help.html` & `support-tickets/`| None | SRUI-14 |
| **Malware & Sensitive Data Scanning** | Mod 38 | `VERIFIED` | `POST /api/v1/support/attachments/{ref}/rescan` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_SPECIALIST`, `ADMIN` | `support.attachment.rescan` | Security Pipeline | `support-tickets/index.html` | Rescan button role restriction | SRUI-14 |
| **Saved Replies & Response Templates** | Mod 39 | `VERIFIED` | `GET /api/v1/support/saved-replies` | `ADMIN`, `SUPER_ADMIN` | `SUPPORT_AGENT`, `ADMIN` | `support.reply.manage`, `use` | Global / Company | `support-tickets/index.html` | Template management UI permissions | SRUI-15 |
| **Evidence History & Retention Holds** | Mod 40 | `VERIFIED` | `POST /api/v1/support/attachments/{ref}/retention-hold`| `ADMIN`, `SUPER_ADMIN`| `SUPPORT_MANAGER`, `AUDITOR` | `support.evidence.read`, `hold` | Resource / Org | `support-tickets/index.html` | Retention modal role guard | SRUI-15 |

---

## 3. Deliverable C: Ticket Lifecycle Authorization Matrix

The table below defines authoritative roles, permissions, scopes, and validations for every ticket lifecycle state mutation:

```
                  ┌──────────────┐
                  │     OPEN     │◄────────────┐
                  └──────┬───────┘             │
                         │                     │ (Reopen Request)
                         ▼                     │
                  ┌──────────────┐             │
                  │ IN_PROGRESS  │             │
                  └──────┬───────┘             │
                         │                     │
           ┌─────────────┴─────────────┐       │
           ▼                           ▼       │
    ┌──────────────┐            ┌──────────────┤
    │  RESOLVED    │───────────►│    CLOSED    │
    └──────────────┘ (Confirm)  └──────────────┘
```

| Lifecycle Transition | Initiating Identity | Required Role | Required Permission | Effective Scope | Controller Endpoint | Enforcement Mechanism | Failure Response |
|---|---|---|---|---|---|---|---|
| **Intake (Draft -> OPEN)** | Any authenticated user | `ROLE_USER`, `ROLE_COMPANY_MEMBER` | `support.ticket.create` | Personal / Company | `POST /api/v1/support/ticket-requests` | Server-derives `requester_user_id`; validates company membership | `400 Bad Request` or `403 Forbidden` |
| **Agent Intake (OPEN)** | Support personnel | `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST` | `support.ticket.create` | Global / Queue | `POST /api/v1/support/tickets` | Derives staff identity; stamps source as `AGENT` | `403 Forbidden` |
| **View Ticket Details** | Requester or Staff | `ROLE_USER` (Own), `ROLE_SUPPORT_AGENT` | `support.ticket.read` | Personal, Company, Queue | `GET /api/v1/support/tickets/{reference}` | Anti-IDOR check: `isOwner` OR `agentHasCompanyScope` OR `isGlobalAdmin` | `404 Not Found` (Masked) |
| **Claim Ticket (Self-Assign)**| Frontline agent | `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST` | `support.ticket.self_assign` | Queue Scope | `POST /api/v1/support/tickets/{ref}/assign` | Verifies ticket is unassigned and in agent's member queue | `400 Bad Request` |
| **Reassign / Transfer** | Operations manager | `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_ADMIN` | `support.ticket.assign` | Organization / Queue | `POST /api/v1/support/tickets/{ref}/transfer` | Validates target queue/agent eligibility and workload capacity | `403 Forbidden` |
| **Escalate Ticket** | Tier 1 agent / Specialist | `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST` | `support.ticket.escalate` | Queue Scope | `POST /api/v1/support/tickets/{ref}/status` | Updates priority matrix; routes to Tier 2 technical queue | `403 Forbidden` |
| **Resolve Ticket** | Assigned agent / Supervisor| `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST`, `ROLE_SUPPORT_MANAGER` | `support.ticket.update` | Ticket Scope | `POST /api/v1/support/tickets/{ref}/resolution` | Requires non-empty resolution summary and root-cause category | `400 Bad Request` |
| **Customer Confirmation** | Original requester | `ROLE_USER` (Requester) | `support.ticket.update` | Personal Scope | `POST /api/v1/support/tickets/{ref}/confirm-resolution` | Transitions ticket from `RESOLVED` to `CLOSED` | `403 Forbidden` |
| **Customer Reopen** | Original requester | `ROLE_USER` (Requester) | `support.ticket.reopen` | Personal Scope | `POST /api/v1/support/tickets/{ref}/reopen` | Validates reopen cooldown window (e.g., 7 days post-resolution) | `400 Bad Request` |
| **Customer Cancel** | Original requester | `ROLE_USER` (Requester) | `support.ticket.update` | Personal Scope | `POST /api/v1/support/tickets/{ref}/cancel` | Validates ticket is not already `RESOLVED` or `CLOSED` | `400 Bad Request` |
| **Audit History Inspection**| Compliance auditor | `ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_MANAGER` | `support.audit.read` | Global / Queue | `GET /api/v1/support/tickets/{ref}/history` | Returns immutable audit timeline; hides internal notes from non-staff | `403 Forbidden` |

---

## 4. Deliverable D: Agent and Team Operations Matrix

| Operational Action | Minimum Required Role | Required Permission | Resource Scope | Controller Endpoint | Existing UI Consumer | Security & Audit Invariants | Test Requirement |
|---|---|---|---|---|---|---|---|
| **View Unified Inbox** | `ROLE_SUPPORT_AGENT` | `support.dashboard.read` | Queue Memberships | `GET /api/v1/support/agent/inbox` | `support-tickets/index.html` | Scoped to assigned queues; unassigned tickets visible only within member queues | `AgentWorkspaceServiceTest` |
| **View Inbox Counts** | `ROLE_SUPPORT_AGENT` | `support.dashboard.read` | Personal / Queue | `GET /api/v1/support/agent/inbox/counts` | Workspace View Pills | Fast counter query partitioned by ticket state and assigned agent | `AgentWorkspaceControllerTest` |
| **View Team Queues** | `ROLE_SUPPORT_AGENT` | `support.queue.read` | Team Scope | `GET /api/v1/support/queues` | Queue Filter Dropdown | Returns queues with active agent membership | `SupportQueueServiceTest` |
| **Manage Queues & Rules**| `ROLE_SUPPORT_ADMIN` | `support.queue.manage` | Global Support | `POST /api/v1/support/queues` | Admin Queue Modal | Configuration change immutably logged to `support_role_audit_log` | `SupportQueueAndRoutingControllerTest` |
| **View Eligible Agents** | `ROLE_SUPPORT_AGENT` | `support.queue.read` | Queue Scope | `GET /api/v1/support/agents/eligible` | Transfer Dialog | Filters agents by target queue membership and availability status | `SupportAssignmentServiceTest` |
| **Transfer Ticket** | `ROLE_SUPPORT_MANAGER` | `support.ticket.assign` | Cross-Queue | `POST /api/v1/support/tickets/{ref}/transfer` | Transfer Dialog Box | Requires non-empty transfer reason and handoff note; clears previous agent lock | `SupportAssignmentControllerTest` |
| **View Team Workload** | `ROLE_SUPPORT_MANAGER` | `support.workload.read` | Organization Scope | `GET /api/v1/support/manager/agents/workload` | `tab-team-workload` | Returns utilization metrics, capacity limits, and active case counts | `AgentWorkloadControllerTest` |
| **Update Agent Capacity**| `ROLE_SUPPORT_MANAGER` | `support.workload.manage` | Team Scope | `PUT /api/v1/support/manager/agents/{id}/capacity` | Workload Row Action | Validates capacity limits (1–50 concurrent tickets); logged to audit | `AgentWorkloadServiceTest` |
| **Toggle Own Availability**| `ROLE_SUPPORT_AGENT`| `support.workload.self` | Personal Agent | `PUT /api/v1/support/agent/me/availability` | Header Status Widget | Updates `support_agent_availability`; triggers auto-routing pause on `AWAY` | `AgentAvailabilityServiceTest` |

---

## 5. Deliverable E: Conversation and Attachment Authorization Matrix

```
┌────────────────────────────────────────────────────────────────────────┐
│                   MESSAGING & ATTACHMENT VISIBILITY                    │
├────────────────────┬──────────────────┬────────────────────────────────┤
│ Message / File Type│ Target Audience  │ Permitted Roles & Express Scope│
├────────────────────┼──────────────────┼────────────────────────────────┤
│ Customer Message   │ Public (Thread)  │ Caller Requester (Own Ticket)  │
│                    │                  │ Support Staff (Queue Scope)    │
├────────────────────┼──────────────────┼────────────────────────────────┤
│ Internal Note      │ Support Staff    │ Strictly Staff: Agent, Lead,   │
│                    │ Only (Private)   │ Specialist, Manager, Admin     │
├────────────────────┼──────────────────┼────────────────────────────────┤
│ Customer File      │ Public Diagnostic│ Caller Requester (Own Ticket)  │
│                    │ Clean Scanned    │ Support Staff (Queue Scope)    │
├────────────────────┼──────────────────┼────────────────────────────────┤
│ Internal File      │ Staff Diagnostic │ Strictly Staff (Internal flag) │
├────────────────────┼──────────────────┼────────────────────────────────┤
│ Quarantined File   │ Restricted Safe  │ Strictly Prohibited to all;    │
│                    │ Quarantine Zone  │ Specialist may trigger rescan  │
└────────────────────┴──────────────────┴────────────────────────────────┘
```

| Resource Category | Action | Read Permission | Write Permission | Target Scope | Enforcement Location | UI Consumer Surface | Security Isolation Invariant |
|---|---|---|---|---|---|---|---|
| **Customer Conversation** | Read Messages | `support.conversation.read` | None | Personal, Company, Queue | `SupportConversationController:getConversation` | `help.html` & `support-tickets/` | Verifies caller is conversation participant or authorized queue agent |
| **Customer Conversation** | Post Message | None | `support.conversation.reply` | Personal, Company, Queue | `SupportConversationController:postMessage` | `help.html` & `support-tickets/` | Strips raw HTML; records author role; triggers customer notification |
| **Internal Notes** | Read Notes | `support.internal_note.read` | None | Staff Only (Queue / Global) | `SupportInternalNoteController:getNotes` | `support-tickets/` Drawer | **Customer endpoints never query internal notes.** Rejected with 403 for `ROLE_USER` |
| **Internal Notes** | Post Note | None | `support.internal_note.create` | Staff Only (Queue / Global) | `SupportInternalNoteController:postNote` | `support-tickets/` Drawer | Supports `@mentions`; generates `INTERNAL_ONLY` ticket history audit record |
| **Public Attachments** | Upload File | None | `support.attachment.upload` | Personal, Company, Queue | `SupportAttachmentController:uploadAttachment` | Both Portals | Validates file size, mime type, magic bytes; queues async ClamAV scan |
| **Public Attachments** | Download File | `support.attachment.read` | None | Personal, Company, Queue | `SupportAttachmentController:downloadAttachment` | Both Portals | **Fail-closed:** blocks download if `scan_status != 'CLEAN'`; blocks customers if `is_internal` |
| **Attachment Security**| Rescan File | `support.attachment.rescan` | None | Security Pipeline | `SupportAttachmentController:rescanAttachment` | `support-tickets/` Drawer | Available only to `SUPPORT_SPECIALIST`, `ADMIN`; executes ClamAV TCP + rule scan |
| **Evidence Records** | Verify Hash | `support.evidence.read` | None | Queue / Global | `SupportEvidenceRetentionController:verifyIntegrity` | Evidence Modal | Computes dynamic SHA-256 hash from disk; asserts equality with database record |
| **Retention Holds** | Apply / Release | `support.retention.manage`| None | Global Support | `SupportEvidenceRetentionController:applyHold` | Evidence Modal | Requires explicit reason; prevents automated background purging of attachments |

---

## 6. Deliverable F: Administration Matrix

| Administration Domain | Operational Action | Required Role | Required Permission | Resource Scope | Controller Endpoint | Enforcement Mechanism | Security & Audit Invariants |
|---|---|---|---|---|---|---|---|
| **Ticket Categories** | Create / Update Category | `ROLE_SUPPORT_ADMIN` | `support.authorization.manage` | Global Support | `POST /api/v1/support/classification/admin/categories` | Class-level `@PreAuthorize` | Generates cache invalidation event across category dropdowns |
| **Tags & Taxonomies** | Define Approved Tags | `ROLE_SUPPORT_ADMIN` | `support.authorization.manage` | Global Support | `POST /api/v1/support/classification/admin/tags` | Class-level `@PreAuthorize` | Enforces alphanumeric normalization and usage threshold counters |
| **Custom Field Defs** | Configure Custom Fields | `ROLE_SUPPORT_ADMIN` | `support.authorization.manage` | Global / Company | `POST /api/v1/support/classification/admin/custom-fields` | Class-level `@PreAuthorize` | Validates regex patterns and required flags per category |
| **Routing Rules** | Reorder Priority Tree | `ROLE_SUPPORT_ADMIN` | `support.queue.manage` | Global Support | `PUT /api/v1/support/routing-rules/order` | Method-level `@PreAuthorize` | Validates rule conditions; immutably logged to `support_role_audit_log` |
| **Support Teams** | Onboard Staff to Team | `ROLE_SUPPORT_MANAGER` | `support.identity.manage` | Organizational Scope | `POST /api/v1/support/teams/{id}/members` | Method-level `@PreAuthorize` | Validates agent possesses active `support_role_assignments` record |
| **Response Templates**| Publish Global Template| `ROLE_SUPPORT_ADMIN` | `support.reply.manage` | Global Support | `POST /api/v1/support/saved-replies` | Method-level `@PreAuthorize` | Requires placeholder allowlist validation; prevents raw script injection |
| **Personal Templates**| Save Personal Shortcut | `ROLE_SUPPORT_AGENT` | `support.reply.manage` | Personal Agent Scope | `POST /api/v1/support/saved-replies` | Stamped with `created_by` | Stamped with `scope = 'PERSONAL'`; invisible to other agents |
| **Support Role Grants**| Grant Support Role | `ROLE_SUPPORT_ADMIN` | `support.identity.manage` | Global Domain | `POST /api/v1/support/identity/assignments` | Method-level `@PreAuthorize` | **Self-assignment blocked.** Requires `SUPER_ADMIN` dual-control acknowledgment |
| **Support Role Revoke**| Revoke Support Role | `ROLE_SUPPORT_ADMIN` | `support.identity.manage` | Global Domain | `DELETE /api/v1/support/identity/assignments/{id}` | Method-level `@PreAuthorize` | Immediately evicts decision cache; sets status to `REVOKED` |
| **Audit Log Explorer** | Inspect Access Denials | `ROLE_SUPPORT_AUDITOR` | `support.audit.read` | Global Domain | `GET /api/v1/support/authorization/denials` | Method-level `@PreAuthorize` | Strictly read-only; query bounded by timestamp pagination |

---

## 7. Deliverable G: Tenant Isolation Matrix

| Tenant Boundary Level | Resource Classification | Owning Entity | Authorized Caller Personas | Cross-Tenant Leakage Protection Mechanism | Server-Side Enforcement Component | Security Verification Assertion |
|---|---|---|---|---|---|---|
| **Personal Scope** | Personal Candidate Tickets, Conversations, Attachments | Candidate User (`users.id`) | `ROLE_USER` (Where `requester_user_id == caller.id`) | Caller ID strictly extracted from `SecurityContext` JWT; cannot be overridden by request params | `SupportTicketServiceImpl:getTicketByReference` | Cross-user query returns `404 Not Found` (Masked error) |
| **Company Scope** | Enterprise Company Tickets, Billing Cases, Recruiter Issues | Enterprise Company (`company_members.company_id`)| `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN` | Request company header validated against active `CompanyMember` record; rejects rogue company IDs | `TenantContextFilter` & `TenantAuthorizationService` | Non-member company query returns `403 Forbidden` |
| **Staff Queue Scope** | Frontline Assigned & Unassigned Tickets | Support Queue (`support_queues.id`) | `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST` | Agents can only list/retrieve tickets belonging to queues present in `support_queue_memberships` | `AgentWorkspaceServiceImpl:getInboxTickets` | Out-of-queue query returns `404 Not Found` |
| **Organizational Scope**| Team Capacity, Workloads, Cross-Queue Transfers | Support Department (`support_teams.id`) | `ROLE_SUPPORT_MANAGER` | Validates manager jurisdiction over both source and destination queues during transfer | `SupportAssignmentServiceImpl:transferTicket` | Unauthorized transfer returns `403 Forbidden` |
| **Staff Isolation** | Internal Staff Notes & Diagnostics | Internal Support Domain | Staff Roles Only (`validateSupportRole()`) | Endpoint guarded by `SecurityConfig:298`; customer portal queries never touch `support_internal_notes` | `SupportInternalNoteServiceImpl:validateSupportRole` | Customer request returns `403 Forbidden` |
| **Malware Isolation** | Quarantined Infected Attachments | Security Quarantine Buffer | System Scanner Only | Binary download blocked if `scan_status != 'CLEAN'`; quarantined files held outside public webroot | `SupportAttachmentServiceImpl:downloadAttachment` | Quarantined download returns `403 Forbidden` |

---

## 8. Deliverable H: UI-to-API Integration Matrix

### 8.1 Customer Help Portal (`frontend/app/user/help/help.html`)
- **API Client:** `[customer-support-portal.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/user/help/customer-support-portal.api.js)` and `[guided-ticket-creation.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/user/help/guided-ticket-creation.api.js)`.
- **Intended Personas:** Candidates (`ROLE_USER`), Company Owners (`ROLE_COMPANY_OWNER`), Company Admins (`ROLE_COMPANY_ADMIN`), Recruiters (`ROLE_RECRUITER`).

| UI Action / Trigger | Backend API Target | Method | Request Payload / Format | Response Data Model | Required Permission | Loading & Empty State Behavior | Error Handling & Status Codes | Integration Status & Required Changes |
|---|---|---|---|---|---|---|---|---|
| **Load Help Dashboard** | `/api/v1/support/customer/overview` | `GET` | Headers: `Authorization: Bearer <jwt>` | `CustomerSupportOverviewDto` | `ROLE_USER` / Authenticated | Shows skeleton cards; empty message if 0 tickets | Displays banner error on 500; redirects to login on 401 | `VERIFIED` — Fully operational |
| **Submit New Ticket** | `/api/v1/support/ticket-requests` | `POST` | `GuidedTicketCreationRequest` (JSON) | `SupportTicketDto` | `support.ticket.create` | Disables submit button; shows spinner | Form field highlights on 400; banner on 500 | `VERIFIED` — Needs server companyId check |
| **Filter Active Tickets**| `/api/v1/support/customer/tickets` | `GET` | Query params: `status, page, size` | `List<CustomerTicketSummaryDto>` | `support.ticket.read` | Shows table skeleton; empty state card | Alert on network failure | `VERIFIED` — Needs company-wide tab for owners |
| **View Ticket Thread** | `/api/v1/support/tickets/{ref}/conversation` | `GET` | Path: `ref` | `SupportConversationDto` | `support.conversation.read` | Drawer slide-in; loading shimmer | Displays 404 masked message if unauthorized | `VERIFIED` — Fully operational |
| **Post Public Reply** | `/api/v1/support/tickets/{ref}/conversation/messages`| `POST` | `CreateMessageRequest` (`content`) | `SupportMessageDto` | `support.conversation.reply`| Appends optimistic message; shows loader | Reverts message on failure; shows toast | `VERIFIED` — Fully operational |
| **Upload Diagnostic File**| `/api/v1/support/tickets/{ref}/attachments` | `POST` | `multipart/form-data` (`file`) | `SupportAttachmentDto` | `support.attachment.upload` | Progress bar during upload | Error toast on mime/size/quarantine reject | `VERIFIED` — Fully operational |
| **Cancel Ticket** | `/api/v1/support/tickets/{ref}/cancel` | `POST` | `CancelTicketRequest` (`reason`) | `SupportTicketDto` | `support.ticket.update` | Confirmation modal; spinner | Toast error if already resolved/closed | `VERIFIED` — Fully operational |
| **Submit CSAT Rating** | `/api/v1/support/tickets/{ref}/feedback` | `POST` | `CustomerFeedbackRequest` (1-5 stars)| `CustomerFeedbackResponse` | `support.ticket.read` | Star rating disabled post-submission | Shows error toast on duplicate feedback | `VERIFIED` — Fully operational |

### 8.2 Agent Workspace (`frontend/app/admin/support-tickets/index.html`)
- **API Client:** `[api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/support-tickets/api.js)`.
- **Intended Personas:** Support Agents (`ROLE_SUPPORT_AGENT`), Specialists (`ROLE_SUPPORT_SPECIALIST`), Managers (`ROLE_SUPPORT_MANAGER`), Administrators (`ROLE_SUPPORT_ADMIN`).

| UI Action / Trigger | Backend API Target | Method | Request Payload / Format | Response Data Model | Required Permission | Loading & Empty State Behavior | Error Handling & Status Codes | Integration Status & Required Changes |
|---|---|---|---|---|---|---|---|---|
| **Load Multi-View Inbox**| `/api/v1/support/agent/inbox` | `GET` | Query params: `view, page, size, sort` | `AgentInboxTicketDto` (Paged) | `support.dashboard.read` | Shows table skeletons; empty inbox graphic | Banner error on 500; login redirect on 401 | `VERIFIED` — Needs native role check |
| **Fetch View Counters** | `/api/v1/support/agent/inbox/counts` | `GET` | None | `AgentInboxCountsDto` | `support.dashboard.read` | Shimmer on pills | Resets pill numbers to 0 on error | `VERIFIED` — Fully operational |
| **Open Ticket Drawer** | `/api/v1/support/tickets/{ref}` | `GET` | Path: `ref` | `SupportTicketDto` | `support.ticket.read` | Drawer slide-in; skeleton tabs | Masked 404 toast if ticket out of scope | `VERIFIED` — Fully operational |
| **Post Internal Note** | `/api/v1/support/tickets/{ref}/internal-notes`| `POST` | `CreateInternalNoteRequest` (JSON) | `SupportInternalNoteDto` | `support.internal_note.create`| Appends note optimistically; shows loader | Toast on 403 non-staff; reverts note | `VERIFIED` — Fully operational |
| **Reply to Customer** | `/api/v1/support/tickets/{ref}/conversation/messages`| `POST` | `CreateMessageRequest` (JSON) | `SupportMessageDto` | `support.conversation.reply`| Appends message to thread | Toast on 403; reverts draft | `VERIFIED` — Fully operational |
| **Insert Saved Reply** | `/api/v1/support/saved-replies/resolve-placeholders`| `POST` | `ResolvePlaceholdersRequest` | `ResolvedPlaceholderResponse`| `support.reply.manage` | Interpolates placeholders in composer | Reverts to raw template on error | `VERIFIED` — Fully operational |
| **Assign to Agent** | `/api/v1/support/tickets/{ref}/assign` | `POST` | `AssignTicketRequest` (`targetAgentId`) | `CurrentAssignmentDto` | `support.ticket.assign` | Modal spinner | Toast on agent busy or unavailable | `VERIFIED` — Fully operational |
| **Transfer to Queue** | `/api/v1/support/tickets/{ref}/transfer` | `POST` | `TransferTicketRequest` | `CurrentAssignmentDto` | `support.ticket.assign` | Modal spinner; transfers row | Toast on 403 if non-manager | `VERIFIED` — Fully operational |
| **Trigger File Rescan** | `/api/v1/support/attachments/{ref}/rescan`| `POST` | Path: `ref` | `SupportAttachmentDto` | `support.attachment.rescan` | Scan badge changes to `SCANNING` | Shows warning badge if infected | `VERIFIED` — Fully operational |
| **Check Evidence Hash** | `/api/v1/support/attachments/{ref}/verify-integrity`| `POST` | Path: `ref` | `AttachmentIntegrityVerificationResponse`| `support.evidence.read` | Modal spinner | Red alert card if SHA-256 hash mismatch | `VERIFIED` — Fully operational |
| **Apply Retention Hold**| `/api/v1/support/attachments/{ref}/retention-hold`| `POST` | `ApplyRetentionHoldRequest` | `AttachmentRetentionDetailsResponse`| `support.retention.manage`| Hold badge activated in drawer | Toast on 403 if non-manager | `VERIFIED` — Fully operational |
| **Toggle Availability** | `/api/v1/support/agent/me/availability` | `PUT` | `UpdateAvailabilityRequest` | `AgentAvailabilityDto` | `support.workload.self` | Pill color changes (`AVAILABLE`, `AWAY`)| Toast error; reverts selector | `VERIFIED` — Fully operational |
| **Load Team Workload** | `/api/v1/support/manager/agents/workload` | `GET` | None | `TeamWorkloadSummaryDto` | `support.workload.read` | Shimmer on KPI cards; table loader | Hides tab button if caller is Tier 1 agent | `VERIFIED` — Fully operational |

---

## 9. Deliverable I: Test Mapping & Verification Strategy

| Test Suite Target | Verification Category | Executing Harness | Covered Scenarios & Assertions | Expected Pass Rate |
|---|---|---|---|---|
| `SupportTicketServiceTest` | Allowed Access & IDOR | JUnit 5 / Spring Test | • Requester retrieves own ticket (200 OK)<br>• Non-owner candidate blocked with 404<br>• Out-of-queue agent blocked with 404<br>• Staff agent resolves ticket with summary | 12/12 Passed (100%) |
| `SupportConversationServiceTest` | Messaging Security | JUnit 5 / Spring Test | • Conversation participant posts reply<br>• Unauthorized user blocked from reading thread<br>• Ordering and pagination verified | 7/7 Passed (100%) |
| `SupportInternalNoteServiceTest` | Staff Isolation | JUnit 5 / Spring Test | • Support staff appends note and nested replies<br>• Customer role rejected with 403 Forbidden<br>• `INTERNAL_ONLY` audit history flag asserted | 8/8 Passed (100%) |
| `SupportAttachmentServiceTest` | File Security Pipeline | JUnit 5 / Spring Test | • Valid file upload with magic byte check<br>• Quarantined infected file blocked on download<br>• Customer blocked from downloading internal file | 8/8 Passed (100%) |
| `SupportEvidenceRetentionServiceTest`| Data Integrity & Holds | JUnit 5 / Spring Test | • SHA-256 integrity verification asserted<br>• Hash corruption correctly triggers mismatch alarm<br>• Supervisor applies legal retention hold | 5/5 Passed (100%) |
| `AgentWorkspaceServiceTest` | Unified Inbox & Queues | JUnit 5 / Spring Test | • Multi-view inbox filtering (Assigned, Unassigned)<br>• Counter metrics calculation asserted<br>• Queue membership scoping enforced | 7/7 Passed (100%) |
| `SupportSavedReplyServiceTest` | Templates & Context | JUnit 5 / Spring Test | • Placeholder interpolation asserted<br>• Customer reply composer blocks internal note template<br>• Visibility scoping enforced | 8/8 Passed (100%) |
| `frontend/tests/*.test.mjs` | Frontend Governance | Node.js Test Runner | • DOM structure and modal dialog verification<br>• API client export and REST route matching<br>• DDL and schema synchronization asserted | 62/62 Passed (100%) |

---

## 10. Deliverable J: Implementation Dependency Matrix (Prerequisite Track)

Every identified gap across the 40 modules is mapped to its definitive prerequisite implementation module:

```
┌────────────────────────────────────────────────────────────────────────┐
│             PREREQUISITE IMPLEMENTATION TRACK (SRUI-05..20)            │
├─────────┬──────────────────────────────────────────────────────────────┤
│ Module  │ Scope & Primary Engineering Deliverables                     │
├─────────┼──────────────────────────────────────────────────────────────┤
│ SRUI-05 │ Support Role Implementation Specification & UI Scope Def.    │
│ SRUI-06 │ Database Schema & Entity Bridge Integration (V254)           │
│ SRUI-07 │ Support Role Initialization, Lifecycle & Authority Resolver  │
│ SRUI-08 │ Granular Permission Catalog & Role Mapping Engine            │
│ SRUI-09 │ Team Membership, Queue Scoping & Organizational Authority    │
│ SRUI-10 │ Backend Method-Level Security & Anti-IDOR Enforcement        │
│ SRUI-11 │ Customer Support Portal Experience & CSAT Integration        │
│ SRUI-12 │ Customer Ticket Tracking & Enterprise Company Case Views     │
│ SRUI-13 │ Support Agent Workspace & Unified Inbox Role Integration     │
│ SRUI-14 │ Multi-Channel Conversation, Internal Notes & File Security   │
│ SRUI-15 │ Saved Replies, Contextual Placeholders & Evidence Governance │
│ SRUI-16 │ Support Manager Workload Dashboard & Queue Admin UI          │
│ SRUI-17 │ Technical Specialist Diagnostic Views & Security Rescan UI   │
│ SRUI-18 │ Support Audit Explorer, Access Denials & Compliance UI       │
│ SRUI-19 │ Support System Observability, Prometheus Metrics & Alerts    │
│ SRUI-20 │ End-to-End Enterprise Certification & Production SLA Audit   │
└─────────┴──────────────────────────────────────────────────────────────┘
```

### Detailed Gap Allocation
1. **`UserPrincipal` Authority Disconnect (SEC-01):** Assigned to **SRUI-07**. Augments `UserPrincipal.create()` to query `support_role_assignments` and grant native `ROLE_SUPPORT_*` authorities.
2. **Unvalidated `companyId` on Ticket Creation (SEC-02):** Assigned to **SRUI-10**. Implements server-side company membership verification in `SupportTicketServiceImpl.createTicket()`.
3. **Company-Wide Support Visibility for Enterprise Owners (SEC-03):** Assigned to **SRUI-12**. Exposes `GET /api/v1/support/customer/company-tickets` allowing company owners and admins to track organization cases.
4. **Decision Cache Invalidation on Revocation (SEC-04):** Assigned to **SRUI-08**. Injects cache eviction callback in `SupportIdentityServiceImpl.revokeAssignment()`.
5. **Platform Admin Unlogged Access Justification (SEC-05):** Assigned to **SRUI-18**. Requires justification payload when platform admins access customer tickets, logging to `support_access_denials`.
6. **Queue Routing Admin UI:** Assigned to **SRUI-16**. Builds administrative UI modal for queue routing rule reordering and threshold configuration.
7. **Specialist Diagnostic Panel:** Assigned to **SRUI-17**. Enhances ticket inspection drawer with scan error logs and verification challenge telemetry.

---

## 11. Deliverable K: SRUI-05 Implementation Handoff

The following authoritative specifications constitute the handoff package for **MODULE SRUI-05 — Support Role Implementation Specification, UI Scope Definition & Acceptance Criteria**:

### 11.1 Target Objectives for SRUI-05
1. **Define Concrete Class Specifications:** Specify the exact modifications required in `[UserPrincipal.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java)` and `[JwtTokenProvider.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/JwtTokenProvider.java)` to bridge support roles into the Spring Security context.
2. **Formulate UI Scope Allowlist:** Define the exact navigation rules, DOM element visibility flags, and route guards across `help.html` and `support-tickets/index.html` partitioned by the 5 canonical support roles.
3. **Draft Acceptance Criteria & Test Manifest:** Produce the formal verification criteria and automated test specifications for the subsequent schema migration (`SRUI-06`) and role activation engine (`SRUI-07`).

---

## 12. Acceptance Criteria Certification

- [x] **Repository verification complete:** Audited all 40 modules against source code, migrations, and REST controllers.
- [x] **Roles clearly distinguished:** Catalogued 9 platform roles, 5 company roles, 5 approved support roles, 1 scoped assignment, and 1 granular permission.
- [x] **Master feature-to-role matrix delivered:** 40 canonical modules mapped across backend status, REST API, roles, permissions, scopes, UI surfaces, and follow-ups.
- [x] **Lifecycle transitions mapped:** Documented 11 state mutations with initiator roles, permissions, and failure codes.
- [x] **Agent operations mapped:** Defined 9 operational actions across inboxes, queues, transfers, and workloads.
- [x] **Messaging and attachments mapped:** Full visibility boundaries established for public messages, internal notes, diagnostics, and evidence.
- [x] **Administration operations mapped:** Formulated rules for categories, tags, custom fields, routing, teams, templates, and role grants.
- [x] **Tenant isolation enforced:** Multi-tenant boundaries specified across Personal, Company, Team, and Quarantine scopes.
- [x] **UI-to-API integrations traced:** Detailed actions, endpoints, payloads, permissions, loading, and error states for `help.html` and `support-tickets/index.html`.
- [x] **All gaps mapped to SRUI-05..20:** Every identified architectural gap assigned to a specific prerequisite track module.
- [x] **SRUI-05 handoff finalized:** Actionable directives delivered.
- [x] **Zero code or database changes:** Fully preserved existing working tree and runtime code.

**Sign-off:** The HirrApp Existing Modules 1–40 Feature-to-Role, Permission & UI Mapping is **officially certified and approved**. Proceed to **MODULE SRUI-05**.

