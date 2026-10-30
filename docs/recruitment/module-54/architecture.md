# Module 54: Recruiter Talent Pools, Candidate Rediscovery & Saved Cohorts — Architecture

## 1. Executive Summary

Module 54 delivers an enterprise talent pipeline organization and candidate rediscovery platform for HirrApp recruiters and hiring managers. It empowers talent acquisition teams to categorize prospective candidates into structured talent pools, tag candidates with custom attributes, record confidential internal recruiter notes, and maintain auditable activity timelines.

Crucially, the module introduces **Saved Candidate Cohorts** (supporting both static memberships and dynamic search queries) and a **Zero-AI Candidate Rediscovery Engine** that enables recruiters to surface eligible candidates from past requisitions and active job-seeker signals with strict adherence to candidate privacy preferences.

---

## 2. High-Level Architecture & Component Interaction

```mermaid
graph TD
    subgraph Recruiter Workspace
        UI[Recruiter Web Console]
        API_Client[TalentPoolsApi]
    end

    subgraph Security & Entitlements
        Auth[Spring Security / JWT]
        Matrix[FeatureEntitlementMatrixService]
        TenantGuard[Company Tenant Verification]
    end

    subgraph Talent Pool Core Services
        Controller[RecruiterTalentPoolController]
        Service[RecruiterTalentPoolServiceImpl]
    end

    subgraph Domain Models & Repositories
        TP_Repo[(TalentPoolRepository)]
        Member_Repo[(TalentPoolMemberRepository)]
        Tag_Repo[(TalentPoolMemberTagRepository)]
        Note_Repo[(RecruiterCandidateNoteRepository)]
        Cohort_Repo[(SavedCandidateCohortRepository)]
        Log_Repo[(TalentPoolActivityLogRepository)]
    end

    subgraph Candidate Privacy & Lifecycles
        PrivacyRepo[(UserProfilePrivacyRepository)]
        AppRepo[(JobApplicationRepository)]
    end

    UI --> API_Client
    API_Client --> Controller
    Controller --> Auth
    Controller --> TenantGuard
    Controller --> Matrix
    Controller --> Service
    Service --> TP_Repo
    Service --> Member_Repo
    Service --> Tag_Repo
    Service --> Note_Repo
    Service --> Cohort_Repo
    Service --> Log_Repo
    Service --> PrivacyRepo
    Service --> AppRepo
```

---

## 3. Core Architectural Principles

### 3.1 Strict Zero-AI Rule
HirrApp does not use AI. Candidate rediscovery and cohort execution are entirely deterministic, rule-based, and auditable:
- **No predictive candidate match scoring**.
- **No ML-based ranking or synthetic profile enrichment**.
- **No algorithmic automated acceptance or rejection**.
- Filtering relies exclusively on explicit boolean criteria, normalized skills matching, and experience thresholds.

### 3.2 Tenant Isolation
- Every talent pool, member, note, tag, and saved cohort is strictly scoped to `company_id`.
- Recruiter authentication verifies that the caller holds an active role (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`) within the specified company.
- Cross-company data leaks are prevented at both the database indexing level and repository layer.

### 3.3 Candidate Consent & Privacy Integrity
- A candidate is only redisoverable if:
  1. The candidate submitted an application to this company (`job_applications.company_id == :companyId`), OR
  2. The candidate's `UserProfilePrivacy` has `visibilityMode != PRIVATE` AND `recruiterSignal == true`.
- If a candidate updates their privacy settings to `PRIVATE` or disables their `recruiterSignal`, dynamic cohort executions immediately exclude them in real-time.
- Contact information (email/phone) and resumes are masked unless explicitly unmasked in privacy settings or provided through an existing direct application.

### 3.4 Recruiter Note Confidentiality
- Recruiter notes are scoped internally to the hiring company and classified as either `TEAM` (visible to all company recruiters) or `PRIVATE` (visible only to the author).
- Candidates never have access to internal recruiter notes.

