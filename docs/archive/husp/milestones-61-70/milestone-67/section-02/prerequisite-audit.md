# HUSP Module 67 — Prerequisite Repository Audit Report

**Module**: Module 67 — Candidate Experience, Qualification, and Eligibility Matching  
**Auditor**: Principal Java Backend Architect, Enterprise Recruitment Platform Engineer, Search Intelligence Specialist  
**Date**: November 2, 2026  
**Status**: APPROVED — PROCEED TO IMPLEMENTATION  

---

## 1. Executive Summary & Purpose

Before implementing **Module 67 (Candidate Experience, Qualification, and Eligibility Matching)**, a mandatory, exhaustive audit of the existing HirrApp repository was conducted in accordance with Section 3 of the module specification.

The audit evaluated existing candidate data structures, employment history, education, certification entities, job requisition models, projection tables, and the newly implemented Module 66 skill-matching engine to ensure seamless architectural cohesion, zero redundant models, strict multi-tenant isolation, and complete determinism without artificial intelligence.

---

## 2. Inventory of Existing Codebase & Reusable Components

### 2.1. Candidate Data Models & History
1. **Authoritative Entities in `hyrrapp-profile-service`**:
   - `CandidateProfile.java`: Core candidate profile containing `userId`, `fullName`, `headline`, `city`, `state`, `country`, `experienceYears`.
   - `ProfileExperience.java` (`user_experiences` table):
     - Fields: `userId`, `title`, `companyName`, `employmentType`, `location`, `locationType`, `currentlyWorking`, `startMonth`, `startYear`, `endMonth`, `endYear`, `description`, `skills`.
   - `ProfileEducation.java` (`user_educations` table):
     - Fields: `userId`, `school`, `degree`, `fieldOfStudy`, `startYear`, `endYear`, `grade`, `activities`, `description`.
   - `ProfileCertification.java` (`user_certifications` table):
     - Fields: `userId`, `name`, `issuingOrganization`, `issueMonth`, `issueYear`, `expirationMonth`, `expirationYear`, `credentialId`, `credentialUrl`.
   - `FullProfileDto.java`: Comprehensive profile DTO encapsulating lists of `ExperienceDto`, `EducationDto`, `CertificationDto`, `SkillDto`.
   - `InternalProfileController.java`: Internal REST endpoint `/internal/v1/profile/users/{userId}`.

2. **Search Projections in `hyrrapp-search-service`**:
   - `CandidateSearchProjection.java` (`search_candidate_projections` table):
     - Fields: `id`, `userId`, `fullName`, `headline`, `location`, `skills`, `experienceYears`, `currentCompany`, `avatarUrl`, `publicProfile`, `searchable`, `updatedAt`.
   - `CandidateSearchProjectionRepository.java`: Spring Data JPA repository for projection access.

### 2.2. Job Requisition Models & Requirements
1. **Authoritative Projection in `hyrrapp-search-service`**:
   - `JobSearchProjection.java` (`search_job_projections` table):
     - Fields: `id`, `title`, `companyName`, `companyId`, `location`, `workMode` (`REMOTE`, `HYBRID`, `ONSITE`), `employmentType` (`FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`), `experienceLevel` (`ENTRY_LEVEL`, `MID_LEVEL`, `SENIOR_LEVEL`, `LEAD`, `EXECUTIVE`), `department`, `skills`, `salaryMin`, `salaryMax`, `currency`, `description`, `status`, `easyApply`.
   - `JobSearchProjectionRepository.java`: Spring Data JPA repository for job projection access.

2. **Recommendation Views in `hyrrapp-recommendation-service`**:
   - `JobPostingCandidateView.java`: Provides title, company, location, employmentType, experienceLevel, parsedRequiredSkills, parsedPreferredSkills.
   - `CandidateQualificationView.java`: Encapsulates `yearsOfExperience`, `degrees`, `preferredWorkModes`, `preferredEmploymentTypes`.

### 2.3. Module 66 Reuse & Architectural Handshake
- **Skill Normalization & Canonical Registry**: `SkillTaxonomyRegistry` provides normalized skills and canonical identifiers.
- **Skill Matching Engine**: `SkillMatchingEngine` disaggregates `REQUIRED` vs `PREFERRED` skills with $(70\% \text{ Req} + 30\% \text{ Pref})$ scoring.
- **Separation of Concerns**: Module 67 will **not** re-calculate skill scores. It imports and collaborates with Module 66 to produce a multi-dimensional assessment where:
  - Skill Match $\ne$ Eligibility Match.
  - Overall Eligibility is an assessment of criteria compliance, not a hiring decision or probability of hire.

---

## 3. Gap Analysis: Missing Functionality to Implement

1. **Deterministic Eligibility Evaluation Engine (`CandidateEligibilityEngine`)**:
   - Pure, stateless evaluation component computing total experience, overlapping date merging, relevant experience filtering, educational tier comparison, and certification expiry/verification checks.
2. **Standard Qualification Hierarchy & Equivalency Registry (`QualificationTaxonomyRegistry`)**:
   - Explicit qualification tier hierarchy:
     `DOCTORATE (6) > MASTERS (5) > BACHELORS (4) > ASSOCIATES (3) > DIPLOMA (2) > HIGH_SCHOOL (1) > NONE (0)`.
   - Documented, controlled field-of-study equivalencies (e.g. Computer Science $\approx$ Information Technology / Computer Engineering).
3. **Experience Calculation Pipeline with Overlapping Period Deduplication**:
   - Robust monthly date interval merging algorithms (`EmploymentIntervalMerger`) that prevent double-counting overlapping concurrent employments.
4. **Eligibility Orchestration Service (`CandidateEligibilityService` & `DefaultCandidateEligibilityService`)**:
   - Service layer in `hyrrapp-search-service` coordinating repository lookups, tenant validation, Module 66 skill matching aggregation, and multi-candidate batch evaluation.
5. **REST API Presentation Layer (`EligibilityMatchingController`)**:
   - Endpoints under `/api/v1/search/eligibility/` (`/evaluate`, `/batch`, `/combined`).
6. **Frontend Experience & Eligibility UI**:
   - Integrated Eligibility modal and candidate card triggers in `search.html`, `search.css`, `search.js`, and `search.api.js`.

---

## 4. Security, Tenant Isolation, and Compliance Boundaries

1. **Zero Discriminatory / Protected Signals**:
   - Religion, race, caste, gender, nationality, age, disability, and medical data are **strictly excluded** from data models, DTOs, and evaluation logic.
2. **Tenant Isolation**:
   - Candidate lookups and job requisitions verify `tenantId == principal.companyId`. Cross-tenant evaluations trigger `SearchSecurityException` (HTTP 403).
3. **Deterministic & Explainable**:
   - Zero AI, LLMs, or machine learning heuristics. Every verdict is backed by an explicit evidence record and plain English reason.

---

## 5. Audit Conclusion

The repository contains all required foundation entities, tables, and conventions. The implementation of Module 67 will reside in `com.hyrrapp.search.eligibility` within `hyrrapp-search-service`, integrating cleanly with Module 66 and preserving the finalized 85-module roadmap.

