# Module 02: Domain Boundaries & Single-Writer Ownership Design
## Evidence-Based Domain Decomposition, Single-Writer Invariants & Subdomain Architecture

**Platform:** HirrApp Enterprise Talent Platform  
**Target Architecture:** Tier-1 MNC Microservices Standard (LinkedIn / Netflix Standard)  
**Document Code:** MIGRATION-DELIVERABLE-02-01  
**Author:** Principal Software Architect & Database Architect  
**Status:** Baseline Final  

---

## 1. Executive Summary

This document establishes the definitive, evidence-backed domain boundary and data-ownership architecture for the **HirrApp** platform. Following the initial repository discovery in Module 01, this module:
1. Identifies and formally demarcates the **13 autonomous business domains**.
2. Enforces the non-negotiable **Single-Writer Data Ownership Invariant** across all business aggregates.
3. Maps all 30 monolith packages, 100+ REST controllers, and 150+ JPA entities to their single authoritative domain writer.
4. Audits and registers all existing cross-domain JPA couplings (`@ManyToOne`, `@OneToOne`, `@JoinColumn`), repository cross-injections, and shared transactions.
5. Codifies the ownership boundaries for the **Dynamic Job Form Engine**, ensuring immutable schema versioning and historical candidate answer integrity.
6. Defines the Strangler Fig transitional coexistence architecture allowing the monolith kernel (`hyrrapp-core-backend`) to operate safely alongside extracted services.

### Verified Architectural Classification:
**Modular Monolith with Partial Service Extraction (Maturity Level 2 of 5)**  
- Monolith kernel contains 30 domain modules.
- Extracted services exist for `hyrrapp-billing-service` (8083), `hyrrapp-notification-service` (8082), and `hyrrapp-gateway` (8080).
- Local Compose (`docker-compose.microservices.yml`) runs an isolated services database on port 5433 (`hyrrapp_services`), while the developer host database on port 5432 remains strictly protected and untouched.

---

## 2. The 10 Inviolable Single-Writer Data Ownership Rules

1. **Rule 1 — One Authoritative Writer:** Every business aggregate table is exclusively owned and mutated by exactly one microservice. Other services must not issue `INSERT`, `UPDATE`, or `DELETE` statements against tables they do not own.
2. **Rule 2 — Zero Direct Cross-Database Access:** No service may read from or write to another service's private database schema. All cross-domain operations must occur via explicit REST APIs or Kafka events.
3. **Rule 3 — Cross-Domain Scalar Identifiers:** Domain entities must never maintain physical JPA object associations (`@ManyToOne`, `@OneToOne`, `@ManyToMany`) across service boundaries. Cross-domain references must use scalar primitive identifiers (`Long userId`, `Long companyId`, `Long jobId`).
4. **Rule 4 — No Cross-Domain Repository Access:** A service class must never inject or invoke Spring Data repository interfaces belonging to another domain.
5. **Rule 5 — Events Do Not Transfer Ownership:** Consuming a Kafka domain event does not grant the consumer write authority over the originating aggregate. Consumers may only update their private read projections, indexes, or workflow state.
6. **Rule 6 — Explicit Read Models & Projections:** Denormalized read caches (in Redis or Elasticsearch) must document source events, staleness tolerance, and recovery procedures.
7. **Rule 7 — Sensitive Data Least Privilege:** Authentication hashes, MFA secrets, and payment credentials must never be copied across domain boundaries.
8. **Rule 8 — Full Lifecycle Ownership:** An owning domain is responsible for aggregate creation, validation, mutation, soft-deletion/deactivation, retention, and compliance auditing.
9. **Rule 9 — Transactional Isolation:** No distributed two-phase commit (2PC) or XA transactions across service boundaries. Local consistency is maintained via local ACID transactions; cross-service consistency is achieved via the Transactional Outbox Pattern and eventual consistency.
10. **Rule 10 — Explicit Transitional Monolith Exceptions:** In the monolith kernel, existing cross-domain joins and shared transactions are cataloged as temporary exceptions with documented deprecation criteria.

---

## 3. Discovered Business Domains & Boundaries

### 3.1 Domain 1: Identity & Access Management (IAM)
- **Target Microservice:** `hyrrapp-identity-service` (Port 8081)
- **Authoritative Database Schema:** `hyrrapp_iam_db`
- **Scope & Responsibilities:** User account registration, login credentials, Argon2/BCrypt password hashing, session tokens, JWT issuance, refresh token lifecycle, 2FA/TOTP secrets, external federated OAuth providers (Google, LinkedIn).
- **Exclusions:** Does NOT own user profiles, resumes, professional experience, company memberships, or billing quotas.
- **Authoritative Aggregates:** `User`, `Role`, `UserRole`, `RefreshToken`, `TwoFactorSecret`, `ExternalIdentity`.

