# HIRRAPP — PROFILES PLATFORM MODULE 02

# CANONICAL PERSONAL PROFILE, COMPANY PROFILE AND MEMBERSHIP DATA ARCHITECTURE

**Date:** 2026-10-19  
**Module:** 02 of 28  
**Scope:** Canonical data ownership, domain architecture, entity relationships, schema migrations, field matrices, and domain invariants.  
**Author:** Principal Software Architect, Senior Java 21 / Spring Boot Engineer, PostgreSQL Database Architect  

---

## 1. CURRENT ARCHITECTURE DISCOVERED

During the comprehensive audit executed in Module 01 and deepened in Module 02, the following existing architecture was verified:

1. **Account Identity (`User.java` / `users` table):**
   - Authoritative for internal user identifier (`id`), authentication credentials (`password`), account status (`active`), login identifier (`email`), and global platform role (`role`: `USER`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `ADMIN`, `SUPER_ADMIN`).
   - Conflation risk discovered: `User` entity previously lacked an explicit bidirectional `@OneToOne` reference to `UserProfile`, while containing redundant name/headline fields that drifted during profile updates.

2. **Personal Candidate Profile (`UserProfile.java` / `user_profiles` table):**
   - Authoritative for personal candidate information: full name display (`firstName`, `lastName`, `additionalName`), headline (`headline`), pronouns (`pronouns`), personal about narrative (`aboutSummary`), location (`country`, `state`, `city`), personal contact details (`phone`, `phoneType`, `websiteUrl`, `websiteType`, `instantMessaging`, `birthdayMonth`, `birthdayDay`), profile media (`profilePhotoUrl`, `coverPhotoUrl`), vanity URL (`customUrl`), and privacy flags (`publicVisibility`, `shareUpdates`, `recruiterSignal`).
   - Defect discovered: 16 columns present in `UserProfile.java` were omitted from baseline `schema.sql`, causing risk of startup schema validation failures under `ddl-auto: validate`.

3. **Canonical Company Organization (`Company.java` / `companies` table):**
   - Authoritative for the enterprise tenant organization itself: legal identity (`legalRegisteredName`, `businessRegistrationNo`, `taxIdEin`), brand identity (`name`, `domain`, `tagline`, `logoUrl`, `bannerUrl`), industry and size (`industry`, `companySize`, `companyType`, `foundedYear`), headquarters and contact (`address`, `city`, `state`, `country`, `phone`, `email`), social media references (`socialLinkedin`, `socialTwitter`, `socialGithub`, `socialInstagram`, `socialYoutube`), and verification / risk state (`verificationStatus`, `verification`, `riskScore`, `riskLevel`).
   - Defect discovered: `Company.java` was missing fields (`tagline`, `bannerUrl`, `socialInstagram`, `socialYoutube`) that the frontend company profile form already submitted, and `CompanyManagementController.updateCompanyProfile` silently discarded 18 fields.

4. **Company-Specific Member Work Profile (`CompanyMember.java` / `company_members` table):**
   - Authoritative for a specific user-company relationship: company-scoped role (`role`: `CompanyRole`), membership lifecycle (`status`: `CompanyMemberStatus`), workplace job title (`title`), department (`department`), workplace phone (`phone`), work office location (`location`), time zone (`timeZone`), internal work bio (`about`), workplace permissions and access level (`accessType`, `permissions`), emergency contacts (`emergencyContactName`, `emergencyContactPhone`, `emergencyContactRelation`), and audit timestamps (`joinedAt`, `lastActive`, `removedAt`, `removedBy`).
   - Enforces unique pair constraint: `uk_company_members_user_company UNIQUE (user_id, company_id)`.

---

## 2. CANONICAL DOMAIN ENTITY DEFINITIONS

### 2.1 Canonical Personal Profile
The canonical personal profile represents the user's universal professional identity across the platform, independent of any company affiliations:
- **Cardinality:** Exactly 1 `UserProfile` per `User` (`@OneToOne(mappedBy = "user")`).
- **Lifecycle:** Created upon account registration or initial onboarding; retained across multiple company join/leave events.
- **Invariance:** Modifying a company work title, department, or office location never mutates the user's personal headline or contact information.

