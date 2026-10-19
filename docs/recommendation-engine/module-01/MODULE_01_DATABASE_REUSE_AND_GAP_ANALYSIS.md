# MODULE 01 — HIRRAPP RECOMMENDATION ENGINE DATABASE REUSE & GAP ANALYSIS

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 01 — Recommendation Engine Architecture & Existing Codebase Audit  
**Status:** COMPLETE (Audited & Verified)  
**Author:** Database Architect & Data Engineering Review  
**Date:** October 2026  

---

## 1. Overview & Persistence Philosophy

The HirrApp Recommendation Engine relies on a robust relational persistence layer in PostgreSQL 15+, supplemented by high-speed Redis caching. In accordance with enterprise architectural standards and the strict constraints of Module 01:
* **No premature schema migrations** are introduced in Module 01.
* Existing tables, relationships, and indexes are reused to their fullest extent.
* All identified schema gaps, missing tables, and optimization indexes are audited, cataloged, and scheduled for subsequent implementation modules.

---

## 2. Existing Relational Schema Reuse Inventory

The following core entities and tables directly supply input signals to the Recommendation Engine:

```mermaid
erDiagram
    USERS ||--o{ USER_PROFILES : "has profile"
    USERS ||--o{ USER_SKILLS : "holds"
    USERS ||--o{ USER_JOB_PREFERENCES : "configures"
    USERS ||--o{ JOB_APPLICATIONS : "submits"
    SKILLS ||--o{ USER_SKILLS : "cataloged in"
    COMPANIES ||--o{ JOB_POSTINGS : "publishes"
    COMPANIES ||--o{ COMPANY_MEMBERS : "employs"
    USERS ||--o{ COMPANY_MEMBERS : "joined as"
    USERS ||--o{ FOLLOWS : "follows"
    USERS ||--o{ BLOCKS : "blocks"
    JOB_POSTINGS ||--o{ JOB_APPLICATIONS : "receives"
```

### 2.1 Table Data Dictionary & Reusability Assessment

| Table Name in `schema.sql` | Mapped Java Entity | Existing Signals for Recommendations | Reuse Status |
| :--- | :--- | :--- | :--- |
| `users` | [User.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/entity/User.java) | Identity, name, email, global role, active status, creation timestamp. | **Direct Reuse** |
| `user_profiles` | [UserProfile.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserProfile.java) | Headline, industry, location, bio, profile photo, `public_visibility` (privacy flag). | **Direct Reuse** |
| `skills` | [Skill.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/Skill.java) | Standardized skill name, category, normalized taxonomy. | **Direct Reuse** |
| `user_skills` | [UserSkill.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserSkill.java) | Primary skills (`is_primary`), user-skill mapping with unique constraint `uk_user_skills_user_skill`. | **Direct Reuse** |
| `user_job_preferences` | [UserJobPreference.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserJobPreference.java) | Target job category, salary bounds (`salary_min`, `salary_max`, `salary_currency`), salary privacy. | **Direct Reuse** (Columns need alignment) |
| `user_preferred_job_titles` | `@ElementCollection desiredJobTitles` | Multi-valued desired job titles for the candidate. | **Direct Reuse** |
| `user_preferred_work_modes` | `@ElementCollection workModes` | Remote, Hybrid, Onsite preference set. | **Direct Reuse** |
| `user_preferred_locations` | `@ElementCollection preferredLocations` | Geographies and metropolitan target markets. | **Direct Reuse** |
| `user_preferred_employment_types` | `@ElementCollection employmentTypes` | Full-time, Contract, Part-time preferences. | **Direct Reuse** |
| `job_applications` | [JobApplication.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java) | Existing applications, company names, job titles, application dates, statuses (`APPLIED`, `INTERVIEW`, `OFFER`, `REJECTED`). Used as negative filtering (do not recommend already applied jobs). | **Direct Reuse** |
| `follows` | [Follow.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/follow/entity/Follow.java) | Social affinity graph: followed companies and followed professionals. | **Direct Reuse** |
| `blocks` | [Block.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/follow/entity/Block.java) | Blocked users and companies (bi-directional hard exclusion). | **Direct Reuse** |
| `companies` | [Company.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/Company.java) | Company name, industry, size, logo, verified status. | **Direct Reuse** |
| `company_members` | [CompanyMember.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyMember.java) | Recruiter/Hiring Manager company context and active membership status. | **Direct Reuse** |

---

## 3. Verified Gaps & Schema Inconsistencies

