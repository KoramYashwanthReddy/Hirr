# MODULE 05: API DOCUMENTATION AND VERSIONING POLICY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. URI Versioning Strategy

All public HUSP endpoints employ **URI Path Versioning**:
- **Format**: `/api/v{major}/search/*`
- **Current Version**: `/api/v1/search`
- **Internal Version**: `/internal/v1/search`

### Versioning Rules:
1. **Additive Non-Breaking Changes**: Adding new optional filter parameters, additional facet buckets, or new response fields does **not** trigger a version increment.
2. **Breaking Changes**: Modifying existing field data types, removing required parameters, or altering response envelope structure requires incrementing to `/api/v2/search`.
3. **Deprecation Window**: Deprecated endpoints must support a minimum 6-month dual-run period, publishing an `X-API-Deprecation: true` response header.

---

## 2. OpenAPI / Swagger Documentation Conventions

HUSP API specifications are maintained via standard OpenAPI 3.0 annotations:
- Every endpoint specifies `@Operation(summary = "...", description = "...")`.
- Parameter annotations document constraints: `@Parameter(description = "0-indexed page number", example = "0")`.
- Standard responses document status codes: `200 OK`, `400 Bad Request`, `401 Unauthorized`, `403 Forbidden`, `500 Server Error`.

