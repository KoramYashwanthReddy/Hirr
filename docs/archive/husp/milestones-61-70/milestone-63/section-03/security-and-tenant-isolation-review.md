# HirrApp Unified Search Platform (HUSP) — Module 63
## Security Architecture, Multi-Tenant Isolation, and RBAC Review

### 1. Executive Summary
Security verification for Module 63 confirms that the Advanced Query Builder and Saved Query subsystems enforce multi-tenant isolation, prevent unauthorized access to sensitive candidate fields, and eliminate query injection vectors.

### 2. Multi-Tenant Boundary Enforcement
1. **Tenant ID Scoping in Database**:
   All database queries in `SavedSearchQueryRepository` explicitly include `tenant_id`:
   ```sql
   SELECT q FROM SavedSearchQuery q
   WHERE q.tenantId = :tenantId
     AND (q.ownerId = :ownerId OR q.visibility = 'SHARED_ORGANIZATION')
   ```
2. **Cross-Tenant Attack Prevention**:
   If an authenticated attacker from `tenant-456` guesses or obtains the UUID of a saved query created by `tenant-123`, the API method `findByIdAndTenantId(id, "tenant-456")` returns `Optional.empty()`, producing an immediate `EntityNotFoundException` (HTTP 404). Cross-tenant queries are blocked unconditionally.

### 3. Role-Based Field Authorization (RBAC)
- Candidate compensation (`salaryExpectation`), notice period (`noticePeriod`), and internal pipeline stages (`candidateStatus`) are marked with `requiresRecruiterOrAdmin = true`.
- When non-recruiter roles (e.g. candidates or job seekers) invoke the query builder:
  1. The field discovery API (`/fields`) filters out privileged fields.
  2. The query compiler and validation engine (`validate`) checks every referenced field against the caller's active role.
  3. Attempting to bypass the UI by submitting a raw JSON payload with restricted fields throws `QueryBuilderValidationException("Access denied: field 'salaryExpectation' requires recruiter or admin privileges.")`.

### 4. Injection & ReDoS Protection
1. **No Raw String Concatenation into SQL or OpenSearch**:
   - Condition values are strongly typed and sanitized.
   - Values compiled into Module 61 Boolean tokens are safely double-quoted (e.g., `skills:"Java Developer"`).
   - Module 61's `BooleanQueryParser` parses tokens using a strict lexical tokenizer, rejecting unclosed quotes, invalid escape sequences, or unexpected punctuation.
2. **Resource Exhaustion Guardrails**:
   - Max Nesting Depth: 5.
   - Max Condition Count: 32.
   - These limits prevent ReDoS, recursive memory exhaustion, or pathological OpenSearch boolean clause explosions.

### 5. Execution-Time Revalidation
Saved queries shared across an organization revalidate permissions dynamically at the moment of execution. If an authorized recruiter creates a shared query containing privileged candidate fields, an unprivileged user attempting to execute that shared query is blocked at step 1 before any search request is issued.

