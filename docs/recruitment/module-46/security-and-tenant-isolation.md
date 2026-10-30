# Security & Tenant Isolation

## 1. Access Control & Authorization (RBAC)

| Role | Permissions |
| :--- | :--- |
| **CANDIDATE (USER)** | - View public job trust badges<br>- Submit fraud reports on job postings<br>- View status of own submitted reports (`GET /api/v1/my/job-reports`) |
| **EMPLOYER / RECRUITER** | - View verification status of own company (`GET /api/v1/employer/verification`)<br>- Submit verification request & documentation<br>- CANNOT approve own verification (Separation of Duties) |
| **ADMIN / SUPER_ADMIN** | - Access verification queue (`GET /api/v1/admin/job-verification-requests`)<br>- Approve / Reject / Suspend verification requests<br>- Triage fraud reports and risk assessments<br>- Execute moderation decisions (`ALLOW_PUBLICATION`, `PAUSE_LISTING`, `REJECT_LISTING`, etc.) |

---

## 2. Separation of Duties Enforcement

HirrApp strictly implements four-eyes principle (separation of duties) in `EmployerVerificationServiceImpl.reviewVerification`:
```java
// 1. Email check: reviewer cannot be the official contact of the submitted entity
if (reviewerEmail != null && request.getOfficialEmail() != null) {
    if (reviewerEmail.trim().equalsIgnoreCase(request.getOfficialEmail().trim())) {
        throw new BadRequestException("Separation of duties violation: Submitter cannot approve their own employer verification request");
    }
}

// 2. Identity check: reviewer user ID cannot match submitter user ID
if (userRepository.isPresent() && request.getUserId() != null) {
    userRepository.get().findByEmail(reviewerEmail.trim()).ifPresent(revUser -> {
        if (revUser.getId() != null && revUser.getId().equals(request.getUserId())) {
            throw new BadRequestException("Separation of duties violation: Submitter cannot approve their own employer verification request");
        }
    });
}
```

---

## 3. Data Leakage & Evidence Protection

1. **Evidence Sanitization**:
   Document URLs provided as verification evidence (tax IDs, incorporation certificates) are never serialized into candidate-facing DTOs (`JobResponse`, `JobDetailDto`).
2. **Reviewer Notes Confidentiality**:
   Internal reviewer notes detailing fraud investigations are restricted to SuperAdmin and platform operator scopes.
3. **Reporter Identity**:
   Candidate fraud reports store `reporter_user_id` and `reporter_email`, which are completely hidden from employers.

