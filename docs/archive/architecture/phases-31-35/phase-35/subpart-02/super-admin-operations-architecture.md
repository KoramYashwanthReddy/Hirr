# Module 35 — Super Admin Operations Architecture

## 1. Executive Summary
Module 35 delivers the enterprise operational governance, privileged access management, configuration change control, and incident lifecycle management system for the HirrApp recruitment SaaS platform. As HirrApp progresses along its 50-module microservices migration roadmap, Module 35 acts as the authoritative central control plane for platform operators, Site Reliability Engineers (SREs), security compliance officers, and system super administrators.

### Core Architecture Pillars
1. **Privileged Operations & RBAC**: Strict separation of duties, role-based capability boundaries, and mandatory authentication/MFA verification.
2. **Configuration Change Governance**: Dual-control two-person review for runtime configuration modifications, draft-to-publish workflows, rollback versioning, and prohibition of plaintext secrets.
3. **Enterprise Incident Lifecycle**: Finite state machine (`OPEN` &rarr; `ACKNOWLEDGED` &rarr; `INVESTIGATING` &rarr; `MITIGATED` &rarr; `RESOLVED` &rarr; `CLOSED`), SLA tracking, and correlation with Module 34 observability alerts and distributed trace spans.
4. **Emergency Kill-Switch Governance**: High-impact controls enabling platform maintenance mode (Module 30 integration) and global workflow suspension (Module 33 integration) with mandatory operational justification.
5. **Zero-AI & Data Privacy Mandates**: Strict deterministic evaluation without machine learning inference or generative models; redaction of credentials, API tokens, and candidate personally identifiable information (PII).

```mermaid
graph TD
    UI[Super Admin Operations Console<br/>HTML5 / CSS / Vanilla JS] -->|REST API with JWT & CSRF| Ctrl[SuperAdminOperationsController]
    Ctrl --> OpsSvc[SuperAdminOperationsService]
    Ctrl --> IncSvc[AdminIncidentService]
    Ctrl --> CfgSvc[PlatformConfigurationGovernanceService]
    
    IncSvc --> IncRepo[(admin_incidents)]
    IncSvc --> TimeRepo[(admin_incident_timeline)]
    CfgSvc --> CfgRepo[(platform_configuration_changes)]
    
    OpsSvc --> M34[Module 34 Observability Health Indicator]
    OpsSvc --> M33[Module 33 Workflow Kill Switch]
    OpsSvc --> M30[Module 30 Platform Maintenance Mode]
    
    IncSvc --> Audit[SuperAdminAuditLogService]
    CfgSvc --> Audit
    OpsSvc --> Audit
    Audit --> AuditTable[(super_admin_audit_logs)]
```

---

## 2. Component Architecture & System Boundaries

### 2.1 Control Plane Decoupling
To prepare for distributed microservices deployment, the operations subsystem is structured into decoupled domain services:
- **`AdminIncidentService`**: Manages incident creation, state transitions, timeline updates, alert-to-incident ingestion, and root-cause capture.
- **`PlatformConfigurationGovernanceService`**: Enforces configuration change proposals, safety checks against sensitive credentials, peer review approval, publication, and rollback.
- **`SuperAdminOperationsService`**: Aggregates platform health, incident metrics, pending approvals, and delegates emergency toggles to cross-module services (`WorkflowEmergencyControlService`, `PlatformGovernanceService`).

### 2.2 Security Boundary & Isolation
- All privileged endpoints require `ROLE_SUPER_ADMIN` or `ROLE_ADMIN`.
- Emergency control execution strictly mandates `ROLE_SUPER_ADMIN`.
- Separation of duties is cryptographically verified against the authenticated user principal: an administrator cannot approve or publish their own configuration proposal.

