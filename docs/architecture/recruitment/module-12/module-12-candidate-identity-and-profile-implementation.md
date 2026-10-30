# HirrApp Recruitment Architecture — Module 12
## Candidate Identity, Profile & Recruitment Record Implementation

### 1. Executive Summary
Module 12 delivers the authoritative candidate identity, profile, and recruitment-record management capabilities for HirrApp. Building upon the relational foundation and tenant isolation architecture established in Modules 01–11, this module operationalizes:
1. **Authoritative Candidate Identity Resolution**: Reuses the core `User` identity and `UserPrincipal`, deriving candidate credentials exclusively from the authenticated security context to prevent IDOR and identity spoofing.
2. **Canonical Profile Lifecycle & Initialization**: Idempotent profile initialization (`POST /api/v1/candidates/me/profile/initialize`) ensuring zero duplicate profiles while guaranteeing safe partial updates.
3. **Professional Background & Qualifications**: Structured management of experience (`user_experiences`), education (`user_educations`), skills (`skills`, `user_skills`), certifications (`user_certifications`), and projects (`user_projects`).
4. **Candidate-Controlled Privacy Boundaries**: Fine-grained visibility modes (`PUBLIC`, `AUTHENTICATED`, `PRIVATE`) and selective contact sharing (`showEmail`, `showPhone`, `showResumes`).
5. **Recruitment Record Relationships (REC-008)**: Dedicated candidate application summary endpoints providing milestone transparency without leaking confidential reviewer notes, internal scoring, or draft financial deliberations.

---

### 2. Canonical Candidate Identity & Architecture
HirrApp strictly enforces a single, authoritative identity relationship:

```mermaid
graph TD
    UserPrincipal[Authenticated UserPrincipal] -->|Resolves Email & ID| UserEntity[com.hyrrapp.modules.auth.entity.User]
    UserEntity -->|1:1 Relationship| UserProfile[UserProfile - Headline, Bio, Contact, Location]
    UserEntity -->|1:1 Relationship| UserProfilePrivacy[UserProfilePrivacy - VisibilityMode, Contact Flags]
    UserEntity -->|1:1 Relationship| UserExperienceProfile[UserExperienceProfile - Years of Experience]
    UserEntity -->|1:1 Relationship| UserJobPreference[UserJobPreference - Preferred Types, Locations]
    UserEntity -->|1:N Relationship| UserSkill[UserSkill - Normalized Skills]
    UserEntity -->|1:N Relationship| UserExperience[UserExperience - Employment History]
    UserEntity -->|1:N Relationship| UserEducation[UserEducation - Degrees & Universities]
    UserEntity -->|1:N Relationship| JobApplication[JobApplication - Historical Recruitment Records]
```

#### Core Invariants:
- **No Secondary Candidate Entity**: No disconnected `Candidate` table was introduced. The candidate identity is anchored to the canonical `User` entity (`Role.USER`).
- **Suspended Account Defense**: If `user.isActive() == false` or `user.isDeleted() == true`, all candidate self-service operations fail with HTTP 401 Unauthorized (`"Candidate account is suspended or inactive"`). External queries for suspended candidates return HTTP 404 Not Found to prevent account existence probing.
- **Self-Service Principal Binding**: Browser-submitted candidate IDs are never accepted as proof of ownership for self-service endpoints (`/api/v1/candidates/me/*`). Identity is extracted exclusively from `@AuthenticationPrincipal UserPrincipal userPrincipal`.

---

### 3. Profile Management Capabilities

#### 3.1 Core Fields & Supported Schemas
- **Identity & Demographics**: `firstName`, `lastName`, `fullName`, `headline`, `summary` (`aboutSummary`), `currentStatus` (`WORKING_PROFESSIONAL`, `STUDENT`, `JOB_SEEKER`).
- **Contact & Web Coordinates**: `phone`, `city`, `state`, `country`, `websiteUrl` (auto-prefixed with `https://`), `linkedinUrl`.
- **Experience Metrics**: `currentJobTitle`, `totalYearsOfExperience` (enforced non-negative).
- **Employment Preferences**: `preferredEmploymentTypes` (Full-Time, Part-Time, Contract), `preferredWorkArrangements` (Remote, Hybrid, Onsite), `preferredLocations`.

#### 3.2 Professional Experience & Education
- **Relational Entities**: Stored in `user_experiences` and `user_educations`.
- **Integrity Validations**:
  - `endDate` cannot precede `startDate` (throws `BadRequestException`).
  - `endYear` cannot precede `startYear` (throws `BadRequestException`).
  - Ownership assertion: Candidate A cannot update or delete Candidate B's experience/education (throws `AccessDeniedException`).

#### 3.3 Skills & Qualifications
- **Master Taxonomy**: Skills are normalized against the central `skills` table (`Skill`).
- **Duplicate Prevention**: Adding an already associated skill (case-insensitive check) is rejected (`"Skill already added to your profile"`).
- **Proficiency & Primary Flag**: Tracks experience years, proficiency levels (`BEGINNER`, `INTERMEDIATE`, `EXPERT`), and primary skill designations.

#### 3.4 Profile Completeness
- Backend-computed via `ProfileCompletionService.calculateProfileCompletion(candidateId)`.
- Calculates deterministic percentage based on headline, summary, location, photo, experience, education, and skills.
- Exposed via `GET /api/v1/candidates/me/completeness`.

