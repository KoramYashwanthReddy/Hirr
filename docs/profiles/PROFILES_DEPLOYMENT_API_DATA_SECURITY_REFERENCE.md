# HIRRAPP — PROFILES MODULE 30: API, DATA & SECURITY REFERENCE

**Module:** Module 30 — Profiles Platform Optimization, Documentation, Operational Readiness & Final Handover  
**Document:** API Contract, Data Persistence & Security Architecture Reference  
**Classification:** Confidential — Internal Engineering Reference  
**Verification Date:** October 20, 2026  

---

## 1. AUTHENTICATION & IDENTITY MODEL

HirrApp enforces a stateless, token-based security architecture using JSON Web Tokens (JWT):
* **Token Header:** `Authorization: Bearer <JWT_TOKEN>`
* **Identity Context:** Extracted by `JwtAuthenticationFilter` and populated into `SecurityContextHolder.getContext().getAuthentication()`.
* **User Entity:** `User` principal contains `id`, `email`, and a set of `Role` entities.

---

## 2. DUAL-TIER AUTHORIZATION ARCHITECTURE

HirrApp distinguishes between **Global Platform Roles** and **Company-Scoped Roles**:

```
                                  [ Incoming Request ]
                                           │
                        ┌──────────────────┴──────────────────┐
                        ▼                                     ▼
             [ Global Platform Role ]              [ Company-Scoped Role ]
            • SUPER_ADMIN                          • COMPANY_OWNER
            • ADMIN                                • COMPANY_ADMIN
            • MODERATOR                            • RECRUITER
            • USER (Candidate)                     • HIRING_MANAGER
                                                   • INTERVIEWER
```

### 2.1 Global Platform Roles
* `SUPER_ADMIN`: Unrestricted platform governance, instant user purge, impersonation, system settings.
* `ADMIN`: User account moderation, verification review, compliance review (cannot alter `SUPER_ADMIN` accounts).
* `MODERATOR`: Content moderation and flag reviews.
* `USER`: Standard candidate access. Can manage own personal profile and view authorized public profiles.

### 2.2 Company-Scoped Roles
Company operations are enforced by `CompanySecurityEvaluator`:
* `COMPANY_OWNER`: Full control over company profile, branding, verification requests, billing, and team memberships.
* `COMPANY_ADMIN`: Administrative control over company details, members, and verification submissions.
* `RECRUITER`: Candidate discovery, viewing public profiles, searching candidates who opted into recruiter discovery.
* `HIRING_MANAGER`: Reviewing shortlisted candidates, accessing candidate profiles with consent.
* `INTERVIEWER`: Viewing designated candidate interview evaluations.

---

## 3. PROFILES REST API INVENTORY

