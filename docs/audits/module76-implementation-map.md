# Module 76 — Major Incident Management Service & Critical Case Coordination
## Architecture & Implementation Map

**System:** Ultimate Enterprise Support System  
**Phase:** Phase 16 — Major Incidents & Enterprise Escalations  
**Module:** 76 of 120  
**Status:** In Implementation  

---

### 1. Scope & Primary Objectives
Module 76 delivers HirrApp's authoritative, enterprise-grade Major Incident Management capability.
Authorized support personnel, incident commanders, escalation managers, and support administrators can declare, classify, coordinate, investigate, update, and resolve major service incidents affecting platform functionality or requiring multi-case operational triage.

Key Capabilities:
1. **Major Incident Record & Concurrency (`INC-YYYY-XXXX`)**: Unique incident identity, title, summary, category, severity, priority, and optimistic locking (`@Version`) to prevent concurrent overwrite.
2. **Severity Classification Model**: SEV-1 (Critical), SEV-2 (High), SEV-3 (Moderate), SEV-4 (Low) with mandatory justification on declaration and changes.
3. **Lifecycle State Machine**: `DECLARED` -> `TRIAGED` -> `ACTIVE` -> `MONITORING` -> `RESOLVED` -> `CLOSED` (or `CANCELLED`).
4. **Critical Case Coordination (`major_incident_case_links`)**: Links existing customer support cases to major incidents without mutating original case data; enforces duplicate link prevention.
5. **Ownership & Assignment History**: Assignment and reassignment of Incident Commanders with historical audit trail (`major_incident_assignment_history`).
6. **Chronological Timeline (`major_incident_timeline_events`)**: High-fidelity, server-timestamped event log recording all state transitions, commander assignments, case links, and task actions.
7. **Operational Tasks (`major_incident_tasks`)**: Scoped task tracking for coordinating incident mitigation and resolution steps.
8. **Internal Incident Notes (`major_incident_notes`)**: Append-only operational update stream.
9. **Duplicate & Related Incidents (`major_incident_relationships`)**: Association of related incidents preventing self-reference and preserving history.
10. **Resolution & Closure Workflows**: Explicit operational resolution requiring rationale and closure notes.
11. **Dedicated Incident Workspace UI**: Full frontend operational command center (`frontend/app/major-incident`).

---

### 2. Frozen Roadmap Boundaries
- **Module 76**: Major Incident Management Service & Critical Case Coordination (CURRENT)
- **Module 77**: Customer Impact Assessment & Cross-Department Incident Response (DEFERRED)
- **Module 78**: Escalation Manager Workspace, Executive Complaints & Critical Case Ownership (DEFERRED)
- **Module 79**: Incident Communications, Service Status & Recovery Updates (DEFERRED)
- **Module 80**: Post-Incident Reviews, Root Cause Reports & Preventive Action Management (DEFERRED)

**Migration Boundary**: `V287_1` is the sole migration for Module 76. Strictly no `V288+` files.

---

### 3. Core Domain Entities & Database Schema
1. `MajorIncidentEntity` (`major_incidents`)
2. `MajorIncidentCaseLinkEntity` (`major_incident_case_links`)
3. `MajorIncidentAssignmentHistoryEntity` (`major_incident_assignment_history`)
4. `MajorIncidentTimelineEventEntity` (`major_incident_timeline_events`)
5. `MajorIncidentTaskEntity` (`major_incident_tasks`)
6. `MajorIncidentNoteEntity` (`major_incident_notes`)
7. `MajorIncidentRelationshipEntity` (`major_incident_relationships`)

---

### 4. Security Invariants
- **Auditor Zero-Mutation Guard**: `ROLE_SUPPORT_AUDITOR` is strictly read-only across all endpoints.
- **Reviewer / Commander Eligibility**: Only authorized support personnel and commanders may perform lifecycle transitions and assignments.
- **Tenant Isolation**: Non-support users cannot access incident queues or management actions.

