# Resume Intelligence — Module 16: Architecture & Repository Audit Report

**Application:** HirrApp Enterprise Recruitment Platform  
**Subsystem:** Enterprise Resume Intelligence & Profile Enrichment  
**Module:** 16 — Candidate Profile Auto-Enrichment, Conflict Resolution & Audit History  
**Audit Date:** November 6, 2026  
**Auditor:** Principal Software Architect & Data Integrity Specialist  
**Status:** AUDIT COMPLETE — INTEGRATION MAP ESTABLISHED  

---

## 1. Executive Summary

Module 16 establishes the controlled, transactional, and deterministic mechanism for enriching a candidate's authoritative profile with approved information resulting from Module 15's review and approval workflow.

This repository audit establishes:
1. The authoritative candidate profile model in HirrApp is centralized in `CandidateProfileService` backed by `user_profiles`, `user_experience_profiles`, `user_experiences`, `user_educations`, `user_skills`, `user_certifications`, and `user_projects`.
2. Module 15 produces an explicit, validated approval record (`ResumeExtractionStagingEntity` in `ReviewWorkflowStatus.APPROVED`) with an immutable snapshot of candidate-sanctioned data (`approved_data_json`).
3. Raw extraction outputs must **never** be used for auto-enrichment. Only approved review records from Module 15 may enter the enrichment process.
4. Auto-enrichment must be idempotent, concurrency-safe, and deterministic:
   - Scalar fields (headline, summary, city, phone) auto-populate if currently empty (`FILL_IF_EMPTY`), but preserve existing values and generate reviewable conflicts if non-empty and differing.
   - Collection records (employments, educations, certifications, projects, skills) avoid duplicate creation through normalized equality checks while appending genuinely new entries (`MERGE_UNIQUE_ITEMS`).
   - Distinct tech stacks (Java vs JavaScript, C vs C++, Spring vs Spring Boot) are strictly preserved during skill matching.
5. A full audit log (`profile_enrichment_audit_events`) and conflict resolution workflow (`profile_enrichment_conflicts`) allow candidates to inspect differences, choose resolutions (`KEEP_EXISTING`, `ACCEPT_PROPOSED`, `EDIT_AND_APPLY`), and track historical enrichments.

---

## 2. Existing Subsystem Component Inventory

### 2.1 Authoritative Candidate Profile Subsystem
- **Core Entities**:
  - `UserProfile`: `id`, `user_id`, `first_name`, `last_name`, `country`, `city`, `headline`, `phone`, `current_status`.
  - `UserExperienceProfile`: `experience_level`, `current_job_title`, `current_company`, `years_of_experience`.
  - `UserExperience`: `company_name`, `title`, `location`, `currently_working`, `start_year`, `start_month`, `end_year`, `end_month`, `description`.
  - `UserEducation`: `school`, `degree`, `field_of_study`, `start_year`, `end_year`, `grade`, `description`.
  - `UserSkill` / `Skill`: canonical skill mapping, experience years, proficiency level, primary flag.
  - `UserCertification`: `name`, `issuing_organization`, `issue_year`, `expiration_year`, `credential_id`, `credential_url`.
  - `UserProject`: `name`, `associated_with`, `project_url`, `description`, `skills`.