### 2.2 Canonical Company Organization Profile
The canonical company profile represents the enterprise organization as a distinct legal and operational entity:
- **Cardinality:** Exactly 1 `Company` per organization tenant.
- **Ownership:** Controlled exclusively by users holding the `COMPANY_OWNER` or `COMPANY_ADMIN` role within that organization's active membership.
- **Invariance:** Company brand attributes (tagline, banner, legal registration, corporate headquarters) belong strictly to `Company`, never stored per member.

### 2.3 Company-Specific Work Profile (Membership)
The company work profile represents the contextual professional role and workspace parameters of an individual within an organization:
- **Cardinality:** 0 to N `CompanyMember` records per `User` (one per distinct company).
- **Scope:** Completely isolated to the specific `(user_id, company_id)` pairing.
- **Invariance:** A user can simultaneously be a `COMPANY_OWNER` with title "VP Engineering" at Company A and an `INTERVIEWER` with title "Technical Advisor" at Company B. Updating Company A's title has zero effect on Company B.

---

## 3. ENTITY RELATIONSHIP DIAGRAM

```mermaid
erDiagram
    users ||--o| user_profiles : "has canonical (1:1)"
    users ||--o{ company_members : "belongs to (1:N)"
    companies ||--o{ company_members : "employs (1:N)"
    users ||--o{ user_experiences : "has career records (1:N)"
    users ||--o{ user_educations : "has degrees (1:N)"
    users ||--o{ user_skills : "holds skills (1:N)"
    users ||--o{ user_certifications : "holds certificates (1:N)"
    users ||--o{ user_resumes : "owns resumes (1:N)"
    companies ||--o| billing_subscriptions : "subscribes (1:1)"

    users {
        bigint id PK
        varchar email UK
        varchar password "restricted"
        varchar role "global platform role"
        boolean active
        timestamp created_at
    }

    user_profiles {
        bigint id PK
        bigint user_id FK,UK
        varchar headline "personal professional headline"
        text about_summary "personal candidate narrative"
        varchar country
        varchar state
        varchar city
        varchar phone "personal candidate contact"
        text profile_photo_url
        text cover_photo_url
        varchar custom_url UK
        boolean public_visibility
        boolean share_updates
        boolean recruiter_signal
    }

    companies {
        bigint id PK
        varchar name "display name"
        varchar legal_registered_name "legal identity"
        varchar domain UK
        varchar tagline "organization branding"
        text logo_url
        text banner_url
        varchar industry
        varchar company_size
        varchar address
        varchar verification_status
    }

    company_members {
        bigint id PK
        bigint user_id FK
        bigint company_id FK
        varchar role "company-scoped role"
        varchar status "membership status"
        varchar title "company-specific job title"
        varchar department "company-specific department"
        varchar phone "company-specific work phone"
        varchar location "company-specific office location"
        varchar time_zone
        text permissions
    }
```

---

## 4. FIELD OWNERSHIP MATRIX

