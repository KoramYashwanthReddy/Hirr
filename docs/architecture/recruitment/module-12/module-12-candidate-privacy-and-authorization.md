# HirrApp Recruitment Architecture — Module 12
## Candidate Privacy, Authorization & Sensitive Data Boundaries

### 1. Privacy Architecture & Data Classification
Candidate data is strictly governed to comply with GDPR, CCPA, and fair hiring regulations.

HirrApp enforces clear boundaries between:
1. **Candidate Private Data**: Contact email, phone number, physical address, master resumes.
2. **Public / Authenticated Profile**: Professional headline, bio summary, declared skills, work history, education.
3. **Immutable Application Snapshot**: The specific resume document, answers, and data submitted with a particular job application.
4. **Corporate Recruitment Deliberations**: Internal recruiter notes, interviewer rubrics, scorecards, hiring manager decisions.

---

### 2. Visibility Modes & Enforcement Rules

```mermaid
flowchart TD
    Req[Incoming Profile Request] --> ModeCheck{Candidate Visibility Mode}
    ModeCheck -->|PRIVATE| IsSelfOrAdmin{Viewer == Candidate Self?}
    IsSelfOrAdmin -->|Yes| FullProfile[Return Full Profile + Private Contact]
    IsSelfOrAdmin -->|No| Block403[Throw 403 Forbidden: Profile is Private]
    
    ModeCheck -->|AUTHENTICATED| IsAuth{Viewer Logged In?}
    IsAuth -->|No| Block401[Throw 401 Unauthorized]
    IsAuth -->|Yes| SanitizedView[Return Profile with Redacted Contact Details]

    ModeCheck -->|PUBLIC| CheckContactFlags{showEmail / showPhone Enabled?}
    CheckContactFlags -->|Yes| ContactExposed[Expose Allowed Contact Info]
    CheckContactFlags -->|No| RedactContact[Mask Email & Phone]
```

#### Enforcement Matrix:
- **Private Profile Mode**: Only the candidate themselves (or an authorized auditor with explicit policy justification) can view the profile. Cross-candidate discovery throws `AccessDeniedException: This candidate profile is private`.
- **Authenticated Mode**: Only authenticated members of the platform can view professional credentials.
- **Contact Redaction**:
  - `showEmail`: When `false`, candidate email is omitted from third-party views.
  - `showPhone`: When `false`, phone numbers are omitted from third-party views.
  - `showResumes`: When `false`, candidate master resume documents are omitted from public discovery.

---

### 3. Application Record Ownership & Anti-IDOR Protections
- **Self-Service Application Access**: When accessing `/api/v1/candidates/me/applications/{id}`, the backend asserts:
  ```java
  if (!application.getUserId().equals(authenticatedUser.getId())) {
      throw new AccessDeniedException("You do not have permission to view this application");
  }
  ```
  A malicious candidate supplying another candidate's application ID receives an immediate HTTP 403 Forbidden.
- **Blind Review (REC-004) & Milestone Confidentiality (REC-008)**:
  - Candidates never receive internal evaluations, feedback notes, interview draft scores, or hiring manager override rationales.
  - Draft job offers (`OfferStatus.DRAFT`) are filtered out and remain invisible to the candidate until formally extended by company leadership (`OfferStatus.EXTENDED`).
- **Immutable Application Snapshots**: Candidate profile updates (e.g., editing headline, changing phone, modifying skills) NEVER overwrite historical application records. The data submitted with an application remains anchored to that application's submission snapshot.

