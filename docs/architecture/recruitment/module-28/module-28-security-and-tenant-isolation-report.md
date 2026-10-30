# Module 28: Candidate, Recruiter & Interview Communication Management
## Security & Tenant Isolation Report

### 1. Multi-Tenant Isolation
Multi-tenant security in HirrApp ensures complete cryptographic and logical isolation between distinct corporate accounts. Module 28 enforces tenant barriers through three distinct defense-in-depth mechanisms:

1. **Company Access Policy Enforcement**:
   All recruiter endpoints invoke `companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS")`. If a recruiter from Company A attempts to view or dispatch communications for Company B, an immediate `UnauthorizedException` is thrown before any database read occurs.

2. **Entity-Level Tenant Scoping**:
   All communication records, templates, and delivery attempts carry mandatory `company_id` columns with indexed foreign keys. Repositories enforce compound lookups such as:
   `communicationRepository.findByIdAndCompanyId(communicationId, companyId)`

3. **Role-Based Access Control (RBAC)**:
   Controllers apply Spring Security `@PreAuthorize` guards:
   - Recruiter endpoints require `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, or `SUPER_ADMIN`.
   - Candidate accounts (`ROLE_USER`) are strictly blocked from invoking recruiter dispatch and template management endpoints.

---

### 2. Candidate Portal Access & Authorization
Candidates can only access communication threads where they are the explicit recipient or sender:
```java
if (!comm.getCandidateId().equals(candidate.getId()) && !comm.getRecipientUserId().equals(candidate.getId())) {
    throw new UnauthorizedException("Access denied: communication does not belong to candidate");
}
```
Direct Object Reference (IDOR) attacks targeting communication IDs are completely prevented.

---

### 3. Application Security & Injection Prevention

#### 3.1. XSS and Template Injection Defense
All dynamic variables supplied by recruiters, candidates, or external integrations pass through `HtmlUtils.htmlEscape(rawString)` prior to template interpolation:
- `<script>` is sanitized to `&lt;script&gt;`
- `'` is sanitized to `&#x27;`
- `"` is sanitized to `&quot;`
- `&` is sanitized to `&amp;`

This ensures that email clients, web browsers, and administrative viewing consoles render plain text without executing unauthorized scripts or styling overrides.

#### 3.2. Idempotency & Rate Limiting Protection
Unique idempotency keys safeguard outbound communications against double-click exploits and external webhook repeat storms. Rate limiting filter rules govern recruiter message endpoints.