### 3.1 Candidate Profile Endpoints (`/api/profiles/**`)
| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/profiles/me` | `USER` | Get authenticated user's canonical personal profile |
| `PUT` | `/api/profiles/me` | `USER` | Update candidate basic info (headline, bio, location, phone) |
| `GET` | `/api/profiles/me/summary` | `USER` | Get profile summary card and completion percentage |
| `POST` | `/api/profiles/me/experiences` | `USER` | Add work experience entry |
| `PUT` | `/api/profiles/me/experiences/{id}`| `USER` | Update work experience entry |
| `DELETE`| `/api/profiles/me/experiences/{id}`| `USER` | Delete work experience entry |
| `POST` | `/api/profiles/me/educations` | `USER` | Add education entry |
| `PUT` | `/api/profiles/me/educations/{id}` | `USER` | Update education entry |
| `DELETE`| `/api/profiles/me/educations/{id}` | `USER` | Delete education entry |
| `POST` | `/api/profiles/me/skills` | `USER` | Add skill with proficiency level |
| `DELETE`| `/api/profiles/me/skills/{id}` | `USER` | Remove skill |
| `POST` | `/api/profiles/me/projects` | `USER` | Add project portfolio entry |
| `PUT` | `/api/profiles/me/projects/{id}` | `USER` | Update project portfolio entry |
| `DELETE`| `/api/profiles/me/projects/{id}` | `USER` | Delete project portfolio entry |
| `POST` | `/api/profiles/me/certifications`| `USER` | Add certification record |
| `DELETE`| `/api/profiles/me/certifications/{id}`| `USER` | Delete certification record |
| `GET` | `/api/profiles/me/preferences` | `USER` | Retrieve job preferences (locations, salary, roles) |
| `PUT` | `/api/profiles/me/preferences` | `USER` | Update job preferences |

### 3.2 Document & Resume Operations (`/api/profiles/documents/**`)
| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/profiles/documents/resume` | `USER` | Upload resume (PDF/DOCX, max 10MB) |
| `GET` | `/api/profiles/documents/resume/{id}`| `USER` / Authorized Recruiter | Download resume document |
| `DELETE`| `/api/profiles/documents/resume/{id}`| `USER` (Owner) | Delete resume file and database record |

### 3.3 Company Profile & Branding Endpoints (`/api/companies/**`)
| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/companies/{companyId}` | Authenticated | Retrieve public/member company profile |
| `PUT` | `/api/companies/{companyId}` | `COMPANY_OWNER` / `COMPANY_ADMIN` | Update company profile details |
| `PUT` | `/api/companies/{companyId}/branding`| `COMPANY_OWNER` / `COMPANY_ADMIN` | Update logo, banner, brand colors |
| `POST`| `/api/companies/{companyId}/verification`| `COMPANY_OWNER` / `COMPANY_ADMIN` | Submit verification request with proof |
| `GET` | `/api/companies/{companyId}/members`| `COMPANY_OWNER` / `COMPANY_ADMIN` | List company team members |
| `POST`| `/api/companies/{companyId}/members`| `COMPANY_OWNER` | Invite / add team member |
| `PUT` | `/api/companies/{companyId}/members/{memberId}/role`| `COMPANY_OWNER` | Update team member role |
| `DELETE`| `/api/companies/{companyId}/members/{memberId}`| `COMPANY_OWNER` | Remove member from company |

### 3.4 Public Profiles & Discovery Endpoints
| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/public/profiles/{publicSlug}` | Public (Unauthenticated) | View public profile with privacy filtering |
| `GET` | `/api/public/companies/{companySlug}`| Public (Unauthenticated) | View public company page and branding |
| `POST`| `/api/recruiter/candidates/search` | `RECRUITER` | Search candidates matching skills/experience |
| `GET` | `/api/recruiter/candidates/{id}` | `RECRUITER` | View full candidate details (with consent) |

### 3.5 Privacy, Consent & Governance Endpoints
| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/profiles/me/privacy` | `USER` | Get candidate privacy and consent settings |
| `PUT` | `/api/profiles/me/privacy` | `USER` | Update privacy settings (public, recruiter discovery, anonymous) |
| `POST`| `/api/profiles/me/export` | `USER` | Request full GDPR/Personal data export |
| `POST`| `/api/profiles/me/deletion-request`| `USER` | Request account and profile deletion |
| `GET` | `/api/admin/governance/overview`| `ADMIN` / `SUPER_ADMIN` | Governance dashboard metrics |
| `POST`| `/api/admin/governance/users/{id}/status`| `ADMIN` / `SUPER_ADMIN` | Suspend or activate user |
| `POST`| `/api/admin/governance/deletions/{id}/review`| `SUPER_ADMIN` | Review and execute pending deletion |

### 3.6 Profile Analytics Endpoints (`/api/profiles/analytics/**`)
| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/profiles/analytics/health` | `USER` | Candidate profile health score and suggestions |
| `GET` | `/api/profiles/analytics/recruiter/discovery`| `RECRUITER` | Recruiter search performance and pool health |
| `GET` | `/api/profiles/analytics/company/{companyId}/health`| `COMPANY_OWNER` / `COMPANY_ADMIN` | Company profile completeness and team health |
| `GET` | `/api/profiles/analytics/admin/overview`| `ADMIN` / `SUPER_ADMIN` | System-wide profile health metrics |

---

## 4. DATA BOUNDARIES & PRIVACY ENFORCEMENT

### 4.1 Candidate Visibility Levels
1. **Public Level:**
   * Only displayed when `profileVisibility == PUBLIC`.
   * Displays: Full name, headline, bio, experience titles and companies, public education, skills, public projects.
   * Masked / Hidden: Phone number, exact email address, street address, salary expectations, active search preference.
2. **Recruiter Level:**
   * Accessible only when `allowRecruiterDiscovery == true` and requester has active `RECRUITER` or `COMPANY_ADMIN` context.
   * Displays full professional experience, resume download link, career preferences, and verified achievements.
3. **Private Level:**
   * Only accessible by the profile owner (`USER`) or platform `SUPER_ADMIN` for legal compliance.
   * Contains account settings, privacy consent history, audit trails, and raw verification documents.

---

## 5. DOCUMENT & FILE STORAGE SECURITY

* **Service:** `LocalFileSystemProfileDocumentStorageService`.
* **Path Traversal Protection:**
  ```java
  Path resolved = rootDir.resolve(filename).normalize();
  if (!resolved.startsWith(rootDir)) {
      throw new SecurityException("Cannot store or access file outside target directory");
  }
  ```
* **MIME Validation:** Validated against allowed whitelist (`PDF`, `DOCX`, `JPEG`, `PNG`).
* **Storage Path Isolation:** Company verification documents are stored in a dedicated subfolder segregated from candidate resumes.

---

## 6. SENSITIVE DATA & AUDIT LOGGING POLICY

1. **Passwords & Secrets:**
   * BCrypt hashed with cost factor 12. Never logged or returned in any DTO.
2. **Audit Logging:**
   * Security events (role changes, verification approvals, account deletions, impersonation) are written to `audit_logs` table with actor ID, target entity, timestamp, and IP address.
3. **Log Sanitization:**
   * Passwords, bearer tokens, full resume contents, and PII are stripped from SLF4J log traces.
