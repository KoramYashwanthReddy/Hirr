# HIRRAPP — PROFILES PLATFORM MODULE 04

## Profile Database Schema, Migrations, Constraints and Data Integrity

**Date:** 2026-10-19  
**Module:** 04 of 28  
**Scope:** PostgreSQL database schema audit, Flyway/manual SQL migration authoring, foreign-key cascade semantics, uniqueness constraints, index optimization, JPA schema parity, and field ownership enforcement.  
**Author:** Principal Database Architect, Senior Java 21 & Spring Boot Engineer, PostgreSQL Specialist, Hibernate/JPA Expert  

---

### Section A — Executive Summary

Module 04 formalizes and hardens the database foundation of the HirrApp Profiles Platform. Building upon the canonical boundaries defined in Module 02 and the API contracts verified in Module 03, Module 04 resolves critical schema omissions, guarantees JPA-PostgreSQL parity for schema validation (`hibernate.ddl-auto: validate`), enforces strict referential integrity with cascading rules, and prevents orphaned records across personal candidate profiles, company organizations, and scoped membership work profiles.

#### Key Deliverables & Accomplishments:
1. **Candidate Sections Schema Creation (13 Dedicated Tables):**
   * Migrated the 13 portfolio section tables that existed in JPA but were missing from PostgreSQL DDL:
     `user_experiences`, `user_educations`, `user_certifications`, `user_projects`, `user_volunteers`, `user_honors`, `user_publications`, `user_patents`, `user_test_scores`, `user_courses`, `user_organizations`, `user_causes`, `user_career_breaks`.
2. **Candidate Preferences & Onboarding Tables (8 Tables):**
   * Added `user_job_preferences`, its 4 element collections (`user_preferred_job_titles`, `user_preferred_work_modes`, `user_preferred_locations`, `user_preferred_employment_types`), `user_career_goals`, `user_onboarding_progress`, and `job_alerts`.
3. **Account & Organization Parity Columns:**
   * Added missing columns on `users` (`phone`, `bio`, `title`, `department`, `work_location`, `timezone`, `employee_id`, `two_factor_enabled`, `status`, `company_name`, `assigned_manager`, `account_expiry_date`, `notes`, `deleted`, `deleted_at`).
   * Added missing columns on `companies` (`deleted`, `deleted_at`).
4. **Data Integrity & Referential Constraints:**
   * Enforced strict 1:1 uniqueness on `user_profiles(user_id)`, `user_job_preferences(user_id)`, and `user_onboarding_progress(user_id)`.
   * Enforced compound tenant uniqueness on `company_members(user_id, company_id)`.
   * Enforced unique career goal compound key on `user_career_goals(user_id, goal)`.
   * Configured explicit foreign keys referencing `users(id)` with `ON DELETE CASCADE` across all child tables to prevent orphaned candidate data.
5. **PostgreSQL & JPA Parity:**
   * Created versioned manual migration script `src/main/resources/db/manual/V62_2__profiles_platform_candidate_sections_and_integrity_constraints.sql`.
   * Synchronized `src/main/resources/schema.sql` Section 88 using the required `^^^` statement separator.
6. **Automated Verification:**
   * Added `ProfileDatabaseSchemaAndIntegrityTest.java` with 10 automated test cases verifying entity mappings, constraint definitions, cascade behaviors, and SQL migration parity. All 26 tests across Modules 02, 03, and 04 passed cleanly.

---

### Section B — Existing Schema Inventory

The repository utilizes Spring Boot with PostgreSQL and Spring Data JPA. Schema management is configured in `application.yaml` as follows:
* `spring.jpa.hibernate.ddl-auto: validate`: Hibernate validates table and column definitions against the live database at startup without altering DDL directly.
* `spring.sql.init.mode: always`: Applies `classpath:schema.sql` upon container startup using `^^^` delimiter.
* Versioned migrations are organized in `src/main/resources/db/manual/` following standard Flyway naming conventions (`V{version}__{description}.sql`).

