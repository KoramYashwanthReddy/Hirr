# Module 33 — Personal Data Export and Disclosure Controls

## 1. Regulatory Context (GDPR Article 15 & CCPA DSAR)
A candidate is legally entitled to obtain confirmation as to whether personal data concerning them is being processed, and access to that personal data. However, disclosure must not adversely affect the rights and freedoms of others (GDPR Art. 15(4)), including employer confidential deliberations, trade secrets, and internal evaluation rubrics.

---

## 2. Inclusions vs. Exclusions Matrix

| Data Domain | Included in Candidate Export | Strictly Excluded / Redacted | Rationale |
|---|---|---|---|
| **Identity & Contact** | `fullName`, `email`, `phone`, `accountCreatedAt` | Salted password hashes, MFA secrets, internal user flags | Security invariants; credential protection. |
| **Job Applications** | `jobTitle`, `companyName`, `appliedDate`, `status`, `formAnswersJson` | `notes`, internal interviewer feedback, numerical scorecard ratings | Protects interviewer confidentiality and proprietary assessment criteria. |
| **Recruitment Communications** | `subject`, `contentPreview`, `category`, `channel`, `sentAt` | Internal recruiter deliberation threads, company-internal comments | Candidate is only entitled to communications addressed to or received from them. |
| **Pre-Hire Evidence** | `documentName`, `submittedAt`, `status` | Internal background investigator logs, proprietary scoring formulas | Candidate can see what they submitted and verification state. |
| **Job Offers** | Accepted offer terms (`jobTitle`, `status`, `proposedStartDate`) | Internal salary bands, compensation approval hierarchies, superseded draft terms | Discloses final agreed contract terms without leaking corporate compensation bands. |

---

## 3. Candidate Data Export Schema (`CandidateDataExportDto`)

```json
{
  "candidateId": 105,
  "candidateEmail": "jane.doe@example.com",
  "candidateName": "Jane Doe",
  "exportedAt": "2026-10-29T10:30:00",
  "exportScope": "GDPR_ARTICLE_15_ACCESS_RIGHT",
  "applications": [
    {
      "applicationId": 501,
      "jobTitle": "Lead Systems Architect",
      "companyName": "Acme Corp",
      "appliedDate": "2026-09-15",
      "status": "APPLIED",
      "formAnswers": "{\"yearsExperience\": 10}"
    }
  ],
  "communications": [...],
  "preHireSubmissions": [...],
  "acceptedOffers": [...],
  "complianceMetadata": {
    "regulatoryStandard": "GDPR / CCPA / DSAR",
    "internalDeliberationsRedacted": true,
    "salaryBenchmarksRedacted": true
  }
}
```

