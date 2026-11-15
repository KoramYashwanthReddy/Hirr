# Module 127 — Security Incident Response, Threat Investigation & Breach Management
## Implementation Map & Forensic Incident Governance Specification

**Project:** HirrApp Ultimate Enterprise Support System  
**Phase:** 26 — Continuous Compliance, Automated Auditing & Enterprise Governance  
**Module:** 127 — Security Incident Response, Threat Investigation & Breach Management  
**Catalog:** `src/main/resources/architecture/security-incident-response-threat-investigation-breach-catalog.json`  

---

## 1. Executive Summary & Purpose

Module 127 delivers a comprehensive, auditable incident response and digital forensics management capability for the HirrApp platform. It empowers security responders, system administrators, and quality auditors to ingest real telemetry from authentic platform event sources, triage security incidents using risk-based severity, preserve evidence with SHA-256 cryptographic verification, execute safe and reversible containment actions through underlying domain services, conduct structured data-breach assessments, and record formal post-incident reviews.

---

## 2. Invariant Traceability & Enforcement Matrix

| Invariant Code | Invariant Name | Architectural Specification | Enforcement Point |
|---|---|---|---|
| `INV-INC-01` | Multi-Source Telemetry Intake & Cryptographic Event Fingerprinting | Normalized security events from authentication, tenant isolation, secrets, supply chain, and audit subsystems are fingerprinted using SHA-256 and deduplicated. | `app_security_events`, `SecurityIncidentServiceImpl.ingestSecurityEvent()` |
| `INV-INC-02` | Validated State-Machine Lifecycle & Explicit Reopening Guard | Strict state machine for incident progression (`NEW` -> `TRIAGED` -> `INVESTIGATING` -> `CONTAINMENT_IN_PROGRESS` -> `CONTAINED` -> `ERADICATION_IN_PROGRESS` -> `RECOVERY_IN_PROGRESS` -> `MONITORING` -> `RESOLVED` -> `CLOSED` -> `REOPENED`). Closed incidents require explicit authorized reopen transition. | `IncidentLifecycleValidator`, `app_security_incidents.status` |
| `INV-INC-03` | Decoupled Risk-Based Severity & Evidentiary Confidence | Severity levels (`SEV-1`, `SEV-2`, `SEV-3`, `SEV-4`, `INFORMATIONAL`) reflect potential operational impact, while confidence levels (`LOW`, `MEDIUM`, `HIGH`, `CONFIRMED`) track certainty. Severity changes require recorded justification. | `SecurityIncidentServiceImpl.triageIncident()`, `app_security_incidents` |
| `INV-INC-04` | Immutable Chronological Investigation Timeline & Non-Destructive Notes | All triage actions, notes, containment, evidence, and remediation tasks append to an immutable chronological timeline with UTC timestamps and actor metadata. | `app_incident_timeline_entries`, `app_incident_notes` |
| `INV-INC-05` | Verifiable SHA-256 Forensic Evidence & Least-Privilege Locker | Evidence records calculate a 64-character SHA-256 payload checksum. Sensitive forensic references enforce access control. | `app_incident_evidence`, `Sha256ChecksumVerifier` |
| `INV-INC-06` | Safe Bounded Containment Execution with Reversal Pathway & Tenant Isolation | Containment actions invoke actual domain services, check tenant scope (company users cannot trigger platform-wide containment), and provide a safe rollback path. | `IncidentContainmentDispatcher`, `app_incident_containment_actions` |
| `INV-INC-07` | Formal Personal Data Breach Assessment & Controlled Approval Notifications | Potential personal-data breaches follow a distinct workflow (`NOT_ASSESSED` to `RESPONSE_COMPLETE`). External notifications require explicit authorized approval and are never auto-sent. | `app_incident_breach_assessments`, `app_incident_notifications` |
| `INV-INC-08` | Auditor Zero-Mutation Guard & Mandatory Recovery Verification Criteria | Auditor role (`ROLE_SUPPORT_AUDITOR`) has read-only access. Resolving or closing incidents requires mandatory recovery verification checks. | `SupportSecurityEvaluator`, `RecoveryVerificationValidator` |

