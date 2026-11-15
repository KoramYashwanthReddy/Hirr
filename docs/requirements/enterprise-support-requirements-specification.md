# HirrApp Enterprise Support Requirements Specification

## 1. Document Overview & Architectural Context

This specification defines the functional, nonfunctional, security, and business requirements for the HirrApp Enterprise Support Platform as part of **Phase 1: Architecture Discovery & Service Boundaries** (Module 2 of 120).

The HirrApp recruitment ecosystem serves Candidates, Recruiters, Interviewers, Company Administrators, Company Owners, and Internal Super Administrators. This support platform provides omni-channel ticket management, SLA escalation, multi-tenant RBAC isolation, audit logging, and specialist investigations while preserving existing HirrApp core workflows.

---

## 2. Canonical Actors and Stakeholders

| Actor Code | Canonical Name | Ecosystem Scope | Primary Support Capability |
| :--- | :--- | :--- | :--- |
| `ROLE_USER` / `CANDIDATE` | Job Candidate / Jobseeker | Platform-wide | Submit application support tickets, account assistance, interview appeals |
| `ROLE_RECRUITER` | Recruiter | Company-scoped | Job posting inquiries, applicant review assistance, requisition tickets |
| `ROLE_INTERVIEWER` | Interviewer | Company-scoped | Video room & assessment troubleshooting, candidate interview schedule support |
| `ROLE_COMPANY_ADMIN` | Company Administrator | Company-scoped | User seat management, recruiter workflow inquiries, organizational settings |
| `ROLE_COMPANY_OWNER` | Company Owner | Company-tenant root | Billing, subscription tier escalations, enterprise SLA, compliance exports |
| `ROLE_SUPPORT_AGENT` | Tier 1/2 Support Agent | Global / Queue | Ticket triage, response drafting, tag assignment, candidate assistance |
| `ROLE_SUPPORT_SPECIALIST` | Specialist (Billing / Trust) | Domain-scoped | Invoice adjustments, refund workflows, fraud reports, impersonation alerts |
| `ROLE_SUPPORT_LEAD` | Support Lead / Supervisor | Queue / Team | Reassignments, SLA override, agent QA reviews, queue re-balancing |
| `ROLE_SUPER_ADMIN` | Platform Super Administrator | Enterprise root | System-wide configuration, kill-switch, emergency maintenance, audit inspect |

---

## 3. Functional Requirements Catalog

### SUP-FR-0001: Multi-Channel Support Ticket Intake Portal
- **Category:** `FUNCTIONAL`
- **Priority:** `MANDATORY` (`P0`)
- **Target Module:** Module 21 (Support Ticket Core Service) & Module 26 (Customer Support Portal)
- **Primary Actors:** `ROLE_USER`, `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`
- **Description:** Provide authenticated and guest ticket creation forms capturing issue category, priority, description, contextual URL, browser metadata, and attachments.
- **Acceptance Criteria:**
  1. System creates a unique ticket identifier with format `TICK-[YYYYMMDD]-[UUID8]`.
  2. Contextual tenant ID (`company_id`) is automatically associated if created by a company member.
  3. Form validates required fields (Subject: 5-200 chars, Description: 20-5000 chars).
  4. Attachments must pass antivirus and MIME whitelist checks (`.pdf`, `.png`, `.jpg`, `.log`, `.txt`).

### SUP-FR-0002: Role-Aware Support Agent Workspace & Queue Router
- **Category:** `FUNCTIONAL`
- **Priority:** `MANDATORY` (`P0`)
- **Target Module:** Module 31 (Agent Workspace Core) & Module 36 (Queue & Assignment Engine)
- **Primary Actors:** `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_LEAD`
- **Description:** Comprehensive agent console displaying assigned queues, real-time ticket statuses, SLA countdowns, customer timeline history, and internal note drafting.
- **Acceptance Criteria:**
  1. Support agents view only tickets belonging to assigned queues or unassigned triage queues.
  2. Internal notes are visually demarcated and never exposed to customer APIs or webhook outputs.
  3. Collision detection alerts when multiple agents view or edit the same ticket simultaneously.