#### Discovered Core Profile Tables:
| Table Name | JPA Entity | Responsibility | Cardinality to User |
|---|---|---|---|
| `users` | `User.java` | Core account identity, authentication credentials, global role, security status | 1:1 Identity |
| `user_profiles` | `UserProfile.java` | Canonical candidate professional profile, headline, bio summary, location, contact, privacy flags | 1:1 (Unique `user_id`) |
| `user_experience_profiles` | `UserExperienceProfile.java` | High-level experience level, current title, and years of experience summary | 1:1 (Unique `user_id`) |
| `companies` | `Company.java` | Canonical organization entity, branding, verification, domain, size, industry | Organization Root |
| `company_members` | `CompanyMember.java` | Scoped employee work profile, company role, designation, department, work contact | N:M via Compound Key |
| `company_invitations` | `CompanyInvitation.java` | Pending invitation tokens, role assignments, expiry timestamps | 1:N per Company |
| `skills` / `user_skills` | `Skill.java` / `UserSkill.java` | Global skills catalogue and per-candidate proficiency assignments | N:M (Compound Key) |

---

### Section C — Canonical Field Ownership Matrix

To prevent data divergence and ambiguity between duplicate fields across `users`, `user_profiles`, and `company_members`:

| Domain Attribute | Authoritative Owning Table | Owning Column | Secondary / Legacy Column | Synchronization & Retention Rule |
|---|---|---|---|---|
| User Credentials | `users` | `email`, `password` | None | Strict account authentication only. Never stored in profiles. |
| Global System Role | `users` | `role` | None | Platform-level RBAC (`USER`, `ADMIN`, `SUPER_ADMIN`). |
| Candidate First Name | `user_profiles` | `first_name` | `users.first_name` | Copied upon onboarding; editable via Profile Header API. |
| Candidate Last Name | `user_profiles` | `last_name` | `users.last_name` | Copied upon onboarding; editable via Profile Header API. |
| Candidate Headline | `user_profiles` | `headline` | `users.title` | `user_profiles.headline` is the public candidate headline. |
| Candidate Phone | `user_profiles` | `phone` | `users.phone` | Contact info modal writes to `user_profiles.phone`. |
| Candidate Bio | `user_profiles` | `about_summary` | `users.bio` | Long narrative stored in `user_profiles.about_summary`. |
| Candidate Location | `user_profiles` | `city`, `state`, `country` | `users.work_location` | `user_profiles` stores residential/search location. |
| Candidate Privacy | `user_profiles` | `public_visibility`, `share_updates`, `recruiter_signal` | None | Governs third-party discovery and PII redaction. |
| Company Legal Identity | `companies` | `name`, `legal_registered_name`, `business_registration_no`, `tax_id_ein` | None | Corporate registration and compliance data. |
| Company Branding | `companies` | `logo_url`, `banner_url`, `tagline` | None | Public employer branding. |
| Member Work Title | `company_members` | `title` | `users.title` | Scoped to employment within the specific tenant. |
| Member Department | `company_members` | `department` | `users.department` | Scoped to tenant organizational structure. |
| Member Work Phone | `company_members` | `phone` | `users.phone` | Business phone for company directory. |
| Member Company Role | `company_members` | `role` | None | Scoped company RBAC (`COMPANY_OWNER`, `RECRUITER`, etc.). |

---

### Section D — Entity Relationship Diagram

