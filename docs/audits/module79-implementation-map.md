# Module 79 — Implementation Architecture Map

## Incident Communications, Service Status & Recovery Updates

**Phase:** Phase 16 — Major Incidents & Enterprise Escalations  
**Module:** 79 of 120  
**Target Migration:** `V290_1__incident_communications_service_status_and_recovery_updates.sql`  

---

### Architectural Boundaries
1. **Module 76 Reuse**: Reads authoritative `MajorIncidentEntity` (reference, severity, lifecycle state, incident commander).
2. **Module 77 Reuse**: Reads authorized customer-impact summaries from `IncidentImpactAssessmentEntity`.
3. **Module 78 Reuse**: Reads escalation context from `SupportEscalationEntity`.
4. **Module 80 Boundary Protection**: Strictly NO post-incident reviews, root cause analyses, or preventive actions in this module.

### Core Database Entities
1. `IncidentCommunicationEntity`: Primary communication record with visibility, audience, version, and approval/publication status.
2. `IncidentCommunicationVersionEntity`: Immutable version snapshots with content history and diff tracking.
3. `IncidentCommunicationApprovalEntity`: Audit log of reviewer actions, approvals, rejections with reasons.
4. `IncidentServiceStatusEntity`: Live status of platform capabilities and components during incidents.
5. `IncidentRecoveryUpdateEntity`: Detailed recovery stage progress with explicit uncertainty flags.
6. `IncidentCommunicationDeliveryRecordEntity`: Notification delivery telemetry across email, banners, webhooks.
7. `IncidentPublicationAuditRecordEntity`: Append-only event history of all communication actions.

### Security Invariants
- `AUDITOR_ZERO_MUTATION_GUARD`: `ROLE_SUPPORT_AUDITOR` is strictly read-only.
- `SEPARATION_OF_DUTIES`: Author cannot approve customer/public-facing communications without manager override.
- `APPROVED_VERSION_LOCK`: Only the exact approved version can be published; modifications invalidate approval.
- `PUBLIC_STATUS_ISOLATION`: Public endpoints never expose internal notes, customer details, or unapproved content.

