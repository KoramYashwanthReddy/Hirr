# HirrApp — Module 20: Recruiter Candidate Search, Skill Filtering & Matching Integration
## Phase Zero Architecture & Implementation Audit Report

---

### 1. Executive Summary

Module 20 connects the completed Resume Intelligence data pipelines (Modules 01–19) into the recruiter-facing candidate discovery and search experience. It empowers authorized recruiters, hiring managers, and company administrators to discover candidates using structured, authoritative profiles, canonical skill taxonomy filtering (Module 10), verified career timelines and experience calculations (Module 11), approved profile enrichments (Module 16), and explainable job matching (Module 18).

This audit evaluates the existing codebase, candidate and recruiter domain models, security policies, search infrastructure, taxonomy services, and recruiter frontend pages to establish the exact integration contracts for Module 20.

---

### 2. Candidate Domain Inventory & Authoritative Data

| Component / Entity | Package Location | Function & Role in Module 20 |
|:---|:---|:---|
| `User` | `com.hyrrapp.modules.auth.entity` | Primary candidate account entity (`role = USER`, `active = true`, `enabled = true`). |
| `UserProfile` | `com.hyrrapp.modules.user.entity` | Authoritative profile with headline, city, country, summary, publicVisibility flag. |
| `UserProfilePrivacy` | `com.hyrrapp.modules.user.entity` | Candidate privacy settings (`visibilityMode != PRIVATE`, `recruiterSignal == true`, `showEmail`, `showPhone`, `showAddress`). |
| `UserSkill` / `Skill` | `com.hyrrapp.modules.user.entity` | Authoritative candidate skills, linked to user and canonical skill catalog. |
| `UserExperience` | `com.hyrrapp.modules.user.entity` | Approved career employment history records (company, title, start/end year/month, duration). |
| `UserEducation` | `com.hyrrapp.modules.user.entity` | Academic qualifications (institution, degree, field of study, graduation year). |
| `ResumeExtractionStaging` | `com.hyrrapp.modules.resumeintelligence.review.entity` | Staging boundary (Module 15). Unapproved extraction data is kept separate and excluded from candidate search. |
| `ProfileEnrichmentAudit` | `com.hyrrapp.modules.resumeintelligence.enrichment.entity` | Module 16 audit trail. Only approved and enriched profile data is queryable. |

**Data Quality Rule:** Unreviewed or pending resume extractions are strictly excluded from recruiter candidate search. Only approved, verified candidate profile records are searchable.

---

### 3. Recruiter, Company & Security Authorization

| Component | Package Location | Responsibility |
|:---|:---|:---|
| `RecruiterController` | `com.hyrrapp.modules.recruiter.controller` | Manages recruiter operations; resolves company membership via `resolveUserCompanyId(...)`. |
| `CompanyMemberRepository` | `com.hyrrapp.modules.company.repository` | Verifies recruiter membership in active companies (`CompanyMemberStatus.ACTIVE`). |
| `RecommendationSecurityValidator` | `com.hyrrapp.modules.recommendation.security` | Validates category access (`RecommendationCategory.CANDIDATES`) and recruiter role permissions. |
| `SubscriptionAwarePolicyService` | `com.hyrrapp.modules.billing.policy.service` | Evaluates company plan entitlements for candidate search & screening (`ADVANCED_SCREENING`). |

**Security Rules for Module 20:**
1. Only users with roles `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, or `SUPER_ADMIN` can access candidate search.
2. Candidate IDs, company IDs, and job IDs provided by the browser are never trusted; active membership and job ownership are strictly validated server-side.
3. Candidates who have marked their profiles `PRIVATE` or disabled `recruiterSignal` are automatically excluded from search results.
4. Candidate contact details (email, phone, address) are masked unless explicitly permitted by candidate privacy settings.

---

### 4. Canonical Skill Taxonomy & Matching Engine

| Subsystem | Package Location | Integration Points |
|:---|:---|:---|
| **Module 10 (Canonical Taxonomy)** | `com.hyrrapp.modules.jobs.taxonomy` | `JobTaxonomyService.searchSkills(query, limit)` returns `SkillSearchResultDto`. `resolveSkillAlias(text)` normalizes synonym variations to canonical names. |
| **Reference Data API** | `com.hyrrapp.modules.jobs.taxonomy.controller` | `GET /api/v1/reference-data/skills/search?q={query}` provides bounded, debounced autocomplete for frontend. |
| **Module 18 (Job Matching)** | `com.hyrrapp.modules.recommendation.explainability.service` | `ExplainableMatchScoringService.evaluateExplainableMatch(...)` provides traceable match scores, requirement breakdowns, and scoring rule provenance. |

**Skill Matching Modes for Module 20:**
- **Match All (AND):** Candidate must possess all selected canonical skills.
- **Match Any (OR):** Candidate must possess at least one of the selected canonical skills.
- **Required + Optional:** Candidate must possess all required skills; optional skills increase match ranking.

---

### 5. Frontend Integration Points

The recruiter candidate discovery workspace is located at `frontend/app/recruiter/candidates/`:
- `candidates.html`: Recruiter candidate discovery page with toolbar, filters, active requisition context banner, and result table.
- `candidates.js`: Controller managing query parameters, filter state, pagination, and candidate row rendering.
- `candidates.api.js`: Client library connecting to `/api/v1/recommendations/candidates`.
- Navigation: Accessible via the recruiter sidebar (`frontend/app/recruiter/layout/sidebar/sidebar.js`) under `RECRUITMENT` -> `Candidates`.
- Candidate Profile Detail: Links to `/app/recruiter/candidate-profile/candidate-profile.html?id={candidateId}`.

---

### 6. Implementation Plan & Scope Boundaries

1. **Backend Enhancements:**
   - Extend `CandidateDiscoveryFilterRequest` to support:
     - `canonicalSkillIds` (List<Long>)
     - `skillMatchingMode` (`ALL`, `ANY`, `REQUIRED_AND_OPTIONAL`)
     - `requiredSkills` (List<String>)
     - `optionalSkills` (List<String>)
     - `educationLevel` (String)
   - Update `CandidateDiscoveryServiceImpl.matchesFilters`:
     - Implement canonical skill alias resolution using `JobTaxonomyService`.
     - Implement deterministic matching modes (`ALL`, `ANY`, `REQUIRED_AND_OPTIONAL`).
     - Support education/degree level filtering.
     - Integrate Module 18's `ExplainableMatchScoringService` for target jobs.
   - Add dedicated skill search endpoint or leverage `ReferenceDataController`.
2. **Frontend UI Enhancements:**
   - Add Canonical Skills Autocomplete component with debouncing, dropdown suggestions, and skill chips.
   - Add Skill Matching Mode selector (`ALL`, `ANY`, `REQUIRED_AND_OPTIONAL`).
   - Add Education Level filter.
   - Wire target job selection to show Module 18 explainable match explanations.
   - Update candidate detail view to reflect authoritative resume intelligence data while respecting candidate privacy.
3. **Automated Testing:**
   - Backend unit and integration tests.
   - Frontend unit test suite in `frontend/tests/recruiter-candidate-search.test.mjs`.
4. **Scope Control:**
   - Module 20 only; no Modules 21–25 started; preserve canonical 25-module roadmap.