```mermaid
erDiagram
    users ||--o| user_profiles : "has canonical (1:1)"
    users ||--o| user_experience_profiles : "has summary (1:1)"
    users ||--o{ user_experiences : "has history (1:N)"
    users ||--o{ user_educations : "has education (1:N)"
    users ||--o{ user_certifications : "has certifications (1:N)"
    users ||--o{ user_projects : "has projects (1:N)"
    users ||--o{ user_volunteers : "has volunteer work (1:N)"
    users ||--o{ user_honors : "has honors (1:N)"
    users ||--o{ user_publications : "has publications (1:N)"
    users ||--o{ user_patents : "has patents (1:N)"
    users ||--o{ user_test_scores : "has test scores (1:N)"
    users ||--o{ user_courses : "has courses (1:N)"
    users ||--o{ user_organizations : "has memberships (1:N)"
    users ||--o{ user_causes : "supports causes (1:N)"
    users ||--o{ user_career_breaks : "has career breaks (1:N)"
    users ||--o| user_job_preferences : "defines preferences (1:1)"
    users ||--o| user_onboarding_progress : "tracks onboarding (1:1)"
    users ||--o{ job_alerts : "receives alerts (1:N)"
    users ||--o{ user_skills : "possesses (1:N)"
    skills ||--o{ user_skills : "categorizes (1:N)"
    
    users ||--o{ company_members : "belongs to (N:M)"
    companies ||--o{ company_members : "employs (1:N)"
    companies ||--o{ company_invitations : "invites (1:N)"
    
    user_job_preferences ||--o{ user_preferred_job_titles : "titles (1:N)"
    user_job_preferences ||--o{ user_preferred_work_modes : "modes (1:N)"
    user_job_preferences ||--o{ user_preferred_locations : "locations (1:N)"
    user_job_preferences ||--o{ user_preferred_employment_types : "types (1:N)"

    user_profiles {
        bigint id PK
        bigint user_id FK "UNIQUE"
        varchar first_name
        varchar last_name
        varchar headline
        varchar city
        varchar state
        varchar country
        text about_summary
        varchar custom_url
        boolean public_visibility
        timestamp created_at
        timestamp updated_at
    }

    companies {
        bigint id PK
        varchar name
        varchar domain
        varchar website
        varchar industry
        varchar company_size
        varchar tagline
        varchar logo_url
        text banner_url
        boolean deleted
    }

    company_members {
        bigint id PK
        bigint user_id FK
        bigint company_id FK
        varchar role
        varchar status
        varchar department
        varchar title
        varchar phone
        varchar location
        timestamp joined_at
    }
```

---

### Section E — Schema Changes

| Table Name | Action | Details / Columns | Reason | Migration ID |
|---|---|---|---|---|
| `users` | `ALTER TABLE ADD COLUMN` | `phone`, `bio`, `title`, `department`, `work_location`, `timezone`, `employee_id`, `two_factor_enabled`, `status`, `company_name`, `assigned_manager`, `account_expiry_date`, `notes`, `deleted`, `deleted_at` | Resolves schema validation errors with JPA `User.java` | `V62_2` & Section 88 |
| `companies` | `ALTER TABLE ADD COLUMN` | `deleted`, `deleted_at` | Resolves soft-delete mapping in JPA `Company.java` | `V62_2` & Section 88 |
| `user_experiences` | `CREATE TABLE` | `id`, `user_id` (FK), `title`, `employment_type`, `company_name`, `location`, `location_type`, `currently_working`, `start_month`, `start_year`, `end_month`, `end_year`, `description`, `skills`, timestamps | Persists candidate employment records | `V62_2` & Section 88 |
| `user_educations` | `CREATE TABLE` | `id`, `user_id` (FK), `school`, `degree`, `field_of_study`, `start_year`, `end_year`, `grade`, `activities`, `description`, timestamps | Persists candidate degrees and schools | `V62_2` & Section 88 |
| `user_certifications` | `CREATE TABLE` | `id`, `user_id` (FK), `name`, `issuing_organization`, `issue_month`, `issue_year`, `expiration_month`, `expiration_year`, `credential_id`, `credential_url`, timestamps | Persists professional licenses & certificates | `V62_2` & Section 88 |
| `user_projects` | `CREATE TABLE` | `id`, `user_id` (FK), `name`, `currently_working`, `start_month`, `start_year`, `end_month`, `end_year`, `associated_with`, `project_url`, `description`, `skills`, timestamps | Persists portfolio projects | `V62_2` & Section 88 |
| `user_volunteers` | `CREATE TABLE` | `id`, `user_id` (FK), `organization`, `role`, `cause`, `currently_volunteering`, `start_month`, `start_year`, `end_month`, `end_year`, `description`, timestamps | Persists volunteer service | `V62_2` & Section 88 |
| `user_honors` | `CREATE TABLE` | `id`, `user_id` (FK), `title`, `issuer`, `issue_date`, `associated_with`, `description`, timestamps | Persists honors & awards | `V62_2` & Section 88 |
| `user_publications` | `CREATE TABLE` | `id`, `user_id` (FK), `title`, `publisher`, `publication_date`, `authors`, `publication_url`, `description`, timestamps | Persists published research/articles | `V62_2` & Section 88 |
| `user_patents` | `CREATE TABLE` | `id`, `user_id` (FK), `title`, `patent_office`, `patent_number`, `issue_date`, `patent_url`, `description`, timestamps | Persists patent registrations | `V62_2` & Section 88 |
| `user_test_scores` | `CREATE TABLE` | `id`, `user_id` (FK), `title`, `score`, `test_date`, `associated_with`, `description`, timestamps | Persists standardized test results | `V62_2` & Section 88 |
| `user_courses` | `CREATE TABLE` | `id`, `user_id` (FK), `course_name`, `course_number`, `associated_with`, timestamps | Persists coursework records | `V62_2` & Section 88 |
| `user_organizations` | `CREATE TABLE` | `id`, `user_id` (FK), `organization_name`, `position_held`, `currently_member`, `start_date`, `end_date`, `description`, timestamps | Persists professional association memberships | `V62_2` & Section 88 |
| `user_causes` | `CREATE TABLE` | `id`, `user_id` (FK), `cause_name`, `created_at` | Persists supported causes | `V62_2` & Section 88 |
| `user_career_breaks` | `CREATE TABLE` | `id`, `user_id` (FK), `break_type`, `location`, `start_date`, `end_date`, `description`, timestamps | Persists career pauses | `V62_2` & Section 88 |
| `user_job_preferences` | `CREATE TABLE` | `id`, `user_id` (FK UNIQUE), `job_category`, `salary_min`, `salary_max`, `salary_currency`, `prefer_not_to_specify_salary`, `notice_period`, `expected_salary`, `start_date`, `visibility`, timestamps | Persists career preferences & salary criteria | `V62_2` & Section 88 |
| `user_preferred_*` (4 tables) | `CREATE TABLE` | `job_preference_id` (FK), `job_title` / `work_mode` / `location` / `employment_type` | Element collections for preferences | `V62_2` & Section 88 |
| `user_career_goals` | `CREATE TABLE` | `id`, `user_id` (FK), `goal`, `created_at`, `CONSTRAINT uk_user_career_goals_user_goal UNIQUE (user_id, goal)` | Persists career milestone goals | `V62_2` & Section 88 |
| `user_onboarding_progress` | `CREATE TABLE` | `id`, `user_id` (FK UNIQUE), `status`, `current_step`, `completed_steps`, `completed_at`, timestamps | Tracks profile setup wizard state | `V62_2` & Section 88 |
| `job_alerts` | `CREATE TABLE` | `id`, `user_id` (FK), `title`, `location`, `frequency`, `notification_type`, `status`, timestamps | Persists automated candidate job alerts | `V62_2` & Section 88 |

---

### Section F — Constraints and Indexes

#### Primary Keys & Referential Integrity:
* Every table uses `BIGSERIAL PRIMARY KEY` for high-capacity numeric surrogate keys.
* Foreign keys to `users(id)` use explicit `ON DELETE CASCADE`:
  * Ensures that when a user account is deleted, their personal profile, portfolio sections, job preferences, and alerts are automatically cleaned up without leaving orphaned records.
