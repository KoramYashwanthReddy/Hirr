# PROFILE SERVICE DATA OWNERSHIP SPECIFICATION

**Service:** `hyrrapp-profile-service`
**Domain Boundary:** Candidate Profile & Professional Identity

---

## 1. Single-Writer Authority Matrix

| Table Name | Authoritative Writer | Secondary Readers | Stable Identifier | Cross-Domain Coupling |
|:---|:---|:---|:---|:---|
| `user_profiles` | `hyrrapp-profile-service` | Gateway, Monolith, Jobs | `userId` (BIGINT) | ZERO JPA relations; pure scalar `userId` |
| `user_experiences` | `hyrrapp-profile-service` | Applications (snapshot) | `id`, `userId` | Scalar `userId` |
| `user_educations` | `hyrrapp-profile-service` | Applications (snapshot) | `id`, `userId` | Scalar `userId` |
| `user_skills` | `hyrrapp-profile-service` | Search, Recommendations | `id`, `userId` | Scalar `userId` |
| `user_certifications`| `hyrrapp-profile-service`| Applications (snapshot) | `id`, `userId` | Scalar `userId` |
| `user_projects` | `hyrrapp-profile-service` | Applications (snapshot) | `id`, `userId` | Scalar `userId` |
| `user_job_preferences`| `hyrrapp-profile-service`| Jobs, Notifications | `userId` (BIGINT) | Scalar `userId` |
| `profile_audit_events`| `hyrrapp-profile-service`| Governance, Auditing | `id`, `userId` | Scalar `userId` |

---

## 2. Data Decoupling Architecture

All profile entities have been constructed without JPA `@ManyToOne` or `@OneToOne` associations to monolith or identity entities:
- `CandidateProfile.userId`: Pure scalar `Long` referencing the canonical identity.
- No direct database joins across service boundaries.
- Historical applications store an immutable snapshot of candidate data at submission time.\n