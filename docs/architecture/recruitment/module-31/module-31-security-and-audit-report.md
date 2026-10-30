# Module 31: Security & Audit Report

## 1. Security Architecture & Threat Modeling
Module 31 introduces administrative and automated recovery capabilities that alter entity statuses across the recruitment lifecycle. Consequently, strict security, authorization, and audit controls are enforced.

### 1.1 Threat Vectors & Mitigations
| Threat Vector | Description | Architectural Mitigation |
| :--- | :--- | :--- |
| **Unauthorized Compensation** | Malicious actor attempts to retract a signed offer or rescind a confirmed hire via compensation APIs. | Blocked by `RecruitmentCompensationGuard`. Reversing accepted offers requires manual review (`REQUIRES_MANUAL_INTERVENTION`); reversing confirmed hires is permanently blocked (`FORBIDDEN_POLICY`). |
| **Cross-Tenant Data Tampering** | An operator in Tenant A triggers reconciliation that accesses or modifies candidate records belonging to Tenant B. | All reconciliation queries enforce company/tenant ownership boundaries. |
| **Privilege Escalation** | Regular recruiters or interviewers trigger administrative reconciliation sweeps. | All operational endpoints in `RecruitmentConsistencyOperationsController` require `ROLE_RECRUITMENT_ADMIN` or `ROLE_PLATFORM_ADMIN`. |
| **Audit Log Tampering** | An attacker attempts to delete or alter discrepancy records in `recruitment_reconciliation_logs`. | Database row updates on `recruitment_reconciliation_logs` are restricted to status and resolution timestamp; deletion is restricted by database permissions. |

---

## 2. Role-Based Access Control (RBAC) Specification

| Endpoint / Operation | Allowed Roles | PreAuthorize SpEL |
| :--- | :--- | :--- |
| `GET /api/v1/recruitment/consistency/health` | `ROLE_RECRUITMENT_ADMIN`, `ROLE_PLATFORM_ADMIN`, `ROLE_AUDITOR` | `hasAnyRole('RECRUITMENT_ADMIN', 'PLATFORM_ADMIN', 'AUDITOR')` |
| `GET /api/v1/recruitment/consistency/discrepancies` | `ROLE_RECRUITMENT_ADMIN`, `ROLE_PLATFORM_ADMIN`, `ROLE_AUDITOR` | `hasAnyRole('RECRUITMENT_ADMIN', 'PLATFORM_ADMIN', 'AUDITOR')` |
| `POST /api/v1/recruitment/consistency/reconcile/sweep` | `ROLE_RECRUITMENT_ADMIN`, `ROLE_PLATFORM_ADMIN` | `hasAnyRole('RECRUITMENT_ADMIN', 'PLATFORM_ADMIN')` |
| `POST /api/v1/recruitment/consistency/reconcile/*` | `ROLE_RECRUITMENT_ADMIN`, `ROLE_PLATFORM_ADMIN` | `hasAnyRole('RECRUITMENT_ADMIN', 'PLATFORM_ADMIN')` |
| `POST /api/v1/recruitment/consistency/compensate/*` | `ROLE_PLATFORM_ADMIN` | `hasRole('PLATFORM_ADMIN')` |

---

## 3. Audit Trail Schema & Compliance
Every reconciliation action records an immutable audit record:
- **`id`**: Unique monotonic identifier.
- **`reconciliation_type`**: Enumerated category (`OFFER_ACCEPTANCE_TO_PREHIRE`, `FINAL_HIRING_TO_APPLICATION`, etc.).
- **`entity_id` & `entity_type`**: Precise identifier and table of the target domain entity.
- **`discrepancy_details`**: Plaintext description of the detected anomaly.
- **`status`**: `DETECTED`, `RESOLVED`, or `FAILED`.
- **`remediation_action`**: Exact programmatic action applied.
- **`created_at` & `resolved_at`**: Timestamps recording detection and convergence.

