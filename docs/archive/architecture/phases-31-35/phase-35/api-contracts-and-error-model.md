# Module 35 — API Contracts and Error Model Architecture

## 1. Overview
Module 35 exposes RESTful endpoints under `/api/v1/admin/operations/**` and `/api/super-admin/operations/**`. All responses strictly adhere to the standard HirrApp `ApiResponse<T>` envelope.

---

## 2. API Endpoints Contract

### 2.1 Operations Overview & Privileged Access
- `GET /api/v1/admin/operations/summary` &rarr; Returns `OperationsSummaryDto` (system status, incident metrics, pending approvals count, kill switch states).
- `GET /api/v1/admin/operations/privileged-access/roles` &rarr; Returns `List<PrivilegedAccessSummaryDto>` (roles, user counts, capabilities, SoD flags).
- `POST /api/v1/admin/operations/emergency-controls/toggle` &rarr; Toggles emergency kill-switch or maintenance mode. Returns boolean.

### 2.2 Incident Management
- `GET /api/v1/admin/operations/incidents` &rarr; Returns `PageResponse<AdminIncidentDto>` filtered by status, severity, service.
- `GET /api/v1/admin/operations/incidents/{incidentId}` &rarr; Returns `AdminIncidentDto` with full timeline notes.
- `POST /api/v1/admin/operations/incidents` &rarr; Declares a new incident.
- `PUT /api/v1/admin/operations/incidents/{incidentId}/status` &rarr; Updates lifecycle state (validates state transitions).
- `POST /api/v1/admin/operations/incidents/{incidentId}/timeline` &rarr; Appends an operational note to the incident timeline.

### 2.3 Configuration Governance
- `GET /api/v1/admin/operations/configurations` &rarr; Returns `PageResponse<PlatformConfigurationChangeDto>`.
- `POST /api/v1/admin/operations/configurations/propose` &rarr; Proposes a new configuration value (DRAFT).
- `POST /api/v1/admin/operations/configurations/{changeRef}/approve` &rarr; Approves proposal (enforces Separation of Duties).
- `POST /api/v1/admin/operations/configurations/{changeRef}/reject` &rarr; Rejects proposal with required reason.
- `POST /api/v1/admin/operations/configurations/{changeRef}/publish` &rarr; Publishes approved configuration to production.
- `POST /api/v1/admin/operations/configurations/{changeRef}/rollback` &rarr; Rolls back configuration to a target historical version.

---

## 3. Error Model & Response Structure
Errors return standard HTTP status codes accompanied by structured details:
- **`400 Bad Request`**: Thrown on missing fields, invalid state transitions (`IllegalStateException`), or blank emergency justification (`IllegalArgumentException`).
- **`403 Forbidden`**: Thrown on Separation of Duties violations (`SecurityException`) or non-Super Admin attempting emergency control.
- **`404 Not Found`**: Thrown when referencing non-existent incident or configuration change reference.