### Gap 1: `job_postings` Missing in Baseline DDL (`schema.sql`)
* **Finding:** The JPA entity [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) has full repository and controller support, but its DDL table is absent from `src/main/resources/schema.sql`.
* **Impact:** In clean environments where PostgreSQL runs with `spring.jpa.hibernate.ddl-auto: validate`, startup fails if `job_postings` is not created.
* **Resolution Plan:** Formalize the table in the baseline schema:
  ```sql
  CREATE TABLE IF NOT EXISTS job_postings (
      id BIGSERIAL PRIMARY KEY,
      company_id BIGINT,
      title VARCHAR(255) NOT NULL,
      subtitle VARCHAR(255),
      company VARCHAR(255) NOT NULL,
      company_domain VARCHAR(255),
      location VARCHAR(255),
      employment_type VARCHAR(100),
      department VARCHAR(100),
      experience_level VARCHAR(100),
      application_deadline VARCHAR(100),
      notification_email VARCHAR(255),
      require_resume BOOLEAN DEFAULT TRUE,
      auto_reply BOOLEAN DEFAULT TRUE,
      status VARCHAR(50) DEFAULT 'ACTIVE',
      applications_count INTEGER DEFAULT 0,
      description VARCHAR(2000),
      salary_range VARCHAR(255),
      responsibilities VARCHAR(2000),
      posted_by VARCHAR(255),
      openings_count INTEGER DEFAULT 2,
      contact_email VARCHAR(255),
      skills VARCHAR(1000),
      views_count INTEGER DEFAULT 0,
      saved_count INTEGER DEFAULT 0,
      created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
      updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
  )^^^
  CREATE INDEX IF NOT EXISTS idx_job_postings_status ON job_postings (status)^^^
  CREATE INDEX IF NOT EXISTS idx_job_postings_company_id ON job_postings (company_id)^^^
  CREATE INDEX IF NOT EXISTS idx_job_postings_created_at ON job_postings (created_at DESC)^^^
  ```

### Gap 2: `user_job_preferences` Column Drift
* **Finding:** `schema.sql` defines `user_job_preferences` without `notice_period`, `expected_salary`, `start_date`, and `visibility` which exist in [UserJobPreference.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserJobPreference.java).
* **Resolution Plan:** Include an additive migration in Module 02/03:
  ```sql
  ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS notice_period VARCHAR(50)^^^
  ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS expected_salary VARCHAR(50)^^^
  ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS start_date VARCHAR(50)^^^
  ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS visibility VARCHAR(50) DEFAULT 'everyone'^^^
  ```

### Gap 3: Absence of `user_saved_jobs` Persistence
* **Finding:** Job bookmarking is currently stored in browser `localStorage` and mock data ([job-detail.data.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/job-detail/job-detail.data.js#L260)). Saved jobs are critical signals of candidate intent.
* **Resolution Plan:** Introduce `user_saved_jobs` table in Module 02:
  ```sql
  CREATE TABLE IF NOT EXISTS user_saved_jobs (
      id BIGSERIAL PRIMARY KEY,
      user_id BIGINT NOT NULL,
      job_id BIGINT NOT NULL,
      created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
      CONSTRAINT fk_saved_jobs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
      CONSTRAINT fk_saved_jobs_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
      CONSTRAINT uk_saved_jobs_user_job UNIQUE (user_id, job_id)
  )^^^
  CREATE INDEX IF NOT EXISTS idx_saved_jobs_user_id ON user_saved_jobs (user_id)^^^
  ```

### Gap 4: Absence of `recommendation_feedback` Table
* **Finding:** Dismissals ("Not interested", "Wrong location") are not persisted, causing dismissed recommendations to reappear upon page refresh.
* **Resolution Plan:** Introduce `recommendation_feedback` in Module 15:
  ```sql
  CREATE TABLE IF NOT EXISTS recommendation_feedback (
      id BIGSERIAL PRIMARY KEY,
      user_id BIGINT NOT NULL,
      category VARCHAR(50) NOT NULL,
      target_id BIGINT NOT NULL,
      action VARCHAR(30) NOT NULL, -- DISMISS, NOT_INTERESTED, CLICK, APPLY
      reason VARCHAR(100),
      created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
      CONSTRAINT fk_rec_feedback_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
  )^^^
  CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_target ON recommendation_feedback (user_id, category, target_id)^^^
  ```

---

## 4. Performance, Indexing & Retention Architecture

### 4.1 Indexing Plan for High-Throughput Matching
To guarantee sub-50ms query latency during candidate and job matching, the following composite indexes must be scheduled:
1. `CREATE INDEX IF NOT EXISTS idx_job_postings_matching ON job_postings (status, department, location)`
2. `CREATE INDEX IF NOT EXISTS idx_user_skills_matching ON user_skills (skill_id, user_id)`
3. `CREATE INDEX IF NOT EXISTS idx_user_profiles_matching ON user_profiles (public_visibility, industry)`

### 4.2 Data Ownership & Retention
* **User Ownership:** All recommendation preferences, saved jobs, and interaction history belong to the authenticated user. Upon user account closure (invoking account deletion workflows), all personal recommendation records cascade-delete (`ON DELETE CASCADE`).
* **Tenant Isolation:** Requisition candidate discovery data is tied to `company_id`. If a recruiter leaves the company, their personal interaction history does not transfer, preserving company requisition integrity.
* **Feedback Retention Policy:** Negative feedback dismissals older than 180 days can be pruned or archived to keep index scans fast while allowing re-evaluation of previously dismissed companies.
