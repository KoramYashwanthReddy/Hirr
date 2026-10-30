# HirrApp Recruitment Architecture — Module 12
## Database & Migration Report

### 1. Database Schema Strategy & Alignment
Module 12 reuses the established PostgreSQL database schema without introducing duplicate tables or disruptive DDL.

- **PostgreSQL Port 5432 Status**: Maintained continuously operational; zero restarts or resets.
- **Data Preservation**: Zero data loss, zero table drops, zero truncations.
- **Canonical Schema Alignment**: All entities map directly to the normalized tables established in `schema.sql` and `db/manual/`.

---

### 2. Database Entities Reused

| Entity Class | Underlying Table | Role in Module 12 | Status |
|---|---|---|---|
| `User` | `users` | Authoritative candidate root account and authentication identity | **Reused** |
| `UserProfile` | `user_profiles` | Core candidate profile attributes (headline, about summary, location, current status) | **Reused** |
| `UserProfilePrivacy` | `user_profile_privacies` | Candidate privacy settings (visibility mode, email/phone sharing flags, recruiter discovery) | **Reused** |
| `UserExperienceProfile` | `user_experience_profiles` | Candidate career summary metrics (total years of experience, current job title) | **Reused** |
| `UserJobPreference` | `user_job_preferences` | Candidate employment types, preferred work modes, and preferred locations | **Reused** |
| `Skill` & `UserSkill` | `skills`, `user_skills` | Master skill taxonomy and candidate-associated skills with proficiency tracking | **Reused** |
| `UserExperience` | `user_experiences` | Candidate employment history line items with date ranges | **Reused** |
| `UserEducation` | `user_educations` | Candidate degrees, institutions, and graduation years | **Reused** |
| `UserCertification` | `user_certifications` | Candidate licenses and certifications | **Reused** |
| `UserProject` | `user_projects` | Candidate portfolio and technical projects | **Reused** |
| `JobApplication` | `job_applications` | Candidate submitted applications for recruitment tracking | **Reused** |
| `Interview` | `interviews` | Scheduled candidate interviews (upcoming schedule extraction) | **Reused** |
| `JobOffer` | `job_offers` | Extended job offers (Module 11 table, status tracking) | **Reused** |

---

### 3. Migration Requirements Assessment
Because Module 11 landed `V91_1__recruitment_domain_foundation_and_integrity.sql` (which established `job_offers`, `interviews.company_id`, `version` columns, and `job_applications` cooldown/uniqueness indexes), all required tables, columns, and foreign keys for Module 12 were already structurally present in the database.

No additional schema migrations were required for Module 12. The existing database schema was 100% verified to support all candidate profile and recruitment record features.