- **Primary Service Interface**: [`CandidateProfileService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/CandidateProfileService.java)
  - `getMyProfile(UserPrincipal principal)` $\rightarrow$ `CandidateProfileDto`
  - `updateMyProfile(UserPrincipal principal, CandidateProfileUpdateRequest request)`
  - `addEmployment(UserPrincipal principal, CandidateEmploymentDto dto)`
  - `addEducation(UserPrincipal principal, CandidateEducationDto dto)`
  - `addSkill(UserPrincipal principal, CandidateSkillDto dto)`
  - `addCertification(UserPrincipal principal, CandidateCertificationDto dto)`
  - `addProject(UserPrincipal principal, CandidateProjectDto dto)`

### 2.2 Module 15 Approval Contract
- **Source Entity**: [`ResumeExtractionStagingEntity`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/resumeintelligence/review/entity/ResumeExtractionStagingEntity.java)
- **Status Gate**: `status == ReviewWorkflowStatus.APPROVED`
- **Payload**: `approvedDataJson` deserializing to `StagedProfileData`
- **Provenance**: `stagingKey`, `candidate`, `document`, `resumeVersion`, `revisionNumber`, `approvedAt`

---

## 3. Module 16 Integration Map & Requirements

### 3.1 Eligibility Verification
1. Staging record exists and belongs to the authenticated candidate.
2. Status is strictly `ReviewWorkflowStatus.APPROVED`.
3. Staging record has not been superseded.
4. Idempotency: `idempotency_key = enr_stg_{stagingId}_rev_{revisionNumber}`. If an enrichment operation for this exact staging ID and revision number already succeeded, return the existing operation result.

### 3.2 Deterministic Comparison & Policies
| Field / Section | Condition | Policy / Outcome |
|---|---|---|
| `personalInfo.headline` | Existing is empty/null, approved is non-empty | `FILL_IF_EMPTY` $\rightarrow$ Profile updated |
| `personalInfo.headline` | Existing differs from approved | `PRESERVED_EXISTING` $\rightarrow$ Conflict created (`VALUE_DISCREPANCY`) |
| `personalInfo.summary` | Existing is empty/null, approved is non-empty | `FILL_IF_EMPTY` $\rightarrow$ Profile updated |
| `personalInfo.summary` | Existing differs from approved | `PRESERVED_EXISTING` $\rightarrow$ Conflict created (`VALUE_DISCREPANCY`) |
| `personalInfo.phone/city` | Existing is empty/null, approved is non-empty | `FILL_IF_EMPTY` $\rightarrow$ Profile updated |
| `personalInfo.phone/city` | Existing differs from approved | `PRESERVED_EXISTING` $\rightarrow$ Conflict created (`VALUE_DISCREPANCY`) |
| `skills` | Skill exists in profile (by canonical name or normalized match) | `SKIP_IF_EQUIVALENT` $\rightarrow$ No duplicate created |
| `skills` | Skill does not exist in profile | `MERGE_UNIQUE_ITEMS` $\rightarrow$ Added to candidate profile |
| `employments` | Company + Title + Date match existing role | `SKIP_IF_EQUIVALENT` $\rightarrow$ No duplicate created |
| `employments` | Company matches, but Title or Dates differ significantly | `RECORD_VARIATION` $\rightarrow$ Conflict created for candidate resolution |
| `employments` | Genuinely new employment | `MERGE_UNIQUE_ITEMS` $\rightarrow$ Added to candidate profile |
| `educations` | Institution + Degree match existing record | `SKIP_IF_EQUIVALENT` $\rightarrow$ No duplicate created |
| `educations` | Genuinely new education record | `MERGE_UNIQUE_ITEMS` $\rightarrow$ Added to candidate profile |
| `certifications` | Name + Issuer match existing certification | `SKIP_IF_EQUIVALENT` $\rightarrow$ No duplicate created |
| `certifications` | Genuinely new certification | `MERGE_UNIQUE_ITEMS` $\rightarrow$ Added to candidate profile |
| `projects` | Project Title matches existing project | `SKIP_IF_EQUIVALENT` $\rightarrow$ No duplicate created |
| `projects` | Genuinely new project | `MERGE_UNIQUE_ITEMS` $\rightarrow$ Added to candidate profile |

### 3.3 Conflict Resolution Actions
Candidates can resolve unresolved conflicts via:
1. `KEEP_EXISTING`: Keep current profile value, discard proposed change.
2. `ACCEPT_PROPOSED`: Apply proposed resume value to the profile.
3. `EDIT_AND_APPLY`: Candidate provides a custom consolidated value to apply to the profile.
4. `DEFER`: Leave conflict open for future review.

---

## 4. Database Migration Plan

Create migration script `V159_1__resume_intelligence_profile_enrichment.sql`:
- `profile_enrichment_operations`
- `profile_enrichment_field_changes`
- `profile_enrichment_conflicts`
- `profile_enrichment_audit_events`
- All foreign keys to `users`, `resume_extraction_stagings`, `resume_versions`, and `user_documents`.
- Indexes on `candidate_id`, `staging_id`, `idempotency_key`, and `status`.

---

## 5. Scope Boundaries

- **In Scope (Module 16)**: Auto-enrichment, deterministic conflict detection, duplicate prevention, conflict resolution workflow, field-level change history, audit events, REST APIs, and responsive frontend UI.
- **Out of Scope (Modules 17–25)**: Subscriptions/quotas (Module 17), job matching/ATS scoring (Module 18), AI/LLM models, external microservices/brokers.

