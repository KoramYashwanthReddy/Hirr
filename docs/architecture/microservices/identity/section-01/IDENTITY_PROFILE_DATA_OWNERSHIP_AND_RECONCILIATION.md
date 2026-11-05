# IDENTITY & PROFILE DATA OWNERSHIP AND RECONCILIATION

**Document:** Data Ownership Boundaries and Reconciliation Runbook
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** Certified

---

## 1. Authoritative Data Ownership Matrix

| Data Category | Table Name | Authoritative Service | Permitted Writer | Cross-Service Access Method |
|:---|:---|:---|:---|:---|
| User Credentials & Auth State | `identity_users` | Identity Service | Identity Service only | Never exposed; auth via JWT |
| User Roles & Authorities | `identity_roles` | Identity Service | Identity Service only | Propagated via JWT claim `role` |
| Refresh Tokens & Sessions | `identity_refresh_tokens` | Identity Service | Identity Service only | Token validation endpoint |
| Candidate Profiles & Bios | `candidate_profiles` | Profile Service | Profile Service only | `GET /api/profile/me` |
| Work History Records | `profile_experiences` | Profile Service | Profile Service only | Profile Service REST APIs |
| Educational Background | `profile_educations` | Profile Service | Profile Service only | Profile Service REST APIs |
| Skills & Proficiencies | `profile_skills` | Profile Service | Profile Service only | Profile Service REST APIs |
| Career & Job Preferences | `job_preferences` | Profile Service | Profile Service only | Profile Service REST APIs |
| Profile Audit Events | `profile_audit_events` | Profile Service | Profile Service only | Internal audit query only |
| Resumes & File Binaries | `user_documents` | Monolith / Storage Domain | Storage Domain only | Scalar document ID references |

---

## 2. Cross-Service Persistence Coupling Elimination

1. **JPA Associations:**
   - Identity Service has zero imports of `com.hyrrapp.profile.*`.
   - Profile Service has zero imports of `com.hyrrapp.identity.*`.
   - No `@ManyToOne`, `@OneToOne`, or `@JoinColumn` exists between Identity and Profile entities.
2. **Scalar Linkage:**
   - All profile entities reference the identity owner via `private Long userId;`.
   - `CandidateProfileRepository.findByUserId(Long userId)` acts as the primary lookup mechanism.

---

## 3. Data Reconciliation Process

To detect and repair state drift between Identity and Profile tables in an isolated environment:

### 3.1 Orphan Profile Detection Query (Read-Only)
```sql
-- Profiles without matching Identity records
SELECT p.id, p.user_id, p.full_name, p.created_at
FROM candidate_profiles p
LEFT JOIN identity_users u ON p.user_id = u.id
WHERE u.id IS NULL;
```

### 3.2 Unprovisioned Identity Detection Query (Read-Only)
```sql
-- Active users without candidate profiles
SELECT u.id, u.email, u.first_name, u.last_name, u.created_at
FROM identity_users u
LEFT JOIN candidate_profiles p ON u.id = p.user_id
WHERE p.id IS NULL AND u.status = 'ACTIVE';
```

### 3.3 Safe Idempotent Remediation
If an identity exists without a profile, the lazy-initialization fallback in `ProfileService.getOrCreateProfile(userId)` automatically repairs the state upon user login, requiring no manual destructive SQL intervention.
