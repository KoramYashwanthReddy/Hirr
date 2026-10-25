# Module 52 — API Baseline Audit & Compatibility Inventory

## 1. Executive Summary

This baseline audit evaluates the existing REST API surface, versioning conventions, request/response contracts, and client integration touchpoints across **HirrApp** (`careertrack-backend`).

As HirrApp progresses along its 57-module architectural evolution from a modular monolith toward independently deployable domain services, establishing rigorous API versioning, backward compatibility guardrails, and deprecation governance is critical. This ensures that frontend web portals (Candidate, Recruiter, Hiring Manager, Interviewer, Admin, Super Admin), third-party ATS integrations, webhooks, and asynchronous consumers remain unbroken across deployments and contract changes.

---

## 2. Codebase Inspection & Architecture Findings

### 2.1 Technology Stack & Web Routing
* **Runtime**: Java 21 LTS, Spring Boot 3.x
* **Security & Auth**: Spring Security 6.x filter chain with stateless JWT (`JwtAuthenticationFilter`), role-based authorizations (`ROLE_CANDIDATE`, `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`), tenant context resolution (`TenantContextHolder`).
* **Web MVC Handler Mapping**: Handled via `RequestMappingHandlerMapping`, with controllers annotated using `@RestController` and `@RequestMapping`.
* **Frontend Clients**: Vanilla JavaScript utilizing `fetch()` and shared clients (`/static/js/api/http-client.js`).
* **Serialization & Validation**: Jackson 2 (`ObjectMapper`) configured with fail-on-unknown-properties disabled in typical client DTOs, Bean Validation (`jakarta.validation.constraints.*`), global error handling via `@RestControllerAdvice` (`GlobalExceptionHandler`).

### 2.2 Existing API Routing Paradigms
A comprehensive scan of over 120 REST controllers revealed three distinct routing styles currently coexisting in HirrApp:

1. **Modern Versioned Endpoints (`/api/v1/...`)**:
   - Predominantly introduced in Modules 20–51 (e.g., `/api/v1/jobs/search`, `/api/v1/candidates/search`, `/api/v1/recommendations`, `/api/v1/integrations/developer-portal`, `/api/v1/applications/service`).
   - Feature structured DTO request/response payloads, explicit pagination (`Pageable`), and tenant isolation parameters.

2. **Legacy Unversioned Endpoints (`/api/...`)**:
   - Inherited from initial modular monolith modules (e.g., `/api/jobs`, `/api/users`, `/api/companies`, `/api/subscriptions`).
   - Actively consumed by existing frontend dashboard scripts and vanilla JS templates.

3. **Dual / Multi-Path Mapping Endpoints**:
   - Controllers defining multiple paths simultaneously (e.g., `ProfileController` mapped to `{"/api/profile", "/api/users/me/profile", "/api/v1/profile"}`).
   - While providing interim backward compatibility, this approach lacks formal lifecycle tracking, deprecation signaling, or structured retirement schedules.

---

## 3. Comprehensive Baseline API Inventory

