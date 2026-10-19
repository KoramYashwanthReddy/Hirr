# hyrrapp Backend - Smart Job Application Management System

hyrrapp is a production-grade Job Application Management System backend built with **Spring Boot 4.1.1** and **Java 21**, backed by **PostgreSQL** and secured with **Spring Security** and **JWT**.

---

## Roadmap & Module Checklist

- [x] **Module 1 — Authentication & Authorization**
- [x] **Module 2 — User Management**
- [x] **Module 3 — Job Application Management**
- [x] **Module 4 — Application Pipeline & Status Workflow**
- [x] **Module 5 — Interview Management & Scheduling**
- [x] **Module 6 — Dashboard & Analytics**
- [x] **Module 7 — Search & Filtering**
- [x] **Module 8 — Validation & Exception Handling**
- [x] **Module 9 — API Response & DTO Layer**
- [x] **Module 10 — Database & Persistence**
- [x] **Module 11 — Notification Management**
- [x] **Module 12 — Email & Communication Management**
- [x] **Module 13 — Calendar & External Scheduling Integration**
- [x] **Module 14 — Event & Automation Engine**
- [x] **Module 15 — WebSocket & Real-Time Updates**
- [x] **Module 16 — User Preferences & Personalization**
- [x] **Module 17 — Advanced Analytics & Reporting**
- [x] **Module 18 — Production Hardening, Observability & Deployment**
- [x] **Module 19 — Redis Infrastructure, Security, Caching & Acceleration**

---

## Architecture Overview

- **Java Version**: 21
- **Framework**: Spring Boot 4.1.1
- **Database**: PostgreSQL (with in-memory H2 test profile for automated tests)
- **ORM**: Spring Data JPA / Hibernate (Criteria API & Spring Data Specifications for dynamic search)
- **Security**: Spring Security (Stateless JWT Authentication, BCrypt Password Hashing, Role-Based Access Control, Security Headers)
- **Observability**: Spring Boot Actuator (Health, Info, Liveness & Readiness Probes, Micrometer Metrics)
- **Validation**: Jakarta Bean Validation
- **Architecture Style**: Modular Monolith with Clean Layered Architecture (Controller -> Service -> Repository -> Entity + DTOs)

---

## Technical Documentation & Architecture Directory

All module audit reports, architectural specifications, domain schemas, runbooks, and implementation guides are organized by domain in the [`docs/`](docs/) directory:

- 📖 **[Master Documentation Index](docs/README.md)** — Central documentation catalog across all subsystems.
  - **[Profiles Platform](docs/profiles/)**: Candidate dashboard, personal & company profile editor, RBAC, and privacy.
  - **[Subscription & Billing](docs/subscription/)**: Commercial billing, checkout state machines, and payment integration.
  - **[Recommendation Engine](docs/recommendation-engine/)**: Candidate-job matching, ranking, and Grafana dashboards.
  - **[Company Verification](docs/company-verification/)**: Business registration, stage-gate workflows, and audit logs.
  - **[Calendar & Scheduling](docs/calendar/)**: Event management, external sync, and conflict reconciliation.
  - **[Integrations & Webhooks](docs/integrations/)**: Webhook delivery engine, resilience, and ATS connectors.
  - **[Platform & Operations](docs/platform/)**: Docker deployment, configuration, identity SSO, security, and runbooks.

---

## Environment Configuration & Secrets Management

HirrApp strictly enforces externalized environment-based secret management across local development, CI/CD, and production environments.

### Local Quickstart

1. **Clone the repository**:
   ```bash
   git clone https://github.com/KoramYashwanthReddy/Hirr.git
   cd careertrack-backend
   ```

2. **Configure Local Environment**:
   Copy `.env.example` to `.env` in the project root:
   - **PowerShell**:
     ```powershell
     Copy-Item .env.example .env
     ```
   - **Bash**:
     ```bash
     cp .env.example .env
     ```

