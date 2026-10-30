# Module 27 — Security & Tenant Isolation Report

## 1. Security Architecture Principles
Module 27 adheres strictly to zero-trust application security principles:
1. **Server-Side Enforcement**: All authorization, verification status checks, and readiness calculations are executed strictly on the backend.
2. **Multi-Tenant Isolation**: Tenant boundaries are verified on every recruiter operation via `CompanyAccessPolicyService`.
3. **Candidate Data Protection**: Candidates can only view and interact with their own onboarding checklist and evidence submissions.
4. **Anti-Tampering & Auditability**: Review outcomes, failures, and waivers require durable attribution with immutable actor snapshots.

## 2. Threat Modeling & Mitigation Analysis

| Threat / Attack Vector | Mitigation in Module 27 |
| :--- | :--- |
| **Cross-Tenant Workflow Access** | Recruiter operations require matching `companyId`. Controller enforces active company membership; service validates entity `companyId` matches tenant context. |
| **Candidate Privilege Escalation** | `getAuthenticatedRecruiter()` blocks `Role.USER` accounts from managing workflows, reviewing cases, or waiving prerequisites. |
| **Evidence Spoofing** | Candidate can only submit documents where `ApplicationDocument.candidateId` matches their authenticated user ID. |
| **Premature / Unauthorized Hiring** | `confirmFinalHiring()` authoritatively recalculates readiness on the server. If any mandatory check is incomplete, it fails with `IllegalStateException`. |
| **Duplicate / Concurrency Replays** | Protected by unique `idempotencyKey` constraint on `final_hiring_confirmations` and idempotency short-circuit. |
| **Silent Review Overrides** | Waivers require mandatory `waiverReason` and persist `isWaived = true`, preventing disguised exemptions. |

## 3. Regulatory & Compliance Considerations
- Candidate identification and right-to-work documents are treated as sensitive compliance artifacts.
- Reviewer feedback notes are stored with timestamps, satisfying SOC2 and GDPR audit requirements for enterprise recruitment platforms.

