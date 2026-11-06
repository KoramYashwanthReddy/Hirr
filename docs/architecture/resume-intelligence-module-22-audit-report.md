# Module 22 — Phase Zero Existing-System Audit Report
## Resume-to-Job Requirement Alignment & Skills Gap Analysis

**Date:** March 2026  
**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 22 of 25 (Enterprise Resume Intelligence & Profile Enrichment Roadmap)  
**Standard:** Enterprise Production Implementation  

---

### 1. Existing Job Requirement Model
- **Entity:** `com.hyrrapp.modules.superadmin.entity.JobPosting` (`job_postings` table).
- **Attributes:**
  - `title`, `company`, `companyDomain`, `location`, `workMode`, `employmentType`, `department`, `experienceLevel`.
  - `skills` (general delimited string).
  - `requiredSkills` (explicit comma/newline-delimited required competencies).
  - `preferredSkills` (explicit comma/newline-delimited preferred/nice-to-have competencies).
  - `minExperienceYears`, `maxExperienceYears`.
  - `educationRequirement` (e.g., "Bachelor's Degree in Computer Science").
  - `certificationsRequirement` (e.g., "AWS Certified Solutions Architect").
  - `status` ("ACTIVE", "EXPIRED", "DRAFT", "ARCHIVED").
  - `approvalStatus` ("APPROVED", "PENDING_APPROVAL").
  - `companyId`, `userId`, `assignedRecruiterId`, `assignedHiringManagerId`.
  - `publishedAt`, `expiresAt`.
- **Verdict:** Reused as the authoritative job requirement schema. No second schema or table is needed.

---

### 2. Existing Matching-Engine Contracts (Module 18)
- **Service:** `ExplainableMatchScoringService` (`com.hyrrapp.modules.recommendation.explainability.service.impl.ExplainableMatchScoringServiceImpl`).
- **Core Contract:**
  - `evaluateExplainableMatch(UserPrincipal principal, Long jobId, Long candidateId, boolean forceRecompute) -> ExplainableMatchResultDto`
  - Scoring Rule: `v18.1.0`.
  - Deterministic 7-factor weights:
    - Required Skills: 35.0%
    - Preferred Skills: 15.0%
    - Experience & Tenure: 15.0%
    - Role & Seniority Fit: 10.0%
    - Qualifications & Education: 10.0%
    - Career Preferences: 10.0%
    - Location & Arrangement: 5.0%
  - Total Score: 0.0 - 100.0% with compatibility levels (`EXCELLENT_MATCH`, `STRONG_MATCH`, `MODERATE_MATCH`, `DEVELOPING_FIT`, `INSUFFICIENT_DATA`).
- **Verdict:** Authoritative matching engine. Module 22 must reuse `ExplainableMatchScoringService` for match score calculation and core explanations without re-implementing scoring math.

---

### 3. Existing Canonical Skill Taxonomy (Module 10)
- **Entities / Services:**
  - `Skill` (`com.hyrrapp.modules.user.entity.Skill`)
  - `SkillAlias` (`com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias`)
  - `ResumeSkillCanonicalizationService` (`com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService`)
  - `CanonicalSkillDictionary` (`com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary`)
- **Verdict:** Reused directly. Skills extracted from resumes or profiles are mapped to canonical ontology identifiers and categories.

---

### 4. Existing Experience & Qualification Logic (Module 11)
- **Services:**
  - `ResumeExperienceExtractionService` / `ResumeEmploymentTimelineService`: Calculates deduplicated tenure in months, detects gaps, overlapping intervals, and current employment.
  - `ResumeQualificationsExtractionService`: Extracts degrees, institutions, graduation years, certifications, and technical projects.
  - Profile entities: `UserExperience`, `UserEducation`.
- **Verdict:** Reused directly for employment tenure comparison and academic qualification alignment.

---

