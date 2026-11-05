# Hirr Unified Search Platform (HUSP) — Module 01: Security & Role Matrix

## 1. Security Audit Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_SECURITY_AND_ROLE_MATRIX.md`

---

## 2. Canonical Role Inventory

The authoritative user roles are defined in enum `com.hyrrapp.modules.auth.entity.Role`:

| Role Name | Authority String | Primary Functional Scope |
|---|---|---|
| `USER` | `ROLE_USER` | General user and candidate; job applicant; profile owner |
| `ADMIN` | `ROLE_ADMIN` | Platform administrator; moderation; operational oversight |
| `SUPER_ADMIN` | `ROLE_SUPER_ADMIN` | Root system administrator; full security & operational access |
| `MODERATOR` | `ROLE_MODERATOR` | Content moderation, employer verification review |
| `COMPANY_OWNER` | `ROLE_COMPANY_OWNER` | Legal and billing owner of an employer organization |
| `COMPANY_ADMIN` | `ROLE_COMPANY_ADMIN` | Organization administrator; team and role manager |
| `RECRUITER` | `ROLE_RECRUITER` | Requisition manager; talent sourcing; candidate pipeline search |
| `HIRING_MANAGER` | `ROLE_HIRING_MANAGER` | Requisition reviewer; interview evaluation; candidate review |
| `INTERVIEWER` | `ROLE_INTERVIEWER` | Assigned interviewer; scorecard and candidate notes author |

*Special System Authority*:
- `ROLE_INTERNAL_SERVICE`: Issued to trusted internal microservices presenting `HYRRAPP_INTERNAL_SERVICE_KEY`, validated by `InternalServiceSecurityFilter`.

---

## 3. Authentication & Token Architecture

The security architecture is configured in `com.hyrrapp.config.SecurityConfig`:

* **Stateless Session Management**: `SessionCreationPolicy.STATELESS`.
* **JWT Implementation**: `io.jsonwebtoken:jjwt-api:0.12.6`.
* **Token Structure**: Contains subject (`userId`), username (`email`), role (`role`), and tenant metadata (`companyId` if applicable).
* **Token Expiration**:
  - Access Token: 24 hours (`JWT_EXPIRATION_MS: 86400000`).
  - Refresh Token: 7 days (`JWT_REFRESH_EXPIRATION_MS: 604800000`).
* **Security Filter Order**:
  1. `SafeHttpLoggingFilter`: Redacts Authorization headers, passwords, and tokens from request logs.
  2. `CorrelationFilter`: Ensures W3C `X-Correlation-ID` and `traceparent` headers are bound to MDC.
  3. `GatewayHeaderSanitizationFilter`: Strips untrusted client headers attempting to spoof tenant/internal identity.
  4. `RateLimitingFilter`: In-memory/Redis token bucket rate limiter.
  5. `InternalServiceSecurityFilter`: Validates internal service keys.
  6. `ApiKeyAuthenticationFilter`: Validates third-party integration API keys.
  7. `JwtAuthenticationFilter`: Parses and validates Bearer JWT tokens, setting `SecurityContextHolder`.
  8. `TenantContextFilter`: Extracts and validates tenant context (`X-Tenant-ID` or JWT claim).

---

## 4. Search Access Control & Authorization Matrix

The table below defines the strict access-control boundaries enforced across search domains:

