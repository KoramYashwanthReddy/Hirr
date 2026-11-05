# Module 35 — Security, Privacy and Threat Assessment Architecture

## 1. Overview
The Super Admin operations plane represents the highest-value attack surface on the HirrApp platform. A compromise here could allow global downtime, unauthorized data modification, or tenant data leakage. Module 35 enforces zero-trust architecture, strict threat mitigations, and automated redaction.

---

## 2. Threat Modeling & STRIDE Mitigations

| Threat Category | Potential Attack Vector | Module 35 Architectural Mitigation |
|---|---|---|
| **Spoofing** | Attacker impersonating Super Admin via forged headers. | Cryptographic verification of JWT principal via Spring Security; rejection of spoofed headers. |
| **Tampering** | Rogue admin modifying past incident logs or audit trails. | Append-only database tables, lack of update/delete endpoints on timeline and audit repositories. |
| **Repudiation** | Operator denying having published a faulty configuration change or disabled a kill-switch. | Mandatory immutable audit log recording `actorEmail`, remote IP address, timestamp, and justification. |
| **Information Disclosure** | Candidate resume details or API secrets leaking into incident summaries or configs. | Regex-based `SensitiveDataRedactor` scrubbing JWTs, secrets, credit cards, and PII before persistence. Direct rejection of secrets in configuration values. |
| **Denial of Service** | Abuse of emergency kill-switch or maintenance mode to disrupt production operations. | Restricted strictly to `ROLE_SUPER_ADMIN` with required operational justification; real-time security alerts dispatched. |
| **Elevation of Privilege** | Standard tenant admin attempting to access platform operations endpoints. | `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")` enforced on all `/api/v1/admin/operations/**` routes. |

---

## 3. Data Privacy & Zero-AI Compliance
- **Zero-AI Mandate**: No third-party LLMs or generative algorithms are permitted in triage, classification, or recommendation of incident resolutions. All incident state transitions and approvals are deterministic.
- **Candidate PII Protection**: Incident titles and descriptions are sanitized to prevent accidental inclusion of applicant contact information or resume data.