3. **Update `.env` Credentials**:
   Edit `.env` and fill in your local PostgreSQL password, Redis configuration, SMTP credentials, and a strong JWT secret (min 64 hex characters):
   ```env
   DB_PASSWORD=your_local_postgres_password
   JWT_SECRET=your_long_random_hex_secret_key_min_64_chars
   ```
   > [!IMPORTANT]
   > The `.env` file is protected by `.gitignore` and **must never be committed** to version control.

4. **Run Database & Infrastructure (Docker Compose)**:
   ```bash
   docker-compose up -d
   ```

5. **Start Application**:
   ```bash
   .\mvnw.cmd spring-boot:run
   ```

---

## Implemented Modules

### 01. Authentication & Authorization (Module 1)
- User Registration (`POST /api/auth/register`) strictly defaulting to `ROLE_USER`
- User Login (`POST /api/auth/login`) returning HMAC-SHA256 JWT access token
- Authenticated profile verification (`GET /api/auth/me`)
- Stateless authentication filter and custom entry points (401 Unauthorized, 403 Forbidden)

### 02. User Management (Module 2)
- **User Profile**: View own profile (`GET /api/users/me`), update name/email (`PUT /api/users/me`), change password (`PUT /api/users/me/password`).
- **Admin Management**: Paginated user listing (`GET /api/admin/users`), view user details (`GET /api/admin/users/{id}`), activate/deactivate account (`PUT /api/admin/users/{id}/status`), delete account (`DELETE /api/admin/users/{id}`).
- **Guardrails**: Admins cannot deactivate or delete their own accounts. Deactivated accounts cannot authenticate.
- **Admin Provisioning**: Automated bootstrap runner seeds admin account from configuration properties.

### 03. Job Application Management (Module 3)
- **Core Domain & CRUD**: Create (`POST /api/applications`), view list (`GET /api/applications`), view single (`GET /api/applications/{id}`), update (`PUT /api/applications/{id}`), delete (`DELETE /api/applications/{id}`).
- **Ownership Isolation**: Every application is strictly bound to its creator (`User`). Inaccessible lookups return `404 Not Found` (IDOR defense).
- **Metadata**: Company, job title, URL, location, employment type (`FULL_TIME`, `PART_TIME`, `CONTRACT`, etc.), salary (`BigDecimal`), applied date, notes.

### 04. Application Pipeline & Status Workflow (Module 4)
- **Pipeline Stages**: `APPLIED` -> `SCREENING` -> `INTERVIEW` -> `OFFER` -> `REJECTED` / `WITHDRAWN`.
- **Transitions Engine**: Forward transitions, backward corrections, withdraw (`POST /withdraw`), reopen (`POST /reopen`).
- **Audit History**: Immutable chronological tracking of application status changes in `application_status_history`.
- **Pipeline Views**: Grouped pipeline stages (`GET /api/applications/pipeline`) and stage counts (`GET /api/applications/pipeline/summary`).

### 05. Interview Management & Scheduling (Module 5)
- **Rounds (`InterviewRound`)**: `HR`, `TECHNICAL`, `MANAGERIAL`, `FINAL`, `OTHER`.
- **Types (`InterviewType`)**: `PHONE`, `VIDEO`, `ONSITE`, `OTHER`.
- **Statuses (`InterviewStatus`)**: `SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`, `NO_SHOW`.
- **Precondition Check**: Interviews can only be scheduled for applications currently in `INTERVIEW` status.
- **Overlap Conflict Engine**: Automatic detection of calendar conflicts across active interviews (`SCHEDULED`, `RESCHEDULED`) using `startA < endB AND endA > startB` returning `409 Conflict`.
- **Reschedule Engine**: Excludes target interview from self-conflict checks and sets status to `RESCHEDULED`.
- **Audit Trail**: Every status transition atomically creates an immutable `InterviewStatusHistory` record.