| Field Category | Canonical Owner | Entity Field | Update Authority | Visibility Classification |
|---|---|---|---|---|
| Authentication Credentials | `User` | `password` | Owner via auth workflow | Restricted (never serialized) |
| Account Status | `User` | `active`, `role` | Admin / Auth lifecycle | Restricted |
| Personal Headline | `UserProfile` | `headline` | Profile Owner (`/api/profile/header-intro`) | Configurable (`publicVisibility`) |
| Personal Biography | `UserProfile` | `aboutSummary` | Profile Owner (`/api/profile/about`) | Configurable (`publicVisibility`) |
| Personal Contact (Phone, IM) | `UserProfile` | `phone`, `instantMessaging` | Profile Owner (`/api/profile/contact-info`) | Configurable / Restricted |
| Personal Vanity Slug | `UserProfile` | `customUrl` | Profile Owner (`/api/profile/custom-url`) | Public |
| Candidate Privacy Flags | `UserProfile` | `publicVisibility`, `recruiterSignal` | Profile Owner (`/api/profile/preferences`) | Restricted to Owner |
| Personal Media (Avatar, Cover) | `UserProfile` | `profilePhotoUrl`, `coverPhotoUrl` | Profile Owner (`/api/profile/photo`) | Public |
| Experience & Education | `UserExperience`, `UserEducation` | Child entities | Profile Owner | Configurable |
| Company Legal Identity | `Company` | `legalRegisteredName`, `taxIdEin` | `COMPANY_OWNER`, `SUPER_ADMIN` | Privileged Administrative |
| Company Brand Identity | `Company` | `name`, `tagline`, `logoUrl`, `bannerUrl` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Publicly Displayable |
| Company Social Channels | `Company` | `socialLinkedin`, `socialTwitter`, `socialInstagram`, `socialYoutube` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Publicly Displayable |
| Company Verification State | `Company` | `verificationStatus`, `riskScore` | Verification Workflow / SuperAdmin | Privileged / Read-Only to tenant |
| Company Membership Role | `CompanyMember` | `role` (`CompanyRole`) | `COMPANY_OWNER`, `COMPANY_ADMIN` | Authenticated Members |
| Company-Specific Job Title | `CompanyMember` | `title` | Member or `COMPANY_ADMIN` | Organization Members & Applicants |
| Company-Specific Department | `CompanyMember` | `department` | Member or `COMPANY_ADMIN` | Organization Members |
| Company-Specific Work Phone | `CompanyMember` | `phone` | Member or `COMPANY_ADMIN` | Organization Members |
| Company Membership Status | `CompanyMember` | `status` (`CompanyMemberStatus`) | `COMPANY_OWNER`, `COMPANY_ADMIN` | Organization Administration |

---

## 5. EXISTING ENTITIES REUSED AND MODIFIED

### 5.1 Reused Without Modification
- `UserExperience.java` (`user_experiences`): Preserved for candidate career timeline.
- `UserEducation.java` (`user_educations`): Preserved for academic degrees.
- `UserSkill.java` & `Skill.java`: Preserved for candidate technical competencies.
- `UserResume.java` & `UserDocument.java`: Preserved for CVs and legal portfolio documents.
- `Subscription.java` & billing entities: Completely decoupled from profile data; zero regression risk.

### 5.2 Entities Modified
1. **`com/hyrrapp/modules/superadmin/entity/Company.java`:**
   - Added canonical organization fields:
     - `@Column(name = "tagline", length = 500) private String tagline;`
     - `@Column(name = "banner_url", columnDefinition = "TEXT") private String bannerUrl;`
     - `@Column(name = "social_instagram") private String socialInstagram;`
     - `@Column(name = "social_youtube") private String socialYoutube;`
2. **`com/hyrrapp/modules/auth/entity/User.java`:**
   - Added explicit bidirectional `@OneToOne` mapping to `UserProfile`:
     ```java
     @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
     private com.hyrrapp.modules.user.entity.UserProfile userProfile;
     ```
3. **`com/hyrrapp/modules/company/controller/CompanyManagementController.java`:**
   - Modified `getCompanyProfile` to surface `tagline`, `bannerUrl`, `socialInstagram`, and `socialYoutube` from `Company`.
   - Modified `updateCompanyProfile` to persist all 18 organization attributes (`legalRegisteredName`, `tagline`, `foundedYear`, `companyType`, `address`, `socialInstagram`, `socialYoutube`, `logoUrl`, `bannerUrl`, etc.) rather than silently dropping them.

### 5.3 New Entities
- None. All required canonical domain boundaries were cleanly established by reusing and completing existing entities, obeying the constraint to avoid unnecessary duplicate models.

---

## 6. DATABASE SCHEMA CHANGES AND MIGRATIONS