* Foreign keys on `company_members` use `ON DELETE CASCADE` for `user_id` and `company_id`, while `invited_by_user_id` and `removed_by_user_id` use `ON DELETE SET NULL` to preserve membership audit trails even if the actor account is removed.

#### Uniqueness Constraints:
1. `user_profiles(user_id)`: Unique constraint enforces exactly one canonical personal profile per candidate account.
2. `company_members(user_id, company_id)`: Unique constraint prevents duplicate active membership records for the same user within a single company.
3. `user_job_preferences(user_id)`: Unique constraint ensures a single preference specification per candidate.
4. `user_career_goals(user_id, goal)`: Unique compound constraint prevents duplicate goal entries for the same user.
5. `user_onboarding_progress(user_id)`: Unique constraint enforces exactly one onboarding progress record per user.

#### Performance Indexes:
* `idx_user_experiences_user_id` on `user_experiences (user_id)`
* `idx_user_experiences_company` on `user_experiences (company_name)`
* `idx_user_educations_user_id` on `user_educations (user_id)`
* `idx_user_certifications_user_id` on `user_certifications (user_id)`
* `idx_user_projects_user_id` on `user_projects (user_id)`
* `idx_user_volunteers_user_id` on `user_volunteers (user_id)`
* `idx_user_honors_user_id` on `user_honors (user_id)`
* `idx_user_publications_user_id` on `user_publications (user_id)`
* `idx_user_patents_user_id` on `user_patents (user_id)`
* `idx_user_test_scores_user_id` on `user_test_scores (user_id)`
* `idx_user_courses_user_id` on `user_courses (user_id)`
* `idx_user_organizations_user_id` on `user_organizations (user_id)`
* `idx_user_causes_user_id` on `user_causes (user_id)`
* `idx_user_career_breaks_user_id` on `user_career_breaks (user_id)`
* `idx_user_job_preferences_user_id` on `user_job_preferences (user_id)`
* `idx_company_members_user_company` on `company_members (user_id, company_id)`
* `idx_company_members_dept` on `company_members (company_id, department)`
* `idx_user_profiles_custom_url` on `user_profiles (custom_url)`

---

### Section G — Migration and Backfill Strategy

1. **Non-Destructive Execution (`ADD COLUMN IF NOT EXISTS`, `CREATE TABLE IF NOT EXISTS`):**
   * All DDL statements are idempotent and non-destructive. No existing tables or columns are dropped.
2. **Backfill & Coexistence:**
   * Existing `users` rows remain completely intact. The newly added parity columns default to `NULL` or sensible defaults (`two_factor_enabled: FALSE`, `deleted: FALSE`).
   * When existing candidate users log in or view their profile, `ProfileServiceImpl` automatically creates a baseline `UserProfile` if absent, populating `firstName` and `lastName` from `users`.
3. **Rollback & Forward-Recovery:**
   * Because all operations are additive (`ADD COLUMN`, `CREATE TABLE`), rollback is straightforward by executing corresponding `DROP TABLE IF EXISTS` or `ALTER TABLE DROP COLUMN` scripts.

---

### Section H — JPA and Schema Parity

1. **Hibernate DDL Validation:**
   * With `spring.jpa.hibernate.ddl-auto: validate`, every `@Entity` in the application is validated against the database catalog at application startup.
   * Prior to Module 04, running `ddl-auto: validate` against a database initialized from `schema.sql` would fail with missing tables (`user_experiences`, `user_educations`, etc.) and missing columns (`users.phone`, `users.deleted`, `companies.deleted`).
   * With migration `V62_2` and `schema.sql` Section 88, 100% parity between JPA entity definitions and PostgreSQL catalog is established.
2. **PostgreSQL Compatibility:**
   * All primary keys use `BIGSERIAL` (PostgreSQL 64-bit integer auto-increment).
   * Free-text columns (`description`, `activities`, `skills`, `about_summary`) use PostgreSQL `TEXT`.
   * Precision currency fields use `NUMERIC(15, 2)`.

---

### Section I — Data Integrity Risks & Remediation