### 06. Dashboard & Analytics (Module 6)
- **Read-Only Aggregation**: Real-time metrics, distributions, trends, and conversion funnels directly from PostgreSQL source tables.
- **Zero-Data Safety**: Brand-new users receive 0 counts and `0.00%` rates with zero errors.
- **Conversion Metrics**: Funnel breakdown (`interviewRate`, `offerRate`) using `BigDecimal` (2 decimal places).
- **Combined Overview**: Single endpoint (`GET /api/dashboard`) returning complete frontend dashboard state.

### 07. Search & Filtering (Module 7)
- **Dynamic Criteria API Specifications**: Parameterized JPA Specifications building `WHERE` predicates entirely at the database level.
- **Keyword Search**: Case-insensitive partial matching across `companyName`, `jobTitle`, `location`, and `notes`.
- **Granular Filters**: Status (`ApplicationStatus`), Employment Type (`EmploymentType`), Company (`company`), Job Title (`jobTitle`), Location (`location`), Date Range (`fromDate`, `toDate` on `appliedDate`), Salary Bounds (`minSalary`, `maxSalary`).
- **Interview Search**: Dynamic search on interviews (`GET /api/interviews/search`) supporting `status`, `round`, `interviewType`, and `scheduledAt` date bounds.
- **Strict Ownership & IDOR Protection**: Unconditionally bound to `user.id` or `application.user.id` from JWT `SecurityContext`.
- **Database Pagination & Whitelisted Sorting**: Configurable page index, page size (1–50, default 10), and strict whitelist of sort properties.

### 08. Validation & Exception Handling (Module 8)
- **Three-Tier Validation Architecture**: DTO / Structural Validation, Service Business Rules Validation, Database Constraints.
- **Unified Error Contract (`ErrorResponse`)**: Standardized payload with `timestamp`, `status`, `error`, `code`, `message`, `path`, and `fieldErrors`.
- **Machine-Readable Error Codes (`ErrorCode`)**: Deterministic error identifiers across all standard failure modes.
- **Centralized Global Exception Handler**: Single `@RestControllerAdvice` handling web, validation, security, and database exceptions.

### 09. API Response & DTO Layer (Module 9)
- **Strict Entity Isolation**: ZERO `@Entity` or Hibernate proxy objects exposed through REST endpoints.
- **Standardized Generic API Wrappers**: `ApiResponse<T>` and `PageResponse<T>`.
- **Dedicated Pure-Java Mappers**: `UserMapper`, `JobApplicationMapper`, `ApplicationStatusHistoryMapper`, `InterviewMapper`, `InterviewStatusHistoryMapper`.

### 10. Database & Persistence (Module 10)
- **Composite Indexing Strategy**:
  - `job_applications`: `(user_id, created_at DESC)`, `(user_id, status)`, `(company_name)`
  - `application_status_history`: `(application_id, changed_at ASC)`
  - `interviews`: `(application_id, scheduled_at ASC)`, `(status, scheduled_at ASC)`
  - `interview_status_history`: `(interview_id, changed_at ASC)`
- **Lombok Entity Safety**: Prevented recursion and lazy loading exceptions by applying `@ToString.Exclude` and `@EqualsAndHashCode.Exclude` across all relational entity fields.
- **Canonical PostgreSQL DDL Schema**: Documented full production schema in `src/main/resources/schema.sql`.
- **Transaction Boundaries**: Strict `@Transactional` on all mutating workflows and `@Transactional(readOnly = true)` on queries.

### 11. Notification Management (Module 11)
- **Notification Domain**: `Notification` and `NotificationPreference` entities with `NotificationType`, `NotificationStatus` (`UNREAD`, `READ`), and `RelatedResourceType`.
- **User Scoping & IDOR Defense**: All notification queries, read updates, preference updates, and deletions are strictly authenticated and bounded to the user from the JWT security context.
- **Internal Service Boundary**: Decoupled `NotificationService.createNotification(CreateNotificationCommand)` API ready for future event/automation integration.
- **Notification Preferences**: Category-level preference controls with `UNIQUE(user_id)` enforcement.
- **REST Endpoints**: `/api/notifications`, `/api/notifications/unread`, `/api/notifications/unread-count`, `/api/notifications/{id}`, `/api/notifications/preferences`.

