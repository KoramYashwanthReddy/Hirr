# HIRRAPP PROFILES MODULE 18 — EXISTING VERIFICATION, BUSINESS IDENTITY GOVERNANCE AND OWNERSHIP CONTROLS AUDIT REPORT

## 1. Executive Summary

This audit report evaluates the existing company verification, business identity governance, and ownership-transfer infrastructure across the **HirrApp** recruitment platform. Built with Java 21, Spring Boot, PostgreSQL, and modular vanilla JavaScript, the platform already contains sophisticated foundations across Modules 01–17.

However, an in-depth codebase audit reveals critical security discrepancies, legacy default values that fabricate verified trust badges, missing ownership-transfer lifecycles (such as cancellation and rejection), and subtle alignment gaps between canonical backend statuses (`APPROVED` / `VERIFIED`) and frontend UI consumers.

---

## 2. Existing Components and Locations

### Backend Entities (`src/main/java/com/hyrrapp/modules/company/entity/` & `superadmin/entity/`)
- `superadmin.entity.Company.java`: The central business organization entity (`companies` table). Tracks company name, legalRegisteredName, domain, website, taxIdEin, businessRegistrationNo, `verification`, `verificationStatus`, and risk metrics.
- `company.entity.CompanyVerification.java`: Dedicated verification entity (`company_verifications` table) containing status, riskLevel, riskScore, emailVerified, domainMatched, websiteVerified, reviewedBy, reviewedAt, rejectionReason, and additionalInfoRequested.
- `company.entity.CompanyVerificationCase.java`: Extended workflow case model (`company_verification_cases` table) tracking multi-stage workflows, reviewer assignments, SLAs, and case status (`VerificationCaseStatus`).
- `company.entity.VerificationDocument.java`: Document evidence entity (`verification_documents` table) holding byte data or storage references, checksums, mime types, document types, version numbers, and review notes.
- `company.entity.CompanyDocument.java`: General organizational documents (`company_documents` table).
- `company.entity.CompanyOwnershipTransfer.java`: Entity managing organizational transfer requests (`company_ownership_transfers` table) tracking current owner, proposed owner, secure cryptographic token, expiration timestamp, and `OwnershipTransferStatus` (`PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`, `EXPIRED`).
- `company.entity.VerificationEvent.java`: Immutable verification status change audit log (`verification_events` table).
- `company.entity.CompanyActivityLog.java`: Team and organizational activity logs.

### Backend Services & Security Evaluators
- `company.service.CompanyApprovalService.java`: Super Admin and Admin verification review actions (`APPROVE`, `REJECT`, `REQUEST_INFO`, `SUSPEND`, `REACTIVATE`).
- `company.service.CompanyVerificationEngine.java`: Strict state-machine transition validator between `VerificationStatus` states.
- `company.service.CompanyVerificationStatusSynchronizationService.java`: Synchronizes status between `CompanyVerificationCase`, `CompanyVerification`, and `Company`.
- `company.service.CompanyOwnershipTransferService.java`: Coordinates ownership transfer initiation and acceptance.
- `company.service.VerificationDocumentService.java`: Validates file mime-types, file sizes, magic byte signatures, stores files, and checks company-scoped access.
- `company.security.CompanySecurityEvaluator.java`: Central Spring bean (`@Service("companySecurity")`) enforcing tenant boundaries and company-scoped roles.
- `company.security.VerificationSecurityService.java`: Fine-grained permission evaluator for verification cases and evidence.

### Backend Controllers
- `company.controller.CompanyVerificationController.java`: Endpoints under `/api/v1/company-verification` for applicant company representatives (workflows, stage submissions, documents, resubmissions).
- `company.controller.AdminVerificationCenterController.java`: Endpoints under `/api/admin/verifications` for administrative reviewers (search queue, case details, stage approvals, change requests, rejections, notes).
- `company.controller.CompanyManagementController.java`: Endpoints under `/api/v1/companies` for company profile, team management, documents, and ownership transfers (`POST /{companyId}/ownership-transfer`, `POST /ownership-transfer/accept`).
- `company.controller.CompanyViewController.java`: Public endpoints under `/api/companies/public` exposing company profiles and job postings.

### Frontend Role Interfaces (`src/main/resources/static/app/`)
- `company-owner/verification/`: 4-file modular suite (`verification.html`, `verification.css`, `verification.js`, `verification.api.js`).
- `superadmin/verification/`: Super Admin verification console and review queue scripts.
- `user/view-company/`: Public candidate-facing company profile view (`view-company.html`, `view-company.js`, `view-company.css`).
- `company-admin/profile/`: Company Admin profile view and settings.

---

## 3. Existing Database Models & State Machine