| Search Domain | Endpoint Pattern | Permitted Roles | Unauthenticated Access | Tenant Scoping Rules |
|---|---|---|---|---|
| **Public Jobs Discovery** | `/api/v1/jobs/search`, `/api/v1/jobs` | `ALL` (PermitAll) | Allowed | Only returns jobs where `status = 'ACTIVE'` and not expired. |
| **Public Company Discovery**| `/api/v1/search?category=COMPANIES` | `ALL` (PermitAll) | Allowed | Only returns companies where `status = 'ACTIVE'` and `verification_status = 'VERIFIED'`. |
| **Public Autocomplete** | `/api/v1/search/suggestions` | `ALL` (PermitAll) | Allowed | Public job titles, verified companies, and standardized skill tags only. |
| **User Search History** | `/api/v1/search/recent` | `authenticated()` | Denied (401) | Strictly scoped to `current_user.id`. Users can never view or clear another user's history. |
| **Candidate Talent Search** | `/api/v1/search/candidates`, `/api/v1/search?type=CANDIDATE` | `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` | **Denied (401/403)** | Candidates **cannot** search other candidates. Returns only candidates with `is_searchable = true`. |
| **Application Pipeline Search**| `/api/applications/search` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER` | **Denied (401/403)** | Strictly scoped to the authenticated user's `company_id`. Cross-tenant search strictly rejected. |
| **Interview Search** | `/api/interviews/search` | `ROLE_INTERVIEWER`, `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN` | **Denied (401/403)** | Interviewers only see interviews they are assigned to; recruiters see company-wide interviews. |
| **Global Admin Search** | `/api/search/global`, `/api/search/admin` | `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` | **Denied (401/403)** | Administrative system navigation, platform users, and audit trail records. |
| **Internal Search Indexing**| `/internal/v1/search/**` | `ROLE_INTERNAL_SERVICE` | **Denied (401/403)** | Microservice-to-microservice reindexing and event ingestion only. Blocked at Gateway ingress. |

---

## 5. Candidate Privacy & Data Protection Safeguards

Talent and profile search introduces significant privacy and compliance requirements. HUSP enforces strict projection-level data protection:

### 5.1 Strictly Protected Personal Data (PII)
The following candidate fields **MUST NEVER be stored, indexed, or returned** in candidate search projections:
* Plaintext email address
* Personal phone number
* Residential street address / postal code
* Raw resume file path or document URL
* Salary expectations or current compensation
* Password hashes and 2FA secrets
* Private recruiter interview evaluations and stage notes

### 5.2 Permitted Talent Search Projection Fields
Recruiter talent discovery is strictly restricted to professional discovery metadata:
* Candidate public name (`full_name`)
* Professional headline (e.g. "Senior Backend Java Engineer")
* General location (City, State/Country - e.g. "Bengaluru, India" or "Remote")
* Validated skill badges (e.g. `["Java", "Spring Boot", "Kafka", "PostgreSQL"]`)
* Total years of experience (integer)
* Current company and current title
* Avatar image URL (public)
* Public profile identifier for viewing the full authorized profile

### 5.3 Candidate Privacy Flags Invariants
1. `is_searchable = false`: Excludes candidate from talent search queries and autocomplete suggestions immediately.
2. `is_public_profile = false`: Hides candidate profile details from public discovery.
3. Candidate Account Suspension / Deletion: Triggers immediate deletion event (`ProfileDeletedEvent`), purging the candidate from OpenSearch within <= 2.0 seconds.

---

## 6. Multi-Tenant Isolation Controls

Multi-tenant data isolation is enforced across three defensive layers:

```
[ Inbound Request ]
        |
        v
[ Layer 1: Gateway Header Sanitization ] -> Strips client-supplied 'X-Tenant-ID' and internal headers
        |
        v
[ Layer 2: JWT Tenant Claims Validation ] -> Extracts verified companyId from cryptographically signed token
        |
        v
[ Layer 3: Query Filter Invariant ]      -> Search queries automatically append:
                                            AND company_id = :authCompanyId
```

* **Zero Cross-Tenant Leakage**:
  - Application search queries (`/api/applications/search`) inject `company_id = tenantContext.getTenantId()`. A recruiter from Company A can never view or retrieve applicants for Company B.
  - Job management queries enforce company ownership on all draft, closed, or internal requisitions.

---

## 7. Subscription Entitlement Enforcement Relevant to Search

Search capabilities are integrated with HirrApp's subscription and billing model (`modules.billing`, `MODULE_56` - `MODULE_60`):

1. **Talent Sourcing Quotas**:
   - Free employer tiers: Limited to 10 candidate searches / day.
   - Professional / Enterprise tiers: Unlimited candidate searches with advanced boolean filtering.
2. **Advanced Facet Access**:
   - Advanced filters (e.g., candidate current company, tenure radius, and candidate response rate) are gated behind active enterprise subscription plans.
3. **Enforcement Location**:
   - Evaluated at the service layer via `RecruitmentEntitlementEvaluationService` before query execution.

---

## 8. Security Gaps & Pre-Requisites for Future Modules

1. **Monolith Direct Entity Leak Risk**:
   - `CandidateSearchServiceImpl` queries `UserProfile` directly. A bug in DTO mapping could accidentally expose candidate phone numbers or emails in universal search responses.
   - *Remediation*: The search platform must use dedicated, isolated projection models (`CandidateSearchProjection`) that do not even contain sensitive PII fields in their schema.
2. **No Rate Limiting on Talent Search**:
   - While global rate limiting exists (100 RPM), there is no specialized rate limit on candidate search. A malicious recruiter could scrape talent profiles.
   - *Remediation*: Implement a strict rate-limiting tier (e.g. 20 talent queries/minute) on candidate search in Module 35.
3. **Gateway Ingress Exposure Check**:
   - Ensure `/internal/v1/search/**` endpoints are completely blocked from public edge routing in `hyrrapp-gateway`.

