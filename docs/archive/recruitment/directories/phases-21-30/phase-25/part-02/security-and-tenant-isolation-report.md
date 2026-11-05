# Module 25: Security & Tenant Isolation Report

## 1. Multi-Tenant Authorization & Isolation Architecture

HirrApp serves multi-tenant enterprise employers with absolute confidentiality requirements between competitors. Module 25 applies defense-in-depth isolation across all layers:

### 1.1 Tenant Resolution & Context Verification
1. `JobOfferController` derives tenant tenancy from the authenticated `UserPrincipal` via `resolveUserCompanyId()`.
2. Cross-company access is blocked at the gateway, service, and data layers:
   ```java
   if (!userMemberships.contains(companyId)) {
       throw new UnauthorizedException("Access denied: you do not have membership in company " + companyId);
   }
   ```
3. Candidates (`Role.USER`) attempting to query recruiter offer endpoints receive immediate `401 Unauthorized`.

---

## 2. Separation of Duties (Anti-Self-Approval) Enforcement

To mitigate fraud, embezzlement, or unauthorized compensation commitments, HirrApp enforces structural separation of duties:
- The user who drafted or submitted an offer is stored in `JobOffer.createdByUserId`.
- An approval attempt by `createdByUserId` is blocked with `400 Bad Request`.
- Only a secondary company administrator or company owner may authorize the offer.

---

## 3. Input Validation & Injection Hardening

1. **Compensation Boundaries**:
   - `baseSalary`: Must be `@Positive`.
   - `variableCompensation`, `signOnBonus`: Must be non-negative.
   - `currency`: Validated 3-letter currency code.
2. **Text Field Sanitization**:
   - Special conditions, benefits summaries, and approval notes are stripped of control characters before storage and PDF embedding.
3. **PDF Stream Escaping**:
   - Text written to PDF content streams is escaped for `(`, `)`, and `\` to prevent PDF syntax breakage.
4. **Download Headers**:
   - `X-Content-Type-Options: nosniff`
   - Content-Disposition sanitized to valid alpha-numeric filenames.