### Verification States:
- `VerificationStatus`: `DRAFT`, `SUBMITTED`, `EMAIL_PENDING`, `VERIFICATION_PENDING`, `UNDER_REVIEW`, `ADDITIONAL_INFO_REQUIRED`, `APPROVED`, `REJECTED`, `SUSPENDED`.
- `VerificationCaseStatus`: `DRAFT`, `SUBMITTED`, `UNDER_REVIEW`, `CHANGES_REQUESTED`, `APPROVED`, `REJECTED`, `SUSPENDED`.

### Ownership Transfer States:
- `OwnershipTransferStatus`: `PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`, `EXPIRED`.

---

## 4. Key Security & Architectural Gaps Identified

1. **Fabricated Default Verification Status**:
   - In `Company.java` line 55, `@Builder.Default private String verification = "VERIFIED";` defaulted newly instantiated companies to `"VERIFIED"`, even while `verificationStatus` was `"DRAFT"`.
   - In `CandidateSearchServiceImpl.java` line 304 and `GlobalSearchServiceImpl.java` line 294, fallback code evaluated `c.getVerification() != null ? c.getVerification() : "VERIFIED"`. Unverified companies without an explicit status were erroneously presented as verified.
   - In `CompanyRecommendationServiceImpl.java` line 275, a filter allowed `c.getVerification() == null` to qualify for verified recommendations.
2. **Public Company View Status Mismatch**:
   - In `view-company.js` line 223:
     ```javascript
     verifiedIcon.style.display = (co.verificationStatus === 'VERIFIED') ? 'inline-block' : 'none';
     ```
     When a company is approved, `CompanyVerificationStatusSynchronizationService` sets `company.verificationStatus = "APPROVED"` and `company.verification = "VERIFIED"`. Because `view-company.js` checked strictly for `=== 'VERIFIED'` on `verificationStatus`, legitimate approved companies did not show their badge, while fallback logic elsewhere permitted unverified companies to display badges.
3. **Missing Ownership Transfer Actions**:
   - While `CompanyOwnershipTransferService` implemented `initiateTransfer` and `acceptTransfer`, it lacked:
     - Explicit `cancelTransfer(companyId, user)`: Allowing the current owner to abort an outstanding pending transfer before acceptance.
     - Explicit `rejectTransfer(token, user)`: Allowing the designated recipient to decline the ownership transfer.
     - `getActiveTransfer(companyId, user)`: Allowing the company console to display the currently pending transfer state to the owner.
     - `getTransferDetails(token)`: Enabling the recipient to view company name and transfer details securely before deciding to accept or reject.
4. **Business Identity Governance & Profile Protection**:
   - When a company is in `APPROVED` / `VERIFIED` state, altering sensitive legal identity fields (such as `legalRegisteredName`, `businessRegistrationNo`, `taxIdEin`) via generic profile updates must be strictly governed to prevent verified identity spoofing.
5. **Separation of Duties in Review**:
   - A company owner or member who also possesses administrative credentials (`ADMIN`) must not approve their own company's verification case.

---

## 5. Duplicate Implementations to Avoid

- **Do NOT create a second verification entity**: `CompanyVerification` and `CompanyVerificationCase` are already well-structured. We must reuse and unify them.
- **Do NOT create a second ownership-transfer model**: `CompanyOwnershipTransfer` and `CompanyOwnershipTransferService` must be extended with missing lifecycle methods rather than creating alternate tables or controllers.
- **Do NOT bypass `CompanySecurityEvaluator`**: All authorization must pass through `@Service("companySecurity")` and `@Service("verificationSecurity")`.

---

## 6. Implementation Plan for Module 18

1. **Remediate False Verification Defaults**:
   - Change `Company.java` default to `verification = "UNVERIFIED"`.
   - Eliminate fallbacks in `CandidateSearchServiceImpl`, `GlobalSearchServiceImpl`, and `CompanyRecommendationServiceImpl` that treated `null` as `"VERIFIED"`.
2. **Reconcile Public and Internal Verification Badges**:
   - Align `CompanyProfileResponse` and `view-company.js` so that a verified badge is displayed if and only if persisted status is `APPROVED` or `VERIFIED`.
3. **Complete Ownership Transfer Lifecycle in `CompanyOwnershipTransferService`**:
   - Implement `cancelTransfer`, `rejectTransfer`, `getActiveTransfer`, and `getTransferDetails`.
   - Expose corresponding REST endpoints in `CompanyManagementController`.
4. **Business Identity Governance Guard**:
   - Enforce that updates to legal business identity fields on already-verified companies trigger governance logging or require re-verification if altered.
5. **Automated Security & Unit Test Suite**:
   - Implement comprehensive tests covering verification state transitions, ownership transfer initiation, acceptance, cancellation, rejection, separation of duties, and public badge verification integrity.