### 12. Email & Communication Management (Module 12)
- **Email Domain**: `EmailMessage` entity with `EmailType`, `EmailStatus` (`QUEUED`, `SENDING`, `SENT`, `FAILED`), recipient metadata, rendered body, provider tracking, attempt counters, and failure reasons.
- **Provider Abstraction**: Decoupled `EmailProvider` interface and `SmtpEmailProvider` implementation with environment-aware `hyrrapp.mail.enabled` toggle.
- **Template Engine**: Resource-based HTML templates in `src/main/resources/templates/email/` with automated variable substitution and HTML/XSS escaping.
- **REST Endpoints**: `/api/emails`, `/api/emails/status/{status}`, `/api/emails/{id}`, `/api/emails/{id}/retry`.

### 13. Calendar & External Scheduling Integration (Module 13)
- **Canonical Source of Truth**: Module 05 `Interview` remains the internal source of truth; external calendars are synchronized downstream representations.
- **Calendar Domain**: `CalendarConnection` (`provider`, `status`, `selectedCalendarId`, encrypted tokens) and `ExternalCalendarEvent` (`interview`, `externalCalendarId`, `externalEventId`, `syncStatus`, `failureReason`).
- **Provider Abstraction**: `CalendarProviderService` interface and `CalendarProviderRegistry` with implementations for Google Calendar (`GoogleCalendarProvider`) and Microsoft Outlook / Graph (`MicrosoftCalendarProvider`).
- **OAuth Lifecycle & Token Encryption**: CSRF-protected, short-lived `OAuthState` validation. Access and refresh tokens are encrypted at rest using AES-GCM-256 via `TokenEncryptionService`.
- **RFC 5545 iCalendar (ICS) Export**: `IcsGenerationService` generates RFC 5545 `.ics` content with stable UIDs (`interview-{id}@hyrrapp.com`) and character escaping.
- **REST Endpoints**:
  - `GET /api/calendar/connections` — List user's external calendar connections
  - `DELETE /api/calendar/connections/{id}` — Disconnect calendar provider
  - `GET /api/calendar/connections/{id}/calendars` — List available external calendars
  - `POST /api/calendar/connections/{id}/select-calendar` — Set target calendar for synchronization
  - `GET /api/calendar/{provider}/connect` — Initiate OAuth authorization flow
  - `GET /api/calendar/{provider}/callback` — OAuth authorization callback handler
  - `POST /api/interviews/{id}/calendar/sync` — Synchronize interview to connected calendar
  - `GET /api/interviews/{id}/calendar` — Get interview calendar sync status
  - `GET /api/interviews/{id}/calendar.ics` — Download RFC 5545 `.ics` file

### 14. Event & Automation Engine (Module 14)
- **Architecture**: Decoupled event-driven automation layer using a durable transactional outbox pattern backed by PostgreSQL.
- **Domain Events**: Immutable `DomainEvent` published synchronously within business transactions upon Application creation, Status change, Interview creation, Reschedule, Cancellation, Completion, and No-Show.
- **Transactional Outbox (`outbox_events`)**: Persists events atomically alongside business operations with status transitions (`PENDING` -> `PROCESSING` -> `PROCESSED` / `FAILED`).
- **Rule & Condition Engine (`automation_rules`)**: Evaluates whitelisted typed conditions (`status`, `round`, `interviewType`, `company`, etc.) without arbitrary SpEL or script execution.
- **Action Execution & Failure Isolation (`automation_executions`)**: Dispatches isolated actions (`CREATE_NOTIFICATION`, `SEND_EMAIL`, `SYNC_CALENDAR`) through `AutomationActionRegistry`. Each action is tracked independently with unique constraint `(event_id, rule_id, action_type)` for strict idempotency.
- **Scheduler & Exponential Retry**: `AutomationScheduler` polls for pending outbox events and retryable action executions with exponential backoff and maximum retry bounds.
- **Admin Management APIs (`/api/admin/automations`)**:
  - `GET /api/admin/automations` — List all automation rules
  - `GET /api/admin/automations/{id}` — Get single rule details
  - `POST /api/admin/automations` — Create new automation rule
  - `POST /api/admin/automations/{id}/enable` — Enable rule
  - `POST /api/admin/automations/{id}/disable` — Disable rule
  - `GET /api/admin/automations/executions` — View paginated execution history
  - `POST /api/admin/automations/executions/{id}/retry` — Trigger manual retry for failed execution

### 15. WebSocket & Real-Time Updates (Module 15)
- **Architecture**: In-process STOMP over WebSocket real-time delivery layer listening asynchronously to Module 14 `DomainEvent` emissions.
- **STOMP Endpoint (`/ws`)**: Standard STOMP broker destination configured with application prefix `/app`, user prefix `/user`, and simple broker destinations `/topic`, `/queue`.
- **JWT Handshake Authentication**: `WebSocketAuthInterceptor` enforces JWT Bearer token authentication on STOMP `CONNECT` frames. Unauthenticated, expired, or disabled accounts are rejected immediately.
- **User-Scoped Isolation (`/user/queue/realtime`)**: User events are strictly delivered to the authenticated principal's user-scoped queue. Clients cannot subscribe to other users' destinations or supply recipient `userId` fields.
- **Dedicated Message DTOs**: Payload mapped via `RealtimeEventMapper` to `RealtimeMessage<T>` DTOs containing `messageId (UUID)`, `eventType`, `occurredAt`, `aggregateType`, `aggregateId`, and typed data payload (`ApplicationCreatedData`, `ApplicationStatusData`, `InterviewData`, `AutomationData`). JPA entities are never exposed.
- **Fault Isolation**: WebSocket delivery failures are caught by `RealtimePublisher` and logged safely without affecting database transactions or REST operations.
- **Session Lifecycle**: In-memory `WebSocketSessionRegistry` tracks active session connections per user for single-instance monolith operation.

### 16. User Preferences & Personalization (Module 16)
- **Architecture**: Centralized user-scoped preference and decision engine (`com.hyrrapp.modules.preference`) backed by `user_preferences` PostgreSQL table with 1:1 unique foreign key constraint to `users`.
- **Preference Domains**:
  - **Localization**: IANA Timezone (e.g. `UTC`, `Asia/Kolkata`), Locale (`en-US`), Date format (`YYYY_MM_DD`), Time format (`TWENTY_FOUR_HOUR`), Week start day (`MONDAY`).
  - **Channels**: Notifications, Email, WebSocket Real-Time, Calendar Synchronization, Interview Reminders, Email Digest.
  - **Quiet Hours**: Timezone-aware quiet hours calculation supporting both same-day (`09:00-17:00`) and overnight (`22:00-07:00`) ranges.
- **Centralized Resolution (`PreferenceResolver`)**: Downstream modules (Notifications, Email, Calendar, Automation, WebSocket) consume `PreferenceResolver` decision methods (`isNotificationAllowed`, `isEmailAllowed`, `isRealtimeAllowed`, `isCalendarSyncAllowed`, `isWithinQuietHours`) without duplicating preference evaluation logic.
- **Preference Endpoints (`/api/preferences`)**:
  - `GET /api/preferences` — Get authenticated user's preferences
  - `PUT /api/preferences` — Full update of user preferences
  - `PATCH /api/preferences` — Partial update of user preferences
  - `POST /api/preferences/reset` — Reset user preferences to system defaults
