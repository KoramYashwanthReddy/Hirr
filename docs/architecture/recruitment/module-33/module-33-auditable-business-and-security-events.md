# Module 33 — Auditable Business and Security Events

## 1. Domain Event Taxonomy

Module 33 captures and audits both high-value business transitions and security-relevant administrative actions across Modules 14 through 32.

---

## 2. Event Catalog & Security Matrix

| Event Type | Resource Type | Default Classification | Trigger Condition |
|---|---|---|---|
| `APPLICATION_STATUS_CHANGED` | `JOB_APPLICATION` | `INTERNAL` | Application moves through pipeline stages (Applied $\to$ Screened $\to$ Interviewing $\to$ Offered). |
| `INTERVIEW_COMPLETED` | `INTERVIEW` | `CONFIDENTIAL` | Interviewer records structured evaluation scorecards. |
| `HIRING_DECISION_RECORDED` | `HIRING_DECISION` | `CONFIDENTIAL` | Hiring committee records formal hiring recommendation. |
| `HIRING_DECISION_APPROVED` | `HIRING_DECISION` | `CONFIDENTIAL` | Required signatories approve candidate hire. |
| `JOB_OFFER_GENERATED` | `JOB_OFFER` | `CONFIDENTIAL` | Compensation package configured and drafted. |
| `JOB_OFFER_APPROVED` | `JOB_OFFER` | `CONFIDENTIAL` | VP/Finance approval workflow completed. |
| `JOB_OFFER_DELIVERED` | `JOB_OFFER` | `RESTRICTED_PII` | Formal offer letter dispatched to candidate. |
| `JOB_OFFER_ACCEPTED` | `JOB_OFFER` | `RESTRICTED_PII` | Candidate executes offer acceptance. |
| `PRE_HIRE_VERIFICATION_INITIATED` | `PRE_HIRE_CASE` | `RESTRICTED_PII` | Background check or prerequisite verification triggered. |
| `PRE_HIRE_VERIFICATION_COMPLETED` | `PRE_HIRE_CASE` | `RESTRICTED_PII` | Identity, education, and criminal checks verified. |
| `FINAL_HIRING_CONFIRMED` | `FINAL_HIRE` | `RESTRICTED_PII` | Candidate converted to confirmed hire; ready for HRIS ingestion. |
| `RECRUITMENT_COMMUNICATION_SENT` | `COMMUNICATION` | `RESTRICTED_PII` | Candidate notification or interview invitation dispatched. |
| `PRIVACY_REQUEST_SUBMITTED` | `PRIVACY_REQUEST` | `RESTRICTED_PII` | Candidate initiates DSAR export or erasure request. |
| `PRIVACY_DATA_EXPORTED` | `CANDIDATE_DATA_EXPORT` | `RESTRICTED_PII` | Safe candidate SAR package compiled and downloaded. |
| `PRIVACY_DELETION_EXECUTED` | `PRIVACY_REQUEST` | `RESTRICTED_PII` | Referential-safe pseudonymization completed. |
| `PRIVACY_DELETION_BLOCKED` | `PRIVACY_REQUEST` | `RESTRICTED_PII` | Deletion rejected due to active litigation hold. |
| `LEGAL_HOLD_PLACED` | `LEGAL_HOLD` | `CONFIDENTIAL` | Legal department imposes preservation hold. |
| `LEGAL_HOLD_RELEASED` | `LEGAL_HOLD` | `CONFIDENTIAL` | Legal department lifts preservation hold. |
| `RETENTION_SWEEP_EXECUTED` | `RETENTION_POLICY` | `INTERNAL` | Scheduled background job purges or anonymizes expired records. |

---

## 3. Threat Model & Audit Resistance

- **Repudiation Prevention:** All audit actions bind `actorEmail`, `ipAddress`, and `tenantId` to immutable hash chains.
- **Insider Threat Mitigation:** Database administrators cannot alter historical audit records without breaking SHA-256 chain validation on `GET /api/v1/recruitment/governance/audit/integrity`.