---

## 3. Real HirrApp Telemetry Sources & Detectors

1. **Authentication & Brute Force (`AUTH_DETECTOR`)**:
   - Emitted on repeated login failures against a specific account or IP address within a rolling window.
   - Grounded in `AuthServiceImpl`, `JwtAuthenticationFilter`, and `TokenBlacklistService`.
2. **Cross-Tenant Isolation Breach Attempt (`TENANT_GUARD`)**:
   - Emitted when an authenticated user attempts to access or mutate an entity belonging to a foreign tenant.
   - Grounded in `EnterpriseTenantIsolationServiceImpl` (Module 121).
3. **Privileged Escalation & Suspicious Admin Action (`ADMIN_ACTIVITY_MONITOR`)**:
   - Emitted when administrative roles are granted, step-up reauthentication fails repeatedly, or critical security settings are mutated.
   - Grounded in `AdvancedIdentitySecurityServiceImpl` (Module 122).
4. **Secrets Leakage & Unauthorized Access (`SECRETS_DETECTOR`)**:
   - Emitted on repeated decryption failures, unauthorized key access, or rotation anomalies.
   - Grounded in `SecretsManagementServiceImpl` (Module 123).
5. **Malicious Dependency & Vulnerability Alert (`SUPPLY_CHAIN_SCANNER`)**:
   - Emitted when automated SBOM scans detect CRITICAL CVEs with public exploits.
   - Grounded in `SupplyChainSecurityServiceImpl` (Module 124).
6. **Data Privacy Exfiltration & Retention Anomaly (`PRIVACY_DETECTOR`)**:
   - Emitted when bulk export or deletion requests fail authorization or violate retention holds.
   - Grounded in `DataPrivacyManagementServiceImpl` (Module 125).

---

## 4. Validated Incident Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> NEW: Intake / Ingestion
    NEW --> TRIAGED: Triage & Severity Assignment
    TRIAGED --> INVESTIGATING: Assign Investigator
    INVESTIGATING --> CONTAINMENT_IN_PROGRESS: Request Containment
    CONTAINMENT_IN_PROGRESS --> CONTAINED: Containment Executed & Verified
    CONTAINED --> ERADICATION_IN_PROGRESS: Eliminate Root Cause
    ERADICATION_IN_PROGRESS --> RECOVERY_IN_PROGRESS: System Restored
    RECOVERY_IN_PROGRESS --> MONITORING: Verify Controls
    MONITORING --> RESOLVED: Recovery Checklist Complete
    RESOLVED --> CLOSED: Closure Summary Approved
    CLOSED --> REOPENED: Explicit Reopening Rationale
    REOPENED --> INVESTIGATING: Re-investigation
```

---

## 5. Security & Authorization Matrix

| Action | Super Admin | Support Admin | Support Responder | Support Auditor | Company Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| View Dashboard / Incidents | Yes | Yes | Yes | Yes (Read-Only) | Yes (Company Scoped) |
| Ingest / Create Incident | Yes | Yes | Yes | No | Yes (Company Scoped) |
| Triage & Severity Change | Yes | Yes | Yes | No | No |
| Add Investigation Notes | Yes | Yes | Yes | No | No |
| Attach Forensic Evidence | Yes | Yes | Yes | No | No |
| Execute Local Containment | Yes | Yes | Yes | No | Yes (Company Scope Only) |
| Execute Platform Containment | Yes | Yes | No | No | No |
| Reverse Containment | Yes | Yes | No | No | No |
| Breach Impact Assessment | Yes | Yes | Yes | No | No |
| Approve Breach Notification | Yes | Yes | No | No | No |
| Verify Recovery Checklist | Yes | Yes | Yes | No | No |
| Close Incident | Yes | Yes | No | No | No |
| Reopen Incident | Yes | Yes | No | No | No |
| Conduct Post-Incident Review| Yes | Yes | Yes | No | No |