- **Security & IDOR Protection**: User identity is derived strictly from validated JWT Principal; client cannot specify or override `userId`.

### 17. Advanced Analytics & Reporting (Module 17)
- **Architecture**: Read-oriented analytics & reporting domain (`com.hyrrapp.modules.analytics`) performing database-side aggregation over `JobApplication`, `ApplicationStatusHistory`, and `Interview` tables.
- **Key Metrics & Insights**:
  - **Overview (`/api/analytics/overview`)**: Total applications, active count, interview count, offer count, rejection count, response rate, interview rate, offer rate, time to interview/offer.
  - **Funnel & Conversions (`/api/analytics/funnel`, `/api/analytics/conversions`)**: Application status funnel stages & conversion rates.
  - **Trends & Groupings (`/api/analytics/applications/trend`, `/api/analytics/applications/companies`, etc.)**: Preset & custom date-range trends, company rankings, job title breakdowns, location analysis, employment-type conversion rates.
  - **Interview Analytics (`/api/analytics/interviews`)**: Scheduled, completed, cancelled, rescheduled, no-show counts, completion & cancellation rates.
- **Reports & Export (`/api/reports/*`)**:
  - `GET /api/reports/monthly?year=2026&month=8` — Comprehensive monthly analytical report.
  - `GET /api/reports/performance` — Custom date-range filtered report.
  - `GET /api/reports/export` — Streamed CSV export of user application analytical metrics.
- **Database Aggregation & Performance**: All metrics calculated database-side via custom JPQL/native queries in `AnalyticsQueryRepository` (zero `findAll()` memory loading).
- **IDOR Protection & Read-Only**: User identity derived strictly from validated JWT; endpoints are strictly read-only (`@Transactional(readOnly = true)`).

### 19. Redis Infrastructure, Security, Caching & Acceleration (Module 19)
- **Architecture**: Enterprise Spring Data Redis integration powered by Lettuce client with custom Jackson JSON serializers (`GenericJackson2JsonRedisSerializer` + Java 8 JSR-310 dates), `RedisTemplate`, `StringRedisTemplate`, and custom `RedisCacheManager`.
- **PostgreSQL Source-of-Truth**: Redis accelerates temporary data and read performance; PostgreSQL strictly remains the permanent authoritative database.
- **Graceful Failure Degradation**: Custom `CustomCacheErrorHandler` and fallback data structures ensure that if Redis is offline or degraded, the application seamlessly falls back to PostgreSQL and in-memory caches without throwing exceptions or crashing HTTP requests.
- **Key Namespaces & Tenant Isolation**: Standardized key service (`RedisKeyService`) enforcing strict namespace patterns (`hirr:otp:email:*`, `hirr:rate:*`, `hirr:session:*`, `hirr:lock:*`, `hirr:company:{companyId}:*`, `hirr:dashboard:*`).
- **OTP & Token Management**:
  - Redis-backed OTP storage with 5-minute TTL, attempt count tracking (max 5 invalid attempts), 60s resend cooldown, and masked logging.
  - JWT token blacklisting and session revocation backing (`TokenBlacklistService`).
- **Distributed Rate Limiting**: `RateLimitingFilter` enforcing sliding-window rate limits (100 RPM general, 15 RPM auth) returning `429 Too Many Requests`.
- **Distributed Locks (`RedisLockService`)**: Safe concurrent resource locking with auto-expiration for critical operations.
- **Cache Invalidation Matrix (`CacheInvalidationService`)**: Targeted event-driven invalidation across dashboards, jobs, candidates, applications, interviews, and notifications.

---

## Testing & Verification

Execute the complete test suite:

```bash
.\mvnw.cmd clean test
```

Package the application JAR:

```bash
.\mvnw.cmd clean package
```

Test coverage includes **406 automated unit and integration tests** across Modules 1 to 17 with zero failures or regressions.



