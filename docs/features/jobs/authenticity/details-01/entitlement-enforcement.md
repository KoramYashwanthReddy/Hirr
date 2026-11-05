# MODULE 46: ENTITLEMENT & JOB POSTING LIMIT ENFORCEMENT

**System:** HirrApp Enterprise Recruiter & Core Recruitment Platform  
**Modules Integrated:** Module 42 (Job Posting Lifecycle), Module 43 (Dynamic Job Form Engine), Module 46 (Billing & Entitlements)  

---

## 1. Dual-Quota Posting Enforcement

HirrApp strictly separates posting limits into two distinct dimensions to prevent commercial abuse and quota exhaustion:

1. **Total Posting Allowance (Cumulative Requisition Ceiling):**
   - The total number of job requisitions a company may create during their subscription billing cycle (or lifetime for Free tier).
   - Once a job is created, this counter is consumed. Archiving, deleting, or closing the job **does not** restore the total posting allowance.
   - Authoritative limits:
     - **Free:** 1 Job Requisition
     - **Premium:** 15 Job Requisitions
     - **Pro:** 30 Job Requisitions
     - **Enterprise:** Unlimited (`-1` / `Integer.MAX_VALUE`)

2. **Maximum Concurrent Active Jobs:**
   - The maximum number of jobs that may simultaneously hold the status `ACTIVE` or `PUBLISHED`.
   - When an active job is closed or paused, a slot in the concurrent limit is released.
   - Authoritative limits:
     - **Free:** 1 Concurrent Active Job
     - **Premium:** 5 Concurrent Active Jobs (approved canonical value in 5–7 range)
     - **Pro:** 15 Concurrent Active Jobs (approved canonical value in 15–20 range)
     - **Enterprise:** Unlimited (`-1` / `Integer.MAX_VALUE`)

---

## 2. Enforcement Boundaries in Code

Enforcement occurs strictly on the backend within `CompanyJobServiceImpl`:

```java
// Synchronized mutex on companyId prevents concurrent bypass
Object lock = companyJobLocks.computeIfAbsent(companyId != null ? companyId : -1L, k -> new Object());
synchronized (lock) {
    // 1. Enforce cumulative allowance on creation
    int totalJobs = (int) jobPostingRepository.countByCompanyId(companyId);
    entitlementService.enforceTotalPostingAllowance(companyId, totalJobs);

    // 2. Enforce concurrent active ceiling on activation/publishing
    if (dto.getStatus() == null || "ACTIVE".equalsIgnoreCase(dto.getStatus())) {
        long activeCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
        entitlementService.enforceJobPostingQuota(companyId, (int) activeCount);
    }
    
    // 3. Persist and broadcast event
    JobPosting saved = jobPostingRepository.save(job);
    ...
}
```

### 2.1 Dynamic Job Form Engine Compatibility (Module 43)
- When a requisition uses a custom dynamic form (`job.getDynamicFormId() != null`), `CompanyJobServiceImpl` validates that:
  - The form belongs to the authorized `companyId`.
  - The form has a valid `publishedVersion`.
  - Form assignment does not bypass or double-count posting quota.

---

## 3. Error Responses & Exception Contract

When quota is exhausted, the backend raises `UsageLimitExceededException` with standardized machine-readable fields:

```json
{
  "success": false,
  "error": "Usage limit exceeded for ACTIVE_JOB_POSTINGS. Current: 5, Limit: 5",
  "data": {
    "feature": "ACTIVE_JOB_POSTINGS",
    "currentUsage": 5,
    "limit": 5,
    "remaining": 0,
    "upgradeUrl": "/app/user/upgrade/upgrade.html"
  }
}
```

The frontend catches this typed exception, displays the limit dialog, preserves all form inputs entered by the recruiter, and offers an authorized upgrade path.