### 3.2 Domain 2: Member & Candidate Profile
- **Target Microservice:** `hyrrapp-profile-service` (Port 8084)
- **Authoritative Database Schema:** `hyrrapp_profile_db`
- **Scope & Responsibilities:** Candidate professional profiles, headline, summaries, work experience histories, education records, verified skills, document/resume metadata, job search preferences, profile visibility controls.
- **Exclusions:** Does NOT own user authentication credentials, job applications, or recruiter notes.
- **Authoritative Aggregates:** `UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `UserDocument`, `CandidateResume`, `UserPreference`.

### 3.3 Domain 3: Company & Workspace Organization
- **Target Microservice:** `hyrrapp-company-service` (Port 8088)
- **Authoritative Database Schema:** `hyrrapp_company_db`
- **Scope & Responsibilities:** Company legal identity, brand profiles, tenant workspace isolation, company team members, internal role assignments (Owner, Admin, Recruiter, Hiring Manager, Interviewer), business verification cases, verification audit logs, team requisitions.
- **Exclusions:** Does NOT own job application answers, candidate user accounts, or subscription billing plans.
- **Authoritative Aggregates:** `Company`, `CompanyMember`, `CompanyRolePermission`, `CompanyVerificationCase`, `VerificationDocument`, `HiringManagerWorkspace`, `TeamRequisition`.

### 3.4 Domain 4: Job Marketplace & Dynamic Form Engine
- **Target Microservice:** `hyrrapp-job-service` (Port 8085)
- **Authoritative Database Schema:** `hyrrapp_jobs_db`
- **Scope & Responsibilities:** Job posting lifecycle (Draft, Active, Paused, Closed), job categories, employment types, salary brackets, required/preferred skills, **Dynamic Job Form Engine** (Form definitions, versioned schema snapshots, conditional question branching, validation rules).
- **Exclusions:** Does NOT own submitted application answers or candidate identities.
- **Authoritative Aggregates:** `JobPosting`, `JobCategory`, `JobForm`, `JobFormVersion`.

### 3.5 Domain 5: Talent Pipeline & Application
- **Target Microservice:** `hyrrapp-application-service` (Port 8086)
- **Authoritative Database Schema:** `hyrrapp_app_db`
- **Scope & Responsibilities:** Candidate job applications, submitted answers snapshot (validated against job form version), application status transitions, recruiter notes, candidate Kanban tags, immutable `JobApplicationSubmissionLedger`.
- **Exclusions:** Does NOT mutate job posting criteria, candidate profile skills, or interview scorecards.
- **Authoritative Aggregates:** `JobApplication`, `ApplicationStatusHistory`, `JobApplicationSubmissionLedger`, `RecruiterPipelineStage`, `RecruiterNote`.

### 3.6 Domain 6: Interview & Scheduling Coordination
- **Target Microservice:** `hyrrapp-interview-service` (Port 8089)
- **Authoritative Database Schema:** `hyrrapp_interview_db`
- **Scope & Responsibilities:** Interview round scheduling, participant invitations, external calendar synchronizations (Google, Outlook), interviewer availability windows, evaluation rubrics, structured scorecards.
- **Exclusions:** Does NOT modify application pipeline stage or candidate profile.
- **Authoritative Aggregates:** `Interview`, `InterviewParticipant`, `InterviewFeedback`, `CalendarConnection`, `AvailabilitySlot`, `InterviewerScorecard`, `EvaluationRubric`.

### 3.7 Domain 7: Social Graph & Communication
- **Target Microservice:** `hyrrapp-social-service` (Port 8090)
- **Authoritative Database Schema:** `hyrrapp_social_db`
- **Scope & Responsibilities:** Member and company follow graph, connection requests, direct InMail messaging, real-time WebSocket chat threads, platform activity feed posts.
- **Exclusions:** Does NOT own transactional emails or system alerts.
- **Authoritative Aggregates:** `CompanyFollow`, `MemberConnection`, `CommunicationMessage`, `DirectChatThread`, `MemberFeedPost`.

### 3.8 Domain 8: Recommendation & AI Matching
- **Target Microservice:** `hyrrapp-recommendation-service` (Port 8087)
- **Authoritative Database Schema:** `hyrrapp_rec_db`
- **Scope & Responsibilities:** Candidate-to-job compatibility match scoring, skill gap intelligence, user learning objectives, recommendation impression tracking, recommendation feedback.
- **Exclusions:** Read-only consumer of Profile and Job events; never modifies authoritative profile or job tables.
- **Authoritative Aggregates:** `CandidateJobMatch`, `RecommendationActivity`, `UserLearningObjective`, `UserSavedJob`.

### 3.9 Domain 9: Billing, Subscriptions & Invoicing (Extracted)
- **Target Microservice:** `hyrrapp-billing-service` (Port 8083)
- **Authoritative Database Schema:** `hyrrapp_billing_db`
- **Scope & Responsibilities:** Commercial subscription plans (Free ₹1, Premium ₹5, Pro ₹15), company/user active subscriptions, invoices, payment records, Razorpay webhook reconciliation, commercial entitlement limits.
- **Exclusions:** Does NOT enforce UI authorization directly; exposes entitlement status to gateway and services.
- **Authoritative Aggregates:** `SubscriptionPlanEntity`, `PlanVersionEntity`, `SubscriptionEntity`, `InvoiceEntity`, `PaymentTransactionEntity`.

### 3.10 Domain 10: Multi-Channel Notification & Webhook (Extracted)
- **Target Microservice:** `hyrrapp-notification-service` (Port 8082)
- **Authoritative Database Schema:** `hyrrapp_notif_db`
- **Scope & Responsibilities:** In-app notification inboxes, multi-channel alert dispatch (SMTP Email, SendGrid, Twilio SMS), notification delivery records, alert preferences, outbound webhook retries.
- **Exclusions:** Does NOT originate business decisions; pure event-driven consumer and delivery engine.
- **Authoritative Aggregates:** `NotificationRecord`, `NotificationPreference`, `EmailDeliveryRecord`, `InboundWebhookEvent`, `WebhookDeliveryLog`.

### 3.11 Domain 11: Governance, Audit & Moderation
- **Target Microservice:** `hyrrapp-governance-service` (Port 8091)
- **Authoritative Database Schema:** `hyrrapp_gov_db`
- **Scope & Responsibilities:** SHA-256 hash-chained canonical audit logs, content moderation cases, dynamic feature flag toggles, scheduled automation workflows, third-party ATS integrations.
- **Exclusions:** Does NOT perform unauthorized writes across other business tables; ingests audit events asynchronously.
- **Authoritative Aggregates:** `SuperAdminAuditLog`, `ModerationReport`, `FeatureFlag`, `AutomationRule`, `IntegrationInstance`.

### 3.12 Domain 12: Faceted Search & Indexing
- **Target Microservice:** `hyrrapp-search-service` (Port 8092)
- **Authoritative Store:** Elasticsearch 8 Cluster
- **Scope & Responsibilities:** Global faceted search indexing, candidate discovery queries, saved search alerts, recruitment analytics funnels.
- **Exclusions:** Pure derived read projection; zero authoritative business writes.
- **Authoritative Aggregates:** `UserSearchHistory`, `SavedSearchQuery`, `JobSearchDocument`, `CandidateSearchDocument`.

### 3.13 Domain 13: Shared Contracts & Security Core
- **Target Component:** `services/hyrrapp-common` (Library)
- **Scope & Responsibilities:** Shared zero-persistence DTOs (`ApiResponse<T>`, `PageResponse<T>`), security context utilities (`SignedHeaderExtractor`, `AuthContext`), W3C trace context interceptors, and event envelope schemas.
- **Exclusions:** Strictly zero JPA entities and zero SQL database access.

---

## 4. Strangler Fig Migration & Monolith Coexistence Architecture

During the progressive migration from monolith to microservices:
1. **The Monolith Kernel (`hyrrapp-core-backend:8081`):** Continues to run on port 8081, handling unextracted modules.
2. **The API Gateway (`hyrrapp-gateway:8080`):** Acts as the Strangler Fig router. When a domain service is extracted (e.g., `hyrrapp-identity-service`), the gateway route definition for `/api/v1/auth/**` is switched from `http://hyrrapp-core-backend:8081` to `http://hyrrapp-identity-service:8081`. The frontend requires zero URL or routing changes.
3. **Database Segregation Strategy:** Database schemas will be segregated into distinct PostgreSQL schemas (`iam`, `candidate_profile`, `company_tenant`, `jobs_catalog`, `application_pipeline`) on container port 5433 before physical container extraction.
