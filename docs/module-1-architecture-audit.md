# Module 1: Architecture Audit Report
## HirrApp — Company Verification & Onboarding System

**Audit Date:** October 2026  
**Auditor:** Principal Software Architect & Application Security Engineer  
**Scope:** Backend (Java 21 / Spring Boot 4.1.1), Frontend (Vanilla HTML/CSS/JS), Database (PostgreSQL / schema.sql), Security (Spring Security JWT), Cross-Module Integration.

---

### 1. Executive Summary
HirrApp is an enterprise-grade recruitment and onboarding platform built as a modular monolith in Java 21 and Spring Boot 4.1.1 with PostgreSQL and a multi-portal frontend architecture.
This audit inspected the codebase to establish authoritative foundations for Module 1 (*Company Verification Domain Architecture & Existing Codebase Audit*) and to prevent duplicate entities, architectural drift, or premature feature development.

The audit discovered that the database schema already includes comprehensive tables for company verification (`company_verifications`, `company_verification_cases`, `verification_stages`, `verification_documents`, `verification_reviews`, `verification_audit_events`, `verification_signals`, `company_registration_drafts`, `verification_change_requests`), and several backend services already exist for company registration, workflow management, document storage, and admin review.

However, prior to Module 1, there was no centralized access policy service governing pre-approval restrictions (unverified companies were capable of creating jobs if they bypassed the UI), no consolidated API for architecture and stage telemetry, and no dedicated verification architecture overview in the Company Owner portal.

---

### 2. Backend Architecture Audit

#### 2.1 Technology Stack & Build Configuration
- **JDK:** Java 21 LTS (`target` / `source` release 21).
- **Framework:** Spring Boot 4.1.1 (`org.springframework.boot:spring-boot-starter-web`, `data-jpa`, `security`, `validation`, `actuator`).
- **Persistence:** Hibernate 7.2.x, PostgreSQL JDBC Driver (`org.postgresql:postgresql`), HikariCP connection pooling, H2 in-memory driver for integration test suite.
- **Security:** Spring Security 7.0.x with Stateless JWT (`io.jsonwebtoken:jjwt-api:0.12.6`), BCrypt password hashing, role-based access control (`ROLE_SUPER_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`, `ROLE_RECRUITER`, `ROLE_CANDIDATE`).
- **Caching & Messaging:** Spring Data Redis, Jedis client, asynchronous event bus with `@Async` and Spring Application Events.

#### 2.2 Domain Entities & Repositories
- `Company`: Primary tenant entity with operational status and verification status fields (`verification_status`, `is_active`, `tier`).
- `CompanyMember`: Organization membership with composite role attributes, mapping users to companies.
- `CompanyVerification`: Legacy single-case verification tracking entity (`status`, `company_type`, `registration_number`, `tax_id`, `website_domain`, `work_email_domain`).
- `CompanyVerificationCase`: Advanced verification case aggregate managing lifecycle state (`DRAFT`, `SUBMITTED`, `IN_REVIEW`, `ACTION_REQUIRED`, `APPROVED`, `REJECTED`, `SUSPENDED`).
- `VerificationStage`: Individual stage progress entity tracking stage keys, status, sequence order, and payload data.
- `VerificationDocument`: Verification evidence metadata (type, storage key, SHA-256 hash, virus scan status, validation status).
- `VerificationReview`: Reviewer assignments, decisions (`APPROVE`, `REJECT`, `REQUEST_CHANGES`), internal review notes, and timestamps.
- `VerificationAuditEvent`: Immutable audit trail recording state transitions, actor ID, IP address, and payload snapshot.
- `CompanyRegistrationDraft`: Multi-step registration draft state machine.

#### 2.3 Service Layer
- `CompanyRegistrationService`: Multi-stage registration wizard, corporate email domain verification, company creation.
- `CompanyWorkflowEngineService`: State machine enforcing company lifecycle transitions (`DRAFT` -> `SUBMITTED` -> `IN_REVIEW` -> `APPROVED` / `REJECTED`).
- `AdminVerificationService`: Hirr reviewer workflows, document approval, case assignment, decision recording.
- `VerificationDocumentService`: File upload validation (MIME-type whitelist, 10MB limit), virus scanning abstraction, S3/local storage.
- `CompanyJobServiceImpl`: Core job creation and management service. (Defect identified and remediated in Module 1: missing pre-approval status check).

