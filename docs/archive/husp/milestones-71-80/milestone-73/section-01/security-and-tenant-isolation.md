# Security Architecture & Tenant Isolation

## 1. Authentication & Identity Scoping

- Every endpoint under `/api/v1/search/history` and `/api/v1/search/templates` requires valid JWT authentication.
- The `UserPrincipal` injected via `@AuthenticationPrincipal` defines the caller's identity (`userId`), active roles, and enterprise company tenant (`companyId`).

---

## 2. Multi-Tenant Authorization Model

- **History Isolation**:
  - `userId` is strictly checked on every single-item fetch, re-execution, and delete operation.
  - Queries against history repository (`searchUserHistory`, `deleteByUserId`) unconditionally enforce `WHERE h.userId = :userId`.
  - Non-owners receive an immediate `AccessDeniedException` (HTTP 403 Forbidden).

- **Template Isolation**:
  - Templates belong to the authoring user (`user_id`) and company (`company_id`).
  - Update, delete, and duplicate operations verify `template.getUserId().equals(principal.getId())`.
  - System or admin roles may inspect shared templates within the same `company_id`.

---

## 3. Data Sanitization & Protection

- Query strings and filter criteria are sanitized against injection attacks.
- Criteria payloads are parsed into typed DTOs (`SavedSearchCriteriaDto`) rather than raw OpenSearch DSL strings.
- Passwords, tokens, or PII from other users are strictly prohibited from entering history or template state.