| API Domain | Current Endpoint & Method | Authentication | Authorization / Roles | Consumer(s) | Request Contract | Response Contract | Existing Versioning | Compatibility Risk | Recommended Action |
|---|---|---|---|---|---|---|---|---|---|
| **Jobs** | `GET /api/jobs` | Public / Optional | None / Public | Web Frontend, External Job Seekers | Query params (`keyword`, `location`, `page`) | `Page<JobDto>` / List | Unversioned Legacy | High (legacy frontend bindings) | **Deprecate** with RFC-8594 headers; retain backward-compatible alias to `/api/v1/jobs` |
| **Jobs** | `POST /api/jobs` | Required | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_ADMIN` | Recruiter Dashboard, ATS sync | `JobCreateRequest` JSON | `JobDto` (201 Created) | Unversioned Legacy | High | **Deprecate** with successor link `/api/v1/jobs` |
| **Jobs (v1)** | `GET /api/v1/jobs/search` | Optional | Public / Candidate | Search Portal, Recommendations | `SearchFilterCriteria` | `JobSearchResultDto` | Explicit `v1` URI | Low | **Preserve & Maintain** as standard active v1 contract |
| **Applications** | `POST /api/applications` | Required | `ROLE_CANDIDATE` | Job Application Flow | `ApplicationSubmitRequest`, Multipart Resume | `ApplicationSummaryDto` (201 Created) | Unversioned Legacy | High | **Deprecate** with migration link to `/api/v1/applications` |
| **Applications (v1)** | `POST /api/v1/applications/service/apply` | Required | `ROLE_CANDIDATE` | Unified Application Engine | `ApplicationServiceRequest` | `ApiResponse<ApplicationResponse>` | Explicit `v1` URI | Low | **Preserve & Maintain** |
| **Interviews** | `GET /api/v1/interviews/schedule` | Required | `ROLE_INTERVIEWER`, `ROLE_HIRING_MANAGER` | Calendar Portal, Interview App | `InterviewScheduleQuery` | `List<InterviewSlotDto>` | Explicit `v1` URI | Low | **Preserve & Maintain** |
| **Candidate Profile** | `GET /api/profile` | Required | `ROLE_CANDIDATE`, `ROLE_USER` | Profile Management UI | None (JWT Bearer context) | `UserProfileDto` | Multi-path alias (`/api/v1/profile`) | Medium | **Deprecate** unversioned alias; signal successor `/api/v1/profile` |
| **Subscriptions** | `GET /api/subscriptions/current` | Required | `ROLE_COMPANY_ADMIN`, `ROLE_ADMIN` | Employer Billing UI | None | `SubscriptionPlanDto` | Unversioned Legacy | Medium | **Deprecate** with migration metadata to `/api/v1/subscriptions` |
| **ATS Webhooks** | `POST /api/v1/webhooks/ats/{provider}` | Secret / HMAC | External ATS Provider Webhook | External Systems (Greenhouse, Lever) | Provider Webhook Payload | 200 OK / 202 Accepted | Explicit `v1` URI | Critical | **Preserve** strict backward compatibility; version by webhook endpoint or event envelope |
| **Governance Admin** | `GET /api/v1/admin/api-governance/endpoints` | Required | `ROLE_SUPER_ADMIN` | Admin Console, DevOps Monitoring | Query params (`state`) | `List<ApiEndpointMetadata>` | Explicit `v1` URI | Low | **Implement New** in Module 52 |

---

## 4. Assessment of Existing Versioning Strategies

HirrApp evaluated four potential versioning mechanisms:

1. **URI Versioning (`/api/v1/...`, `/api/v2/...`)** — **Selected Primary Strategy**:
   - **Rationale**: Highly explicit, transparent in HTTP access logs, browser address bars, and proxy routing (Kubernetes Ingress / Envoy). Does not require complex header manipulation or custom media-type parsing in frontend vanilla JS clients.
   - **Suitability**: Perfectly aligns with HirrApp's microservices migration roadmap, enabling gateway-level path routing to different service versions during canary or blue/green deployments.

2. **Custom Header Versioning (`X-API-Version: 2.0`)**:
   - **Assessment**: Obscures versioning from standard web browser hyperlinks and intermediate caches. Harder for static web consumers and third-party webhooks to inspect. Rejected as primary; allowed as optional client override.

3. **Content Negotiation / Media Type (`Accept: application/vnd.hyrrapp.v2+json`)**:
   - **Assessment**: Excessively complex for Vanilla JavaScript fetch implementations and external webhook dispatchers. Impairs API discoverability and OpenAPI UI testing. Rejected.

4. **Gateway-Based Query / Subdomain Routing**:
   - **Assessment**: Unnecessary DNS and SSL overhead for the current modular monolith evolution phase.

---

## 5. Compatibility Risks & Mitigation Strategy

1. **Hardcoded Frontend URLs**:
   - *Risk*: Legacy Vanilla JS scripts (`dashboard.js`, `jobs.js`) make direct `fetch('/api/jobs')` calls.
   - *Mitigation*: Implemented an automatic HTTP Interceptor (`ApiDeprecationInterceptor`) that dynamically injects RFC-8594 standard headers (`Deprecation: true`, `Sunset`, `Link`) on deprecated routes without breaking callers. Legacy routes will continue serving identical payloads until formally retired.
2. **Third-Party Integrations**:
   - *Risk*: External ATS systems calling unversioned or legacy webhook endpoints.
   - *Mitigation*: Zero breaking changes to active payloads. Advance sunset announcements published through API governance portal and developer documentation.
3. **Authentication & Security Context Leakage**:
   - *Risk*: New versioned controllers inadvertently bypassing Spring Security filters or tenant isolation.
   - *Mitigation*: Security policies remain centralized in `SecurityConfig.java` matching `/api/**` with standard `SecurityFilterChain`, ensuring all API versions inherit identical authentication, tenant isolation, and RBAC rules.
