# MODULE 05: IMPLEMENTATION DECISIONS AND TRADE-OFFS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Architectural Decisions Recorded

### ADR-05-01: Shared Response Envelope (`ApiResponse<T>`)
- **Decision**: Reuse `com.hyrrapp.common.api.ApiResponse` rather than creating a search-specific envelope.
- **Rationale**: HirrApp frontend `api-client.js` and `http-client.js` expect uniform `{success, code, message, data, timestamp}` payloads across all microservices.

### ADR-05-02: Centralized Search Exception Handler
- **Decision**: Implemented `com.hyrrapp.search.config.SearchExceptionHandler` (`@RestControllerAdvice`).
- **Rationale**: `hyrrapp-search-service` previously lacked a dedicated exception handler, which risked leaking Java stack traces or Spring default error payloads.
- **Verification**: Tested with 7 unit tests covering 400, 403, 404, 405, and 500 error sanitization.

### ADR-05-03: Offset Pagination vs Cursor Pagination
- **Decision**: Adopt 0-indexed offset pagination with maximum page depth of 500 pages (`page * size <= 10,000`).
- **Rationale**: Standard web search and faceted recruitment filters require random page navigation and page numbering. Deep cursor pagination will be introduced in Module 28 for bulk export.

### ADR-05-04: Server-Side Tenant Context Derivation
- **Decision**: Candidate and company search filters strictly derive tenant scope from authenticated `SearchPrincipal.getCompanyId()`.
- **Rationale**: Prevents horizontal privilege escalation (IDOR vulnerabilities) where an attacker supplies a foreign `companyId` in URL parameters.

