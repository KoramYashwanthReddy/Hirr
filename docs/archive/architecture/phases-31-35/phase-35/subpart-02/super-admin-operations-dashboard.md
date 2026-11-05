# Module 35 — Super Admin Operations Dashboard Architecture

## 1. Overview
The Operations Dashboard provides a mission-control user interface for HirrApp Super Administrators. Built in compliance with HirrApp enterprise frontend standards, the UI uses strictly semantic HTML5, CSS3, and Vanilla JavaScript with zero external frameworks.

---

## 2. UI Layout & Component Organization

### 2.1 File Structure
- `frontend/app/superadmin/operations/index.html`: Dashboard template and modal dialogues.
- `frontend/app/superadmin/operations/operations.css`: High-contrast dark-mode MNC styling, responsive CSS grids, and status badges.
- `frontend/app/superadmin/operations/operations.api.js`: Vanilla JavaScript API client wrapping `fetch()` with Bearer token authentication, correlation IDs, and error normalization.
- `frontend/app/superadmin/operations/operations.js`: Dynamic state controller handling tab navigation, auto-refresh polling (10s), modal triggers, and form submissions.

---

## 3. Operational Panes & Capabilities

1. **Operations Overview & Health Banner**:
   - Displays real-time status (`HEALTHY`, `DEGRADED`, `DOWN`).
   - Metrics cards: Active Incidents, Critical Sev 1-2 Incidents, Pending Config Changes, Maintenance Mode Status, Workflow Kill-Switch Status.
2. **Incident Management Console**:
   - Filterable table by status (`OPEN`, `ACKNOWLEDGED`, etc.) and severity (`SEV_1_CRITICAL`, etc.).
   - Actions to view incident details, inspect chronological timeline entries, add operational notes, and transition lifecycle state.
3. **Configuration Governance Panel**:
   - Filterable by configuration category (`RATE_LIMITING`, `SECURITY`, `OBSERVABILITY`, etc.).
   - Displays key, version, proposed value, requester, approver, and actions.
   - Separation of duties enforcement feedback inline.
4. **Privileged Access & RBAC Directory**:
   - Summary of privileged roles, active account counts, high-impact capabilities, and least-privilege audit baselines.
5. **Emergency Operations Dialog**:
   - Modal prompt with mandatory justification requirement for triggering the global workflow kill switch or platform maintenance mode.

