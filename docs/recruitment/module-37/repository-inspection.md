# Module 37: Repository Inspection Report

## 1. System Topology & Architecture Baseline

The **HirrApp** backend is an enterprise recruitment and talent management platform architected as a modular monolith in Java 21 and Spring Boot 3.x. The codebase enforces multi-tenancy, transactional consistency, event-driven messaging, and granular role-based security.

### Core Architectural Layers

1. **Security & Ingress Layer:**
   - `JwtAuthenticationFilter`: Extracts and parses JWT bearer tokens, populating `SecurityContext` with verified `UserPrincipal`.
   - `TenantContextFilter`: Extracts `X-Company-Id` header, resolves authorized company membership, and sets tenant context in `TenantContextHolder`.
   - `SecurityConfig`: Configures endpoint authorization rules, CORS, session management (stateless), and password encoders (BCrypt).
   - `InternalServiceSecurityFilter`: Protects internal inter-service endpoints via signed tokens.

2. **Web & Controller Layer:**
   - Recruiter Management: `/api/recruiter/...`, `/api/v1/recruitment/...`
   - Candidate Self-Service: `/api/candidate/...`, `/api/v1/candidate/...`
   - Universal & Public Endpoints: `/api/jobs/...`, `/api/applications/...`
   - Canonical & Admin Operations: `/api/v1/admin/...`

3. **Domain & Service Layer:**
   - Application Lifecycle Engine: `ApplicationLifecycleEngineImpl` manages strict status transitions (`SUBMITTED` -> `UNDER_REVIEW` -> `SCREENED` -> `INTERVIEWING` -> `OFFER` -> `HIRED`).
   - Screening & Evaluation: `HiringCollaborationService`, `ScreeningWorkflowService`, `InterviewEvaluationService`.
   - Compensation & Offer Management: `JobOfferService`, `OfferDeliveryAndNegotiationService`, `CompensationRulesEngine`.
   - Pre-Hire Verification: `PreHireVerificationService`, `PreHireBackgroundCheckEngine`.
   - Communications & Notifications: `RecruitmentCommunicationService`, `NotificationService`.
   - Analytics Read-Model: `RecruitmentAdvancedAnalyticsService`.
   - Caching: `RecruitmentCacheService`.

4. **Persistence & Data Layer:**
   - PostgreSQL 5432 database.
   - Spring Data JPA repositories with explicit tenant querying.
   - Flyway / SQL schema migrations across all modules (V89_1 through V109_1).

5. **Frontend UI Architecture:**
   - Pure vanilla JavaScript (ES6+), HTML5, and CSS3 located in `src/main/resources/static/app/`.
   - Standard 4-file structure for Recruiter features:
     - `feature.html`
     - `feature.css`
     - `feature.js`
     - `feature.api.js`
   - Core API abstraction: `/js/core/api-client.js` backed by `/js/api/http-client.js`.

---

## 2. Directory Layout & Key Components

```
careertrack-backend/
├── src/main/java/com/hyrrapp/
│   ├── common/                       # Shared utilities, event envelopes, tenant context, inbox
│   ├── config/                       # Security, JWT, Redis, Rate limiting configurations
│   ├── gateway/                      # Gateway route registry & rate limits
│   └── modules/
│       ├── application/              # ATS application pipeline, lifecycle engine, submissions
│       ├── auth/                     # JWT provider, UserPrincipal, auth controllers
│       ├── calendar/                 # Calendar sync, availability, webhook handlers
│       ├── candidate/                # Candidate profile, resumes, documents
│       ├── company/                  # Company entity, members, tenant access policies
│       ├── email/                    # Email communication service & templates
│       ├── evaluation/               # Interview evaluations & scorecards
│       ├── interview/                # Interview planning, scheduling, availability
│       ├── jobs/                     # Job management, drafts, eligibility, postings
│       ├── notification/             # Notification service & dispatchers
│       ├── recruitment/              # Recruitment workflows, screening, offers, pre-hire, analytics, cache
│       └── superadmin/               # SuperAdmin governance & system controls
├── src/main/resources/
│   ├── db/manual/                    # Manual SQL migrations (V89_1 -> V109_1)
│   ├── static/                       # Frontend SPA pages, recruiter & user workspaces, static assets
│   └── application.properties        # Application configurations (DB, Redis, Mail, JWT)
└── src/test/java/com/hyrrapp/        # Comprehensive unit & integration testing suites
```

