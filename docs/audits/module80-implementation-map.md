# Module 80 — Implementation Architecture Map

## Post-Incident Reviews, Root Cause Reports & Preventive Action Management

**Phase:** Phase 16 — Major Incidents & Enterprise Escalations  
**Module:** 80 of 120 (Phase 16 Final Module)  
**Target Migration:** `V291_1__post_incident_reviews_root_cause_reports_and_preventive_action_management.sql`  

---

### Architectural Boundaries & Reuse
1. **Module 76 Reuse**: References authoritative `MajorIncidentEntity` (incident reference, severity, timestamps for MTTA/MTTR/MTTD, and incident timeline events).
2. **Module 77 Reuse**: Ingests authorized customer impact assessments and verified/unverified customer count classifications.
3. **Module 78 Reuse**: Reuses escalation context, decisions, and escalation timelines as evidence.
4. **Module 79 Reuse**: Integrates approved communication announcements, public advisories, and recovery milestones into the review timeline.
5. **Phase 17 Boundary Protection**: Strictly NO Module 81+ entities, tables, or premature migrations ($\ge 292$).

---

### Core Database Entities
1. `PostIncidentReviewEntity`: Primary PIR record (`PIR-YYYY-XXXX`) tracking review lifecycle, lead, target and actual completion dates, MTTA/MTTR/MTTD metrics, response effectiveness, approval, and closure gates.
2. `ReviewParticipantEntity`: Review participants with responsibilities and meeting attendance tracking.
3. `ReviewFindingEntity`: Structured root causes and contributing factors (`FND-YYYY-XXXX`) with categories, confidence, verification state, and revision history.
4. `ReviewTimelineAnnotationEntity`: Integrated timeline entries distinguishing recorded system facts from reviewer-added observations.
5. `ReviewEvidenceReferenceEntity`: Explicit links to diagnostic logs, dashboards, communication artifacts, and metrics (`EVD-YYYY-XXXX`).
6. `ReviewReportVersionEntity`: Complete structured 19-section report snapshots with author, approval status, and version immutability.
7. `CorrectivePreventiveActionEntity`: CAPA items (`ACT-YYYY-XXXX`) tracking category, owner, due date, blocker reasons, completion evidence, independent verification, and residual risk.
8. `ReviewAuditLogEntity`: Append-only governance audit log of all PIR and CAPA transitions.

---

### Security & Invariant Rules
- `AUDITOR_ZERO_MUTATION_GUARD`: `ROLE_SUPPORT_AUDITOR` is strictly read-only across all review, finding, report, action, and verification operations.
- `INDEPENDENT_ACTION_VERIFICATION`: The action owner cannot verify their own completed corrective/preventive action unless super admin. An independent verifier is required.
- `APPROVED_REPORT_VERSION_LOCK`: Material edits to an approved report invalidate approval and reset status to `REPORT_DRAFT`.
- `REVIEW_CLOSURE_GATE_ENFORCEMENT`: A review cannot be closed while mandatory actions are incomplete/unverified without an explicit authorized override.
- `EXPLICIT_UNCERTAINTY_REPRESENTATION`: Undetermined root causes or unknown impact figures are explicitly recorded as unknown rather than assumed to be zero.

