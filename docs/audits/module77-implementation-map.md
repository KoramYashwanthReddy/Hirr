# HirrApp Module 77 — Architecture & Implementation Map
## Customer Impact Assessment & Cross-Department Incident Response

**Phase:** Phase 16 — Major Incidents & Enterprise Escalations  
**Module:** 77 of 120  
**Status:** IMPLEMENTED  
**Canonical Title:** Customer Impact Assessment & Cross-Department Incident Response  
**Roadmap Boundary:** Strictly Module 77 only. Database migration `V288_1`.

---

## 1. Domain Overview & Bounded Contexts

Module 77 extends the foundational major incident management capabilities introduced in Module 76 (`MajorIncidentEntity`, `MajorIncidentTimelineEventEntity`, etc.) by providing:
1. **Customer Impact Assessment**:
   - Structured assessment lifecycle: `NOT_STARTED` -> `IN_PROGRESS` -> `PRELIMINARY` -> `VERIFIED` -> `REQUIRES_REASSESSMENT` -> `COMPLETED`.
   - Distinct lifecycle from incident lifecycle (e.g. assessment can be `VERIFIED` while incident is `ACTIVE`; assessment can be `COMPLETED` while incident is `MONITORING`).
   - Confidence levels: `LOW`, `MEDIUM`, `HIGH`, `CONFIRMED`.
   - Limitations, uncertainty notes, reassessment reasons.
   - User count estimation: Confirmed users, Estimated users, calculation method, explicit `is_user_count_unknown` flag (never assuming 0 means no impact).
2. **Impact Dimensions**:
   - Classification: `PLATFORM_CAPABILITY`, `CUSTOMER_SEGMENT`, `BUSINESS_FUNCTION`, `SERVICE_DEGRADATION`, `GEOGRAPHIC_REGION`.
   - Impact levels: `CONFIRMED`, `PROBABLE`, `POTENTIAL`, `UNKNOWN`.
3. **Affected Customer & Company Records**:
   - Non-mutating association to `com.hyrrapp.modules.superadmin.entity.Company`.
   - Inclusion basis, confirmed vs provisional status, source of assessment.
   - Soft removal audit trail with mandatory removal reason and actor tracking.
4. **Impact Evidence References**:
   - Pointers to tickets, timeline events, diagnostic logs, metric alerts, communication records.
   - Access-controlled verification and validation.
5. **Assessment History**:
   - Immutable snapshot log of all assessment status changes, actor details, and change summaries.
6. **Cross-Department Incident Response**:
   - Department participation records: `REQUESTED`, `ACKNOWLEDGED`, `IN_PROGRESS`, `BLOCKED`, `COMPLETED`, `CANCELLED`.
   - Links to canonical support departments (`support_departments` table).
   - Structured response requests (`REQ-YYYY-XXXX`) with priority (`P1_CRITICAL` through `P4_LOW`), lifecycle (`PENDING` -> `ACKNOWLEDGED` -> `IN_PROGRESS` -> `BLOCKED` -> `COMPLETED` / `CANCELLED`), assignments, blockers, completion summaries.
   - Directed Acyclic Graph (DAG) dependency tracking between response requests with DFS-based cycle detection.
   - Incident-level coordination summaries (unacknowledged, active, blocked, overdue).
7. **Incident Timeline Integration**:
   - Emits structured timeline events into `MajorIncidentTimelineEventEntity` for assessment updates and departmental response milestones.
8. **Security & Auditor Zero-Mutation Guard**:
   - Comprehensive authorization in `SupportSecurityEvaluator`.
   - Strict read-only enforcement for `ROLE_SUPPORT_AUDITOR` and `ROLE_SUPPORT_QUALITY_AUDITOR`.

---

## 2. Database Schema & Migration (V288_1)

Migration file: `src/main/resources/db/manual/V288_1__customer_impact_assessment_and_cross_department_incident_response.sql`
- `incident_impact_assessments`
- `incident_impact_dimensions`
- `incident_affected_companies`
- `incident_impact_evidence`
- `incident_assessment_history`
- `incident_department_participations`
- `incident_response_requests`
- `incident_response_dependencies`

---

## 3. REST API Matrix

Base path: `/api/v1/support/major-incidents/{incidentId}/...`
- `POST /impact-assessments` - Create impact assessment
- `GET /impact-assessments` - Get impact assessment for incident
- `PUT /impact-assessments` - Update preliminary assessment details
- `POST /impact-assessments/dimensions` - Add impact dimension
- `DELETE /impact-assessments/dimensions/{dimensionId}` - Remove impact dimension
- `POST /impact-assessments/companies` - Associate affected company
- `DELETE /impact-assessments/companies/{companyAssociationId}` - Remove affected company (with reason)
- `POST /impact-assessments/evidence` - Attach impact evidence reference
- `POST /impact-assessments/verify` - Verify assessment
- `POST /impact-assessments/reopen` - Reopen/reassess assessment
- `GET /impact-assessments/history` - Get assessment audit history
- `GET /api/v1/support/major-incidents/impact-metrics` - Overview metrics for impact dashboard
- `POST /department-response/participations` - Request department participation
- `GET /department-response/participations` - List participating departments
- `PUT /department-response/participations/{participationId}` - Update participation status & notes
- `POST /department-response/requests` - Create response request
- `GET /department-response/requests` - List incident response requests
- `GET /department-response/requests/{requestId}` - Get response request detail
- `PUT /department-response/requests/{requestId}/assign` - Assign responder
- `PUT /department-response/requests/{requestId}/status` - Update request status
- `PUT /department-response/requests/{requestId}/blocker` - Record blocker reason
- `PUT /department-response/requests/{requestId}/submit` - Submit response and complete
- `POST /department-response/dependencies` - Add response dependency (cycle detected)
- `DELETE /department-response/dependencies/{dependencyId}` - Remove dependency
- `GET /department-response/coordination-summary` - Get coordination summary

