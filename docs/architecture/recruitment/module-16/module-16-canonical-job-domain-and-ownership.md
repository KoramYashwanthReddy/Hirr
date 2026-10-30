# Module 16 — Canonical Job Domain and Company Ownership

## 1. Domain Model Authority

In HirrApp, recruitment operations rely on a single source of truth for all job posting entities:
- **Canonical Entity Class**: `com.hyrrapp.modules.superadmin.entity.JobPosting`
- **Underlying Database Table**: `jobs`
- **Canonical Repository**: `com.hyrrapp.modules.superadmin.repository.JobPostingRepository`

No secondary job posting entities, shadow models, or duplicate persistence structures are permitted. All recruitment workflows—from public search and job details display, through eligibility checks, candidate application ingestion, to recruiter ATS pipelines—resolve against this canonical entity.

---

## 2. Entity Schema & Attributes

The canonical `JobPosting` entity incorporates comprehensive fields controlling posting lifecycle, approval governance, visibility, and application ingestion:

```java
@Entity
@Table(name = "jobs")
public class JobPosting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name")
    private String companyName;

    @Column(nullable = false, length = 50)
    private String status; // DRAFT, PUBLISHED, ACTIVE, PAUSED, CLOSED, ARCHIVED

    @Column(name = "approval_status", length = 50)
    private String approvalStatus; // PENDING, APPROVED, REJECTED

    @Column(name = "scheduled_publish_at")
    private LocalDateTime scheduledPublishAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "application_deadline")
    private LocalDateTime applicationDeadline;

    @Column(name = "require_resume")
    private Boolean requireResume = true;

    @Column(name = "dynamic_form_id")
    private Long dynamicFormId;

    @Column(name = "form_version")
    private Integer formVersion;

    @Version
    private Long version; // Optimistic locking
}
```

---

## 3. Company Ownership & Multi-Tenant Isolation

### 3.1 Data Isolation Rules
1. **Recruiter and Employer Access**:
   - Every job is strictly associated with a owning company via `companyId`.
   - Recruiters, hiring managers, and interviewers may only query, modify, pause, close, or view applications for jobs belonging to their authenticated company (`user.getCompanyId()`).
   - Any attempt to access a job outside the authenticated user's company raises an `AccessDeniedException` or `ResourceNotFoundException`.

2. **Public Candidate Access**:
   - Candidates and unauthenticated users must never access drafts, pending-approval jobs, paused jobs, or jobs scheduled for future publication.
   - Public retrieval is strictly constrained through `JobPostingRepository.findPublicJobById(id)`:
     ```sql
     SELECT j FROM JobPosting j 
     WHERE j.id = :id 
       AND (UPPER(j.status) = 'ACTIVE' OR UPPER(j.status) = 'PUBLISHED')
       AND (j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP)
       AND (j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)
     ```
   - Any job not meeting these visibility conditions is treated as non-existent to public candidates (HTTP 404), preventing information leakage of internal corporate hiring plans.

---

## 4. Lifecycle Transitions & State Integrity

| Lifecycle State | Can Candidate View? | Can Candidate Apply? | Permitted Next States |
|:---|:---:|:---:|:---|
| `DRAFT` | No | No | `PENDING_APPROVAL`, `PUBLISHED` |
| `PENDING_APPROVAL` | No | No | `PUBLISHED`, `REJECTED`, `DRAFT` |
| `PUBLISHED` / `ACTIVE` | Yes (if approved & window valid) | Yes (if deadline not passed) | `PAUSED`, `CLOSED`, `ARCHIVED` |
| `PAUSED` | Yes (view only) | No (`JOB_PAUSED`) | `PUBLISHED`, `CLOSED` |
| `CLOSED` | Yes (view only) | No (`JOB_CLOSED`) | `ARCHIVED`, `PUBLISHED` |
| `ARCHIVED` | No | No | None (Terminal) |