### 6.1 Migration Script Created
- **File:** `src/main/resources/db/manual/V62_1__canonical_profile_and_company_data_architecture.sql`
- **Sequencing:** Follows `V61_4__financial_reconciliation_and_exception_queue.sql`.
- **Operations:**
  - `ALTER TABLE companies ADD COLUMN IF NOT EXISTS tagline VARCHAR(255);`
  - `ALTER TABLE companies ADD COLUMN IF NOT EXISTS logo_url VARCHAR(255);`
  - `ALTER TABLE companies ADD COLUMN IF NOT EXISTS banner_url VARCHAR(255);`
  - `ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_instagram VARCHAR(255);`
  - `ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_youtube VARCHAR(255);`
  - Adds 20 work-profile columns to `company_members` (`department`, `title`, `phone`, `location`, `time_zone`, `about`, `access_type`, `permissions`, `linkedin_url`, `twitter_url`, `github_url`, `website_url`, `experience`, `skills`, `emergency_contact_name`, `emergency_contact_phone`, `emergency_contact_relation`, `last_active`, `removed_at`, `removed_by_user_id`).
  - Adds 16 candidate-profile columns to `user_profiles` (`additional_name`, `pronouns`, `industry`, `current_position`, `about_summary`, `custom_url`, `public_visibility`, `share_updates`, `recruiter_signal`, `website_url`, `website_type`, `instant_messaging`, `birthday_month`, `birthday_day`, `phone_type`, `cover_photo_url`).
  - Creates unique index `idx_company_members_user_company` and performance indexes `idx_company_members_dept` and `idx_user_profiles_custom_url`.

### 6.2 Schema Master File Updated
- **File:** `src/main/resources/schema.sql`
- **Section Added:** Section 87 (`SECTION 87: PROFILES PLATFORM MODULE 02 - CANONICAL DATA ARCHITECTURE`).
- **Delimiter:** Follows the mandated `^^^` batch delimiter.

---

## 7. DOMAIN INVARIANTS AND SECURITY BOUNDARIES

1. **One User, One Canonical Personal Profile:**
   - Enforced by `UNIQUE (user_id)` constraint on `user_profiles`.
   - Prevented multiple personal identities for a single authenticated account.
2. **Distinct Multi-Company Membership Work Profiles:**
   - Enforced by `UNIQUE (user_id, company_id)` constraint on `company_members`.
   - Updating Company A work profile never cascades or mutates Company B work profile or `UserProfile`.
3. **Strict Separation of Global and Company-Scoped Roles:**
   - Global `Role` on `User` is isolated from `CompanyRole` on `CompanyMember`. A `USER` role account can be a `COMPANY_OWNER` in their company without escalating global platform privileges to `SUPER_ADMIN`.
4. **Ownership Immutability:**
   - A client cannot reassign profile or company ownership by submitting a foreign `userId` or `companyId` in request bodies. Identity is strictly derived from the authenticated `SecurityContextHolder`.

---

## 8. TESTS EXECUTED AND RESULTS

- **Test Suite:** `src/test/java/com/hyrrapp/modules/profile/CanonicalProfileDataArchitectureTest.java`
- **Test Scenarios Verified:**
  1. `userHasSingleCanonicalPersonalProfile`: Validates 1:1 user-profile relationship and field fidelity.
  2. `userCanBelongToMultipleCompanies`: Validates user participating in multiple companies with distinct scoped roles (`COMPANY_OWNER` vs `HIRING_MANAGER`).
  3. `updatingCompanyWorkProfileDoesNotOverwriteOtherCompanyOrPersonalProfile`: Validates strict isolation across memberships and personal profile.
  4. `companyOrganizationIdentityRemainsDistinctFromMemberIdentity`: Validates branding and organization attributes belong to `Company`.
  5. `globalRoleIsDistinctFromCompanyScopedRole`: Validates privilege isolation between global platform roles and company-scoped roles.
  6. `membershipLifecycleStatusDoesNotCorruptPersonalProfile`: Validates member deactivation does not affect user account or personal profile.
  7. `bidirectionalMappingMaintainsReferentialIntegrity`: Validates bidirectional `@OneToOne` between `User` and `UserProfile`.

---

## 9. DEPENDENCIES AND HANDOFF FOR MODULES 03–28

- **Module 03 (Personal Profile Contract & Complete DTO Implementation):**
  - Will implement the comprehensive request/response DTOs based on the canonical field boundaries defined in Module 02.
  - Will resolve the PII overexposure in `/api/profile/view/{userId}` using `UserProfile.publicVisibility`.
- **Module 04 (Company Organization Profile Contract & Validation):**
  - Will consume the 18 persisted fields in `Company` and formalize validation annotations.
- **Module 05 (Company Member Work Profile Service & Scoped Access):**
  - Will implement the membership-scoped retrieval and update APIs leveraging `CompanyMember` work profile fields.