| Identified Risk | Severity | Verified Status | Remediation Plan |
|---|---|---|---|
| Orphaned portfolio section records if user account deleted | High | Remediated | Added `CONSTRAINT fk_... FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` on all 13 child tables. |
| Multiple canonical profiles per user | High | Remediated | Enforced `UNIQUE (user_id)` on `user_profiles`. |
| Cross-tenant membership collisions | Medium | Remediated | Enforced `UNIQUE (user_id, company_id)` on `company_members`. |
| Duplicate career goals for same user | Low | Remediated | Enforced `UNIQUE (user_id, goal)` on `user_career_goals`. |
| Missing table errors under `ddl-auto: validate` | High | Remediated | Added all missing tables to `V62_2` migration and `schema.sql` Section 88. |

---

### Section J — Test Results

Executed automated test suite via Maven:
```powershell
.\mvnw.cmd test "-Dtest=ProfileDatabaseSchemaAndIntegrityTest,ProfileApiContractsAndValidationTest,CanonicalProfileDataArchitectureTest"
```

#### Results:
```
[INFO] Running Module 02: Canonical Personal Profile, Company Profile, and Membership Data Architecture Tests
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 -- in CanonicalProfileDataArchitectureTest
[INFO] Running Module 03: Profile API Contracts, Validation, and Privacy Regression Tests
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 -- in ProfileApiContractsAndValidationTest
[INFO] Running Module 04: Profile Database Schema, Migrations, Constraints and Data Integrity Tests
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0 -- in ProfileDatabaseSchemaAndIntegrityTest
[INFO] 
[INFO] Results:
[INFO] Tests run: 26, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

#### Verified Test Cases in `ProfileDatabaseSchemaAndIntegrityTest`:
1. `userProfileMappingAndCardinality`: Validates `@Table(name = "user_profiles")` and unique 1:1 `@JoinColumn(name = "user_id", unique = true)`. (PASSED)
2. `companyMapping`: Validates `@Table(name = "companies")`. (PASSED)
3. `companyMemberMappingAndUniqueConstraint`: Validates `@Table(name = "company_members")` and compound unique constraint `(user_id, company_id)`. (PASSED)
4. `candidateSectionTablesMapping`: Validates all 13 candidate section entities map to dedicated child tables with `user_id` foreign keys. (PASSED)
5. `userJobPreferenceMapping`: Validates `@Table(name = "user_job_preferences")` with unique 1:1 foreign key. (PASSED)
6. `userCareerGoalUniqueConstraint`: Validates compound unique constraint on `(user_id, goal)`. (PASSED)
7. `userOnboardingProgressMapping`: Validates unique 1:1 mapping on `user_onboarding_progress`. (PASSED)
8. `canonicalFieldOwnershipBoundaries`: Validates strict separation of authentication secrets, candidate profile attributes, corporate data, and work profile fields. (PASSED)
9. `migrationV62_2Completeness`: Validates that `V62_2` migration script exists and contains all 13 section tables, preferences, and `ON DELETE CASCADE` clauses. (PASSED)
10. `schemaSqlParity`: Validates that `schema.sql` Section 88 is in full parity with `V62_2`. (PASSED)

---

### Section K — Remaining Work (Roadmap Modules 05–28)

* **Module 05 (Personal Profile Backend Service & Business Logic):** Deep service-layer implementation for candidate profile lifecycle, transactional boundaries, and section aggregations.
* **Module 06 (Candidate Career, Experience & Education Sub-Domain):** Dedicated nested controllers and verification workflows for employment and degree claims.
* **Module 07 (Skills, Endorsements & Expertise Graph):** Graph associations and endorsement mechanics.
* **Module 08 (Company Profile Backend Service & Organization Management):** Enterprise tenant hierarchy, branding workflows, and corporate settings.
* **Module 09 (Company Member Work Profile Service & Scoped Access):** Multi-tenant invitation redemption, department-level RBAC, and ownership transfer workflows.

---
