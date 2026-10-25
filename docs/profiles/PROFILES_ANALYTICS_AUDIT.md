# HIRRAPP PROFILES PLATFORM — MODULE 29 ANALYTICS AUDIT

**Document:** Profiles Platform Advanced Analytics, Insights & Profile Health Audit  
**Scope:** Existing Telemetry, Analytics Endpoints, Gaps & Architecture Plan  
**Date:** October 20, 2026  
**Status:** AUDITED & APPROVED  

---

## 1. Executive Summary

Module 29 establishes the advanced analytics, insights, and health monitoring infrastructure for the HirrApp Profiles platform. This audit examines existing reporting, analytics, metrics, and dashboard endpoints across the codebase to ensure zero duplication of existing logic while delivering high-value, privacy-preserving insights to Candidates, Recruiters, Company Owners/Admins, and Platform Administrators.

---

## 2. Existing Analytics & Dashboard Infrastructure

The repository currently contains several distinct analytics and dashboard services, each serving a targeted operational domain:

1. **Candidate Profile Completion (`ProfileCompletionService` / `ProfileController`):**
   - Location: `com.hyrrapp.modules.user.service.impl.ProfileCompletionServiceImpl`
   - Endpoint: `GET /api/v1/profile/completion`
   - Capability: Deterministic scoring of profile completeness (Basic, Experience, Education, Skills, Career Goals, Documents). Computes missing sections, action URLs, and completion percentages.
   - *Audit Assessment:* Highly accurate current-state calculation. Lacks aggregated section-level health breakdown, discoverability readiness indicator, and private improvement velocity metrics.

2. **Candidate Discovery Engine (`CandidateDiscoveryService` / `CandidateDiscoveryController`):**
   - Location: `com.hyrrapp.modules.recommendation.service.impl.CandidateDiscoveryServiceImpl`
   - Endpoints: `GET /api/v1/recommendations/candidates`, `GET /api/v1/discovery/search`
   - Capability: Candidate filtering and ranking by skills, experience, location, and match score. Enforces candidate privacy and recruiter discovery consent.
   - *Audit Assessment:* Strong search and matching engine. Currently returns individual candidate recommendation pages, but lacks aggregate talent pool insights (skill distributions, experience range histograms, location concentrations) needed by recruiters for workforce planning.

3. **Company Profile & Organization Management (`CompanyProfileService` / `CompanyManagementController`):**
   - Location: `com.hyrrapp.modules.company.service.impl.CompanyProfileServiceImpl`
   - Capability: Canonical profile management, branding logos/banners, member counts, and active job postings.
   - *Audit Assessment:* Provides raw company entity details, but lacks an organization-level health check summarizing profile completeness, branding assets, member work profile completion rates, and public careers page readiness.

4. **Platform Administration & Governance (`AdminDashboardService` / `AdminProfileGovernanceService`):**
   - Location: `com.hyrrapp.modules.user.service.impl.AdminDashboardServiceImpl`, `ProfileGovernanceServiceImpl`
   - Endpoints: `GET /api/admin/dashboard/stats`, `GET /api/admin/governance/overview`
   - Capability: High-level user counts, growth trends, role distributions, and verification queues.
   - *Audit Assessment:* Focuses on general account registration and moderation queues. Lacks platform-wide profile health analytics (e.g., aggregate candidate profile completion distributions, resume/CV attachment rates, company profile readiness across industries).

---

## 3. Identified Functional Gaps

| Stakeholder Role | Current State | Identified Gap in Module 29 Scope |
| :--- | :--- | :--- |
| **Candidate (`USER`)** | Single completion percentage score (0-100%) | Lacks section completeness health status, discoverability score, and structured checklist of actionable profile-improvement recommendations. |
| **Recruiter (`RECRUITER`)** | Individual candidate discovery search results | Lacks aggregate talent pool analytics (top skill frequency, experience distribution bands, location concentrations) respecting candidate privacy. |
| **Company Owner / Admin (`COMPANY_OWNER`)** | Raw company profile form and member list | Lacks organization profile health summary: company info completeness, branding readiness, team work profile completion rates. |
| **Platform Admin (`ADMIN` / `SUPER_ADMIN`)** | User counts and role breakdown | Lacks platform-level profile health metrics: complete vs. incomplete profile ratios, completion distributions, resume upload adoption rates. |

---

## 4. Duplicate-Functionality Risk Analysis & Avoidance

To comply with the architectural mandate to avoid duplication:
1. **No Duplicate Entities:** We will NOT create new duplicate analytics tables or redundant database snapshots. All metrics are computed dynamically from canonical persisted entities (`UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `UserDocument`, `UserProfilePrivacy`, `Company`, `CompanyMember`).
2. **Reuse Existing Completion Config:** Candidate health scoring directly leverages the calibrated weightings in `ProfileCompletionConfig`.
3. **Reuse Privacy & Consent Filter:** Recruiter discovery insights leverage `UserProfilePrivacyRepository` and consent policies to exclude private candidates and anonymize counts.
4. **No Artificial Historical Fabrications:** We do not fabricate historical curves when historical snapshots do not exist; we clearly present current-state distributions and real aggregation.

---

## 5. Proposed Profiles Analytics API Design

We will introduce a cohesive, dedicated REST controller: `ProfileAnalyticsController` mapping to:

1. **`GET /api/v1/profile/analytics/health`**:
   - Authorized: `USER`, `RECRUITER`, `ADMIN`, `SUPER_ADMIN` (Candidates access their own profile health; Admins can inspect by ID).
   - Response: Comprehensive profile health report, section-by-section health status, discoverability readiness, and actionable tips.
2. **`GET /api/v1/recruiter/analytics/discovery`**:
   - Authorized: `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN` (Scoped to active company context).
   - Response: Aggregate discoverable talent insights (candidate pool size, top skills distribution, experience level brackets, location breakdown) with minimum group thresholds (k-anonymity >= 3) to prevent individual enumeration.
3. **`GET /api/v1/company/{companyId}/analytics/profile-health`**:
   - Authorized: `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN` (Validated via `CompanySecurityEvaluator`).
   - Response: Organization profile health score, branding checklist, member work profile completion rate, and careers page readiness.
4. **`GET /api/v1/admin/analytics/profile-health`**:
   - Authorized: `ADMIN`, `SUPER_ADMIN`.
   - Response: Platform aggregate profile completion distribution, document attachment rate, company profile completeness distribution, and data quality indicators.

---

## 6. Audit Conclusion

The proposed Module 29 implementation directly builds upon existing canonical entities and security boundaries without redundant storage or architectural debt.