### 5. Candidate Data Eligibility Rules
- **Profile Data:** When candidate requests general profile analysis, confirmed entities (`UserSkill`, `UserExperience`, `UserEducation`) are evaluated.
- **Specific Resume Snapshot:** When a candidate supplies a specific `documentId` (Module 19/21 `UserDocument`), the extraction snapshots (`getSkillsForDocument`, `getExperienceForDocument`, `getQualificationsForDocument`) are used.
- **Data Limitations & Phrasing:** Missing skills in candidate data are explicitly classified as *"not demonstrated in the available resume information"* rather than negative competence assertions.

---

### 6. Existing Authorization Boundaries
- **Candidate Self-Access:** Principal ID matches `candidateId`. Restricted profiles are fully visible to their owner.
- **Recruiter Access:** Validated through `RecommendationSecurityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId())`. Candidate profile privacy mode (`ProfileVisibilityMode`) is enforced. Private recruiter notes are never exposed to candidates.

---

### 7. Existing Frontend Integration Points
- `frontend/app/user/resume-intelligence/`: Ideal primary hub for Resume-to-Job alignment under a dedicated workflow tab or section.
- `frontend/app/user/job-detail/job-detail.js`: Existing link to inspect match breakdown (`/app/user/match-explanation/match-explanation.html?jobId=...`).
- `frontend/app/recruiter/candidates/`: Recruiter candidate discovery and preview drawer.

---

### 8. Required Backend Implementation Plan
1. Package: `com.hyrrapp.modules.resumeintelligence.alignment`
2. Enums:
   - `AlignmentStatus`: `DEMONSTRATED`, `PARTIALLY_DEMONSTRATED`, `NOT_DEMONSTRATED`, `INSUFFICIENT_EVIDENCE`, `UNRESOLVED`.
3. DTOs:
   - `ResumeJobAlignmentRequest`
   - `ResumeJobAlignmentResultDto`
   - `SkillAlignmentDto`
   - `ExperienceAlignmentDto`
   - `EducationAlignmentDto`
   - `CertificationAlignmentDto`
   - `AlignmentGapSummaryDto`
   - `ImprovementGuidanceDto`
   - `EligibleJobSummaryDto`
4. Service:
   - `ResumeJobAlignmentService`
   - `ResumeJobAlignmentServiceImpl`
5. Controller:
   - `ResumeJobAlignmentController`
6. Unit Tests:
   - `ResumeJobAlignmentServiceTest`

---

### 9. Required Frontend Implementation Plan
1. Update `frontend/app/user/resume-intelligence/resume-intelligence.html` with:
   - New Tab 4: *"Job Alignment & Gap Analysis"*
   - Eligible job picker dropdown
   - Resume document selector (or profile fallback)
   - "Analyze Alignment" trigger
   - Match Score KPI card (Module 18 integration)
   - Gap Summary breakdown cards (Demonstrated vs Not Demonstrated counts)
   - Alignment filter tabs (`ALL`, `DEMONSTRATED`, `NOT_DEMONSTRATED`, `INSUFFICIENT_EVIDENCE`)
   - Required skills alignment list
   - Preferred skills alignment list
   - Experience tenure alignment card
   - Education & certifications alignment card
   - Actionable candidate improvement recommendations
2. Update `resume-intelligence.css` with alignment status badges, progress bars, and responsive card layouts.
3. Update `resume-intelligence.api.js` with `getEligibleJobs()`, `analyzeJobAlignment(jobId, documentId)`.
4. Update `resume-intelligence.js` with controller logic.
5. Create frontend test suite `frontend/tests/resume-job-alignment.test.mjs`.

---

### 10. Relevant Test Commands
- Backend: `.\mvnw.cmd test -Dtest=ResumeJobAlignmentServiceTest`
- Frontend: `node --test frontend/tests/resume-job-alignment.test.mjs`
- Regression: `node --test frontend/tests/*.test.mjs` and Maven test suite.

