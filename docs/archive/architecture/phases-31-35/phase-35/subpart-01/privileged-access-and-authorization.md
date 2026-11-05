# Module 35 — Privileged Access and Authorization Architecture

## 1. Overview
Privileged access in an enterprise multi-tenant recruitment platform requires defense-in-depth authorization to prevent unauthorized tenant data exfiltration, unauthorized system configuration changes, and rogue administrative actions. Module 35 formalizes privileged role hierarchies, permission matrices, and execution safeguards.

---

## 2. Privileged Role Hierarchy & Capability Matrix

| Role | Principal Scope | Capabilities | Separation of Duties | MFA Required |
|---|---|---|---|---|
| `ROLE_SUPER_ADMIN` | Platform-wide root | Full operational control, emergency kill-switches, maintenance mode, configuration approvals, incident command. | Cannot approve own configuration proposals. | Mandatory |
| `ROLE_ADMIN` | Platform operations / SRE | Incident declaration, triage, mitigation, observability inspection, proposing configuration changes. | Can propose changes; cannot self-approve production values. | Mandatory |
| `ROLE_COMPANY_OWNER` | Tenant organization root | Subscription tier management, tenant recruiter management, tenant feature flag overrides. | Enforced within tenant scope. | Recommended |
| `ROLE_COMPANY_ADMIN` | Tenant operational admin | Job creation/publishing, applicant pipeline management, interview schedule management. | Scoped to tenant data boundary. | Recommended |

---

## 3. Separation of Duties (Two-Person Rule)
Module 35 enforces the two-person rule for production configuration changes via `PlatformConfigurationGovernanceServiceImpl`:
```java
if (change.getRequestedBy() != null && change.getRequestedBy().equalsIgnoreCase(approverEmail)) {
    auditLogService.logAction(
            null, approverEmail, null, null,
            "CONFIGURATION_APPROVAL_REJECTED_SOD",
            "Separation of duties violation: Requester attempted self-approval",
            "SECURITY_VIOLATION", AuditSeverity.HIGH, "FAILURE", null,
            "{\"changeRef\":\"" + changeRef + "\"}"
    );
    throw new SecurityException("Separation of duties violation: Requester (" + approverEmail + 
            ") cannot approve their own configuration change.");
}
```

### Invariants Enforced:
1. **No Self-Approval**: Proposals authored by Administrator A cannot be approved by Administrator A.
2. **Review Integrity**: Configuration changes in `DRAFT` status cannot be approved until formally submitted for review (`PENDING_APPROVAL`).
3. **Publication Precondition**: Only configurations with status `APPROVED` can be published to the live environment.