### SUP-FR-0003: Ticket Conversation Timeline & Attachment Management
- **Category:** `FUNCTIONAL`
- **Priority:** `MANDATORY` (`P0`)
- **Target Module:** Module 41 (Ticket Conversation Engine) & Module 46 (Attachment Management)
- **Primary Actors:** All Actors
- **Description:** Chronological timeline showing customer messages, agent responses, system events, SLA milestones, and uploaded documents.
- **Acceptance Criteria:**
  1. Message history is immutable; edits create visible version notes.
  2. File attachments are encrypted at rest with company-scoped access validation.
  3. Presigned URLs expire within 15 minutes.

### SUP-FR-0004: Service Level Agreement (SLA) & Automated Escalation Engine
- **Category:** `FUNCTIONAL`
- **Priority:** `HIGH` (`P1`)
- **Target Module:** Module 51 (SLA Management Engine) & Module 56 (Escalation Engine)
- **Primary Actors:** `ROLE_SUPPORT_LEAD`, System Automation
- **Description:** Real-time computation of first-response and resolution SLA targets based on company subscription tier (Enterprise: 1h response, Pro: 4h, Basic: 24h).
- **Acceptance Criteria:**
  1. System fires event `support.ticket.sla_breach_warning` at 75% elapsed SLA.
  2. Automated escalation triggers reassignment to Tier 2 if no response within SLA threshold.
  3. SLA timers pause when ticket status is `WAITING_ON_CUSTOMER`.

---

## 4. Security, Isolation & Compliance Requirements

### SUP-SEC-0001: Strict Multi-Tenant Data Isolation & Company Partitioning
- **Category:** `SECURITY`
- **Priority:** `MANDATORY` (`P0`)
- **Target Module:** Module 11 (Security Architecture) & Module 111 (Security & Isolation)
- **Description:** A company user or administrator must never access, view, search, or mutate tickets, attachments, or conversation logs belonging to another tenant organization.
- **Acceptance Criteria:**
  1. All database queries for company tickets enforce `WHERE company_id = :currentCompanyId`.
  2. Direct Object Reference (IDOR) attempts via `/api/v1/support/tickets/{id}` return HTTP 404 (or 403 Forbidden).
  3. Internal support agents access cross-tenant data only when assigned with logged audit trails.

### SUP-SEC-0002: PII Redaction, DLP & Attachment Quarantine
- **Category:** `SECURITY`
- **Priority:** `MANDATORY` (`P0`)
- **Target Module:** Module 38 (Security Controls) & Module 112 (Data Privacy & Compliance)
- **Description:** Sensitive personal data (Social Security numbers, payment credentials, government IDs) submitted in tickets or chats must be detected and masked.
- **Acceptance Criteria:**
  1. Regex/DLP filters redact card numbers and SSNs before persisting to audit tables.
  2. File uploads undergo asynchronous antivirus scanning before availability in presigned download URLs.
  3. Infected attachments are immediately quarantined with status `QUARANTINED` and administrator alert.

---

## 5. Non-Functional & Operational Requirements

### SUP-NFR-0001: High Throughput & Sub-Second Latency
- **Category:** `NON_FUNCTIONAL`
- **Priority:** `HIGH` (`P1`)
- **Target Module:** Module 116 (High Availability) & Module 117 (Performance Optimization)
- **Description:** The support API must handle peak load of 1,000 ticket operations/sec with p95 response time under 250ms for query operations and under 500ms for ticket creation.

### SUP-NFR-0002: Zero-Loss Event Auditing & Outbox Delivery
- **Category:** `NON_FUNCTIONAL`
- **Priority:** `MANDATORY` (`P0`)
- **Target Module:** Module 91 (Event Bus & Webhooks) & Module 113 (Enterprise Audit Trails)
- **Description:** Every state change, queue reassignment, attachment access, and note creation must produce an immutable audit log record using the transactional outbox pattern.

