# Module 33 — Retention Policy and Execution

## 1. Overview
The recruitment retention engine provides declarative data lifecycle policies across four core data categories, ensuring data is not retained longer than legally necessary or operationally justified.

---

## 2. Seed Baseline Policies (`recruitment_retention_policies`)

| Data Category | Retention Duration | Automated Action | Business & Compliance Justification |
|---|---|---|---|
| `RECRUITMENT_AUDIT_LOGS` | 1095 Days (3 Years) | `ARCHIVE` | Required for SOC2, ISO 27001, and federal compliance audits. |
| `UNSUCCESSFUL_APPLICATIONS` | 730 Days (2 Years) | `ANONYMIZE` | Satisfies EEOC statutory record retention (Title VII, ADEA) before anonymizing candidate PII. |
| `TEMPORARY_EXPORTS` | 7 Days | `HARD_DELETE_TEMPORARY` | Minimizes storage footprint and security exposure of temporary DSAR export packages. |
| `CANDIDATE_COMMUNICATIONS` | 365 Days (1 Year) | `ANONYMIZE` | Retention of operational correspondence before purging personal content. |

---

## 3. Retention Sweep Workflow (`executeRetentionSweep`)

```mermaid
sequenceDiagram
    participant Scheduler as Cron / Admin API
    participant Engine as RecruitmentPrivacyAndRetentionService
    participant PolicyRepo as RecruitmentRetentionPolicyRepository
    participant LegalHold as RecruitmentLegalHoldRepository
    participant AppRepo as JobApplicationRepository
    participant AuditService as RecruitmentAuditLogService

    Scheduler->>Engine: POST /retention/execute
    Engine->>PolicyRepo: findByIsActiveTrue()
    loop For each active policy
        Engine->>Engine: Compute cutoff = now() - durationDays
        alt UNSUCCESSFUL_APPLICATIONS
            Engine->>AppRepo: Find rejected/withdrawn apps before cutoff
            loop For each application
                Engine->>LegalHold: isUnderLegalHold(appId or candidateId)?
                alt Under Legal Hold
                    Engine->>Engine: Increment totalProtectedByLegalHold
                else No Hold
                    Engine->>AppRepo: Anonymize candidate snapshots & notes
                    Engine->>Engine: Increment totalAnonymized
                end
            end
        else TEMPORARY_EXPORTS
            Engine->>Engine: Purge expired exportFileUrls (expiredCount++)
        end
    end
    Engine->>AuditService: logEvent("RETENTION_SWEEP_EXECUTED", ...)
    Engine-->>Scheduler: RetentionExecutionSummaryDto
```

