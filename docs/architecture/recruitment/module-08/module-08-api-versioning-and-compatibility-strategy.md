# HirrApp Module 08 — API Versioning & Compatibility Strategy

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-api-versioning-and-compatibility-strategy.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Versioning Architecture & Strategy Selection

HirrApp adopts **URI Path Versioning** as its primary API versioning mechanism:
- Canonical Base URI: `/api/v1/recruitment/...`, `/api/v1/applications/...`, `/api/v1/interviews/...`, `/api/v1/offers/...`.
- Rationale: URI path versioning provides unambiguous caching boundaries, simple routing across API gateways and Spring Boot `@RequestMapping` annotations, seamless static HTML/JS integration, and explicit observability in access logs.

---

## 2. Backward Compatibility Definition & Rules

To ensure zero downtime and prevent breaking frontend clients or automated webhook consumers during rolling deployments, all API changes are classified into breaking vs. non-breaking:

### 2.1 Non-Breaking Changes (Permitted in Minor/Patch Releases)
The following changes are backwards-compatible and do NOT require a URI version bump:
1. **Adding New Endpoints:** Creating new routes (e.g. `POST /api/v1/interviews/{id}/reschedule`).
2. **Adding Optional Request Parameters or Body Fields:** New fields with default fallback behavior.
3. **Adding New Fields to Response Payloads:** Frontend clients must be lenient parsers and ignore unknown fields.
4. **Relaxing Validation Constraints:** E.g., increasing max character limit from 1000 to 2000.
5. **Adding New Error Codes:** Adding more specific error codes while retaining standard HTTP status codes.

### 2.2 Breaking Changes (Mandate a Major Version Bump, e.g. `/api/v2/`)
The following changes break existing clients and are strictly forbidden within `v1`:
1. **Removing or Renaming Fields:** Renaming `applicationId` to `appId`.
2. **Changing Field Types or Structures:** Changing `salary` from a string representation to an integer object.
3. **Changing HTTP Method or Status Codes:** Changing a successful `POST` response from `201 Created` to `200 OK`.
4. **Tightening Validation Rules:** Making a previously optional field required.
5. **Removing Existing Endpoints or Routes.**
6. **Removing or Renaming Enum Values:** Deleting an `ApplicationStatus` value without a deprecation window.

---

## 3. Dual-Run Coexistence & Legacy Route Migration

Currently, the HirrApp codebase contains unversioned routes (such as `/api/applications` in `JobApplicationController.java`). A multi-phase migration ensures seamless cutover without service disruption:

```
[Phase 1: Dual-Run Alias] -> [Phase 2: Deprecation Headers] -> [Phase 3: Frontend Cutover] -> [Phase 4: Sunset]
```

### 3.1 Controller-Level Dual-Routing Pattern
During Phase 1 and Phase 2, backend controllers support both the legacy unversioned route and the canonical `v1` route using Spring `@RequestMapping` array mappings:

```java
@RestController
@RequestMapping({"/api/v1/applications", "/api/applications"})
public class JobApplicationController {
    // Both /api/v1/applications and /api/applications route to identical business logic
}
```

### 3.2 Gateway Header Injection & Deprecation Tracking
When a request hits an unversioned URI, the Spring Security / WebFilter pipeline intercepts the call, emits a deprecation telemetry metric (`recruitment.api.legacy_traffic`), and injects standard RFC 8594 deprecation headers into the HTTP response:

```http
HTTP/1.1 200 OK
Content-Type: application/json
Deprecation: @1761820800
Sunset: Wed, 30 Jun 2027 00:00:00 GMT
Link: <https://api.hyrrapp.com/v1/docs/migration>; rel="deprecation"
```

---

## 4. Deprecation & Sunset Timeline Policy

HirrApp enforces a strict **6-Month Minimum Deprecation Window** for any public or internal API scheduled for retirement:

1. **Announcement & Telemetry (Month 0):** Mark endpoint as `@Deprecated` in Java source and OpenAPI spec; inject `Deprecation` and `Sunset` headers. Monitor legacy traffic rate.
2. **Frontend Audit & Migration (Months 1–3):** Migrate all static frontend JavaScript files (`api.js`, `pipeline.api.js`) to target `/api/v1/...` routes. Confirm legacy frontend traffic drops to 0%.
3. **Customer & Third-Party Notice (Months 4–5):** If external partner webhooks or enterprise clients use legacy paths, send automated email alerts based on API key usage logs.
4. **Brownout Testing (Month 5.5):** Inject synthetic 2-minute latency or periodic 429 status on legacy endpoints during off-peak hours to identify lingering undocumented dependencies.
5. **Permanent Sunset (Month 6):** Delete the legacy route mapping. Requests return `410 Gone` with redirection details.

---

## 5. Enum Evolution Strategy (Forward-Tolerant Deserialization)

A frequent source of breaking changes in Java/Spring Boot microservices is adding new enum values (e.g. adding a new `InterviewStatus` or `ApplicationStatus`) that crash older frontend or microservice clients using strict Jackson deserializers.

### 5.1 Safe Deserialization Policy
All recruitment enums must include an `@JsonEnumDefaultValue` or custom `@JsonCreator` fallback:

```java
public enum ApplicationStatus {
    SUBMITTED,
    SCREENING,
    INTERVIEWING,
    OFFER_PENDING,
    OFFER_ACCEPTED,
    REJECTED,
    WITHDRAWN,
    ARCHIVED,

    @JsonEnumDefaultValue
    UNKNOWN;
}
```

### 5.2 Jackson Configuration
The global `ObjectMapper` configuration enables `READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE`:
```java
mapper.enable(DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE);
```
This guarantees that if a new status (e.g. `BACKGROUND_CHECK_IN_PROGRESS`) is introduced in the backend, clients with an older schema version will safely deserialize it as `UNKNOWN` rather than throwing an unhandled `HttpMessageNotReadableException` (HTTP 400).

---

**Next Artifact:** `module-08-recruitment-event-schema-catalog.md`