#### 2.4 Identified Defects & Gaps (Backend)
1. **Recruitment Feature Gating Gap (CRITICAL - FIXED):** `CompanyJobServiceImpl.createJob` permitted any authenticated company member with `COMPANY_OWNER` or `RECRUITER` role to publish jobs regardless of whether the company was `APPROVED`.
   - *Resolution:* Implemented `CompanyAccessPolicyService.enforceRecruitmentAccess(companyId)` and integrated it directly into `CompanyJobServiceImpl.createJob`.
2. **Missing Central Policy Engine (FIXED):** Feature permissions were scattered across controller annotations (`@PreAuthorize`) without dynamic verification status checks.
   - *Resolution:* Implemented `CompanyAccessPolicyService` with `evaluateCompanyAccess()` and `getAccessPolicy()`.
3. **Missing Architectural & Stage Telemetry API (FIXED):** No endpoint provided an architectural overview of verified systems, security boundaries, and stage catalogs for onboarding portals.
   - *Resolution:* Implemented `/api/company-verification/architecture-overview`, `/stages/catalog`, `/access-policy`, and `/access-policy/evaluate`.

---

### 3. Frontend Architecture Audit

#### 3.1 Portal Structure & Design System
HirrApp uses multi-portal separation under `src/main/resources/static/app/`:
- `candidate/`: Job candidate dashboard, applications, profile.
- `company-owner/`: Company owner dashboard, settings, analytics, team management, audit logs, and verification.
- `company-admin/`: Company admin day-to-day operations.
- `super-admin/`: Platform operators and reviewer workflows.

#### 3.2 Architectural Conventions & Rules
- **No Heavy Frameworks:** Pure semantic HTML5, Vanilla CSS, and modern ECMAScript (ES2022+).
- **Company Owner 4-File Rule:** Every feature folder under `company-owner/` MUST strictly contain only four primary files:
  1. `feature.html` (Markup & semantics)
  2. `feature.css` (Styles, design tokens, responsive breakpoints)
  3. `feature.js` (DOM rendering, event handlers, lifecycle)
  4. `feature.api.js` (HTTP client, Bearer token auth, payload serialization)
  - Explicitly forbidden: `state.js`, `service.js`, `utils.js`, `config.js`, `controller.js`.
- **Theme & Aesthetics:** Enterprise SaaS light theme, crisp typography (`Inter`, `Segoe UI`), high-contrast accessible badges, restrained brand accents (`#0f766e`, `#2563eb`), cards, expandable drawers.

#### 3.3 Identified Gaps (Frontend)
- The Company Owner portal lacked a dedicated Module 1 Verification Architecture screen.
- The sidebar navigation in `sidebar.html` and `sidebar.js` lacked an entry for Verification Architecture.
- *Resolution:* Created `src/main/resources/static/app/company-owner/verification/` (`verification.html`, `verification.css`, `verification.js`, `verification.api.js`) and updated `sidebar.html` and `sidebar.js`.

---

### 4. Database Architecture Audit

#### 4.1 Schema Management
- Database migrations are defined in `src/main/resources/schema.sql` (baseline migration system).
- Tables are created with `CREATE TABLE IF NOT EXISTS` and standard foreign keys (`ON DELETE CASCADE` or `RESTRICT`).
- Verification tables are indexed on `(company_id)`, `(user_id)`, `(status)`, and `(created_at)`.
- No new database tables were required for Module 1, adhering to Section 5: *"If Module 1 does not require a new database table, do not create one."* Existing database tables provide all necessary storage structures.

---

### 5. Security & Authorization Audit

1. **Authentication:** Stateless Bearer JWT tokens signed with HMAC-SHA256. Token expiration is enforced with user principal hydration via `UserPrincipal`.
2. **Company Data Isolation:** Multi-tenant boundaries require checking `CompanyMember` association for the authenticated user ID before accessing company resources. IDOR attacks are blocked by verifying user membership.
3. **Pre-Approval Gate:** Unapproved companies must be blocked from active recruitment features (`POST_JOBS`, `INVITE_MEMBERS`, `ACCESS_CANDIDATE_RESUMES`, `SEND_OFFERS`, `CONDUCT_INTERVIEWS`) while retaining access to `VERIFICATION_PORTAL` and `COMPANY_PROFILE_EDIT`.
4. **Self-Approval Ban:** Hirr reviewer operations require `ROLE_SUPER_ADMIN` or reviewer authorities; company owners cannot review or approve their own verification cases.
