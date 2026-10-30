# Module 33 — Deletion, Anonymization and Retention Design

## 1. The Relational Integrity Dilemma
In an enterprise recruitment database, hard deleting rows from tables like `users` or `job_applications` results in cascade failures:
- Foreign key constraint violations on `interviews`, `job_offers`, `application_status_history`, `recruitment_communications`, and `outbox_events`.
- Inability to satisfy regulatory auditing requirements where proof of fair hiring practices must be retained for statutory periods (e.g., EEOC 1-year / 2-year rules).

---

## 2. Referential-Safe Pseudonymization Architecture

Module 33 fulfills the GDPR Article 17 "Right to Erasure" by replacing identifying personal markers while preserving relational database graph integrity.

```mermaid
flowchart TD
    CandidateReq["Candidate Deletion Request"] --> HoldCheck{"Active Legal Hold?"}
    HoldCheck -- Yes --> Block["Status = UNDER_REVIEW<br/>legalHoldBlocked = true"]
    HoldCheck -- No --> Anonymize["Execute Anonymization"]
    
    subgraph "Application Anonymization"
        Anonymize --> A1["candidateNameSnapshot = '[ANONYMIZED_CANDIDATE]'"]
        Anonymize --> A2["candidateEmailSnapshot = 'anonymized-{id}@anonymized.local'"]
        Anonymize --> A3["candidatePhoneSnapshot = '[REDACTED]'"]
        Anonymize --> A4["notes = '[REDACTED_PURSUANT_TO_GDPR_ERASURE]'"]
        Anonymize --> A5["formAnswersJson = '{}'"]
    end

    Anonymize --> Complete["Status = COMPLETED<br/>completedAt = NOW()"]
    Complete --> Audit["Audit Log: PRIVACY_DELETION_EXECUTED (RESTRICTED_PII)"]
```

---

## 3. Irreversibility and Pseudonymization Invariants

1. **Deterministic Masking:** Emails are rewritten to an irreversible synthetic domain (`@anonymized.local`), ensuring uniqueness if indexed while severing all contactability.
2. **Notes Purging:** All recruiter free-form notes associated with the candidate's application are overwritten with `[REDACTED_PURSUANT_TO_GDPR_ERASURE]`.
3. **Audit Log Persistence:** The audit log does NOT delete historical event records, but records that an erasure took place pursuant to legal authorization, preserving tamper-resistant proof of compliance.

