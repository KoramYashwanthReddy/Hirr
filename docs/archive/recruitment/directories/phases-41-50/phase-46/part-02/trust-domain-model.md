# Trust Domain Model — Verified Employer & Job Authenticity

## 1. Domain Architectural Model

HirrApp establishes a two-pillar trust architecture:

```
+-----------------------------------------------------------------------------------+
|                            HIRRAPP TRUST NETWORK                                  |
+-----------------------------------------+-----------------------------------------+
|        PILLAR 1: EMPLOYER IDENTITY      |        PILLAR 2: JOB AUTHENTICITY       |
+-----------------------------------------+-----------------------------------------+
| Entities:                               | Entities:                               |
|  - Company                              |  - JobPosting                           |
|  - EmployerVerificationRequest          |  - JobRiskAssessment                    |
|  - VerificationDocument                 |  - JobFraudReport                       |
|                                         |                                         |
| Lifecycle:                              | Lifecycle:                              |
|  - NOT_SUBMITTED                        |  - NOT_REVIEWED                         |
|  - PENDING_REVIEW                       |  - PENDING_REVIEW                       |
|  - UNDER_REVIEW                         |  - VERIFIED (APPROVED)                  |
|  - ADDITIONAL_INFO_REQUIRED             |  - FLAGGED                              |
|  - VERIFIED                             |  - RESTRICTED (PAUSED)                  |
|  - REJECTED                             |  - REJECTED                             |
|  - SUSPENDED                            |                                         |
+-----------------------------------------+-----------------------------------------+
```

---

## 2. Decoupling Principle

An employer's verified identity does **not** grant automatic carte-blanche authenticity to all job postings created under that employer:
1. **Verified Employer + Verified Job**: Postings satisfy salary transparency, no prohibited terms, approved content. Displays: `"Verified Employer & Authenticity Confirmed"`.
2. **Verified Employer + Paused / Flagged Job**: An authenticated enterprise account might post an anomalous salary or fee request (compromised account or policy breach). Posting is flagged or paused without revoking corporate identity immediately.
3. **Unverified Employer + Approved Job**: Normal, standard posting created by an unverified or individual poster that passes all baseline automated risk rules. Displays: `"Authenticity Confirmed"` or `"Standard Listing"`.
4. **Unverified Employer + Flagged Job**: Untrusted entity posting suspicious content. Immediately paused or restricted.

---

## 3. Entity Relationships

```mermaid
erDiagram
    COMPANY ||--o{ EMPLOYER_VERIFICATION_REQUEST : submits
    COMPANY ||--o{ JOB_POSTING : publishes
    JOB_POSTING ||--o{ JOB_RISK_ASSESSMENT : evaluated_by
    JOB_POSTING ||--o{ JOB_FRAUD_REPORT : reported_by
    USER ||--o{ JOB_FRAUD_REPORT : files
    USER ||--o{ EMPLOYER_VERIFICATION_REQUEST : authored_by
```

