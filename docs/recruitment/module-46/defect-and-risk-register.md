# Defect & Risk Register

## 1. Resolved Defects

| Defect ID | Description | Root Cause | Remediation | Status |
| :--- | :--- | :--- | :--- | :--- |
| **DEF-46-01** | Submitter Self-Approval Risk | `reviewVerification` accepted `reviewerEmail` but did not verify whether reviewer was the submitter. | Injected `UserRepository` and verified both `reviewerEmail.equalsIgnoreCase(officialEmail)` and `userId.equals(submitterId)`. | CLOSED |
| **DEF-46-02** | Missing Unified Trust Badges in Public Job DTOs | `JobResponse` lacked explicit badge fields, forcing frontend to parse unstructured booleans. | Added `employerVerified`, `employerVerificationStatus`, `jobAuthenticityStatus`, and `trustBadgeLabel` to `JobResponse` and `JobDetailDto`. | CLOSED |
| **DEF-46-03** | Moderation Queue Scan Latency | Large tables without partial indexes would cause sequential scans on pending items. | Added `V110_1` partial indexes for pending requests and active fraud reports. | CLOSED |

---

## 2. Operational Risks & Mitigations

| Risk | Likelihood | Impact | Mitigation Strategy |
| :--- | :--- | :--- | :--- |
| **Compromised Verified Employer Account** | Low | High | Decoupled job authenticity rules. Even verified corporate accounts have listings scanned for upfront fees, suspicious contacts, and salary anomalies. |
| **Malicious Candidate Report Spam** | Medium | Medium | Rate-limiting enforced at 5 reports/hour/user, and deduplication blocks spamming multiple reports for the same job listing. |
| **Accidental Evidence Leak** | Low | Critical | Verification evidence documents and reviewer investigation notes are strictly isolated to admin endpoints. |

