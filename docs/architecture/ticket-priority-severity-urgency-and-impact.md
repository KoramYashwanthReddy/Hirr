# ARCHITECTURAL DESIGN SPECIFICATION: TICKET PRIORITY, SEVERITY, URGENCY & CUSTOMER IMPACT CLASSIFICATION

## 1. Domain Overview & Purpose
**Module 23 of 120** establishes a decoupled, multi-dimensional classification foundation for the HirrApp Enterprise Support System.

In enterprise support operations, conflating priority, severity, urgency, and customer impact into an ambiguous label (e.g., "High", "Critical") leads to incorrect resource allocation, skewed operational metrics, and SLA distortion. Module 23 enforces strict conceptual decoupling across four orthogonal classification dimensions:

1. **Priority (Handling Order)**:
   - Measures how quickly a ticket should be triaged and addressed relative to all other active work.
   - Authoritative values: `CRITICAL` (rank 1), `URGENT` (rank 2), `HIGH` (rank 3), `NORMAL` (rank 4), `LOW` (rank 5).
   - Monotonic convention: lower rank order integer indicates higher operational urgency.
2. **Severity (Defect Seriousness)**:
   - Measures the objective technical and functional impact of the underlying defect or failure.
   - Authoritative values: `SEV_1` (Catastrophic — Outage/Exploit), `SEV_2` (Major — Core workflow blocked without workaround), `SEV_3` (Moderate — Feature impaired with workaround), `SEV_4` (Minor — Superficial/cosmetic).
   - Independent of customer subscription tier or requester urgency.
3. **Urgency (Time Sensitivity)**:
   - Measures how quickly action is needed to prevent expanding harm or imminent operational deadlines.
   - Authoritative values: `CRITICAL` (Immediate action needed), `HIGH`, `MEDIUM`, `LOW`.
4. **Customer Impact (Affected Scope)**:
   - Measures the population and tenant boundary of the issue.
   - Authoritative values: `PLATFORM_WIDE` (Multi-tenant platform impact), `MULTIPLE_COMPANIES` (Cross-tenant disruption), `SINGLE_COMPANY` (Entire company tenant), `MULTIPLE_USERS` (Team members), `INDIVIDUAL_USER` (Isolated individual).

---

## 2. Invariants & Security Architecture

### Invariant 1: Concept Orthogonality
Priority, severity, urgency, and customer impact must remain strictly orthogonal. For example:
- A single user unable to export payroll 10 minutes before deadline has `SEV_3` severity (isolated bug) but `CRITICAL` urgency, recommending `HIGH` priority.
- A platform-wide cosmetic misspelling has `PLATFORM_WIDE` impact but `SEV_4` severity and `LOW` urgency, recommending `LOW` priority.

### Invariant 2: Anti-Customer-Escalation Safeguard
Customers cannot set authoritative operational `CRITICAL` or `URGENT` priority, nor can they declare authoritative defect severity (`SEV_1`, `SEV_2`).
- Customers can submit their self-reported urgency (`customerReportedUrgency`) and perceived scope (`customerReportedImpact`).
- Authoritative priority for customer-submitted tickets defaults to `NORMAL` unless triaged by an authorized support agent.

### Invariant 3: Scope-Bounded Impact Invariant
- Customers without verified company scope cannot report `SINGLE_COMPANY` impact.
- `PLATFORM_WIDE` and `MULTIPLE_COMPANIES` impact classifications cannot be self-reported by customers (`customerSelectable = false`, `requiresAdminOverride = true`). They strictly require authorized support agent or platform administrator verification.

### Invariant 4: Deterministic Priority Matrix Recommendation
The system deterministically evaluates `(severity, urgency, impact)` against active matrix rules to generate a `recommendedPriority` and explanatory rationale.
- Recommendations never silently override permissions or ticket status.
- Support agents can accept the recommendation or manually override it with an audited `priorityOverrideReason`.

### Invariant 5: Inactive Level Compatibility
Inactivating a classification level prevents it from being newly assigned to tickets while preserving historical ticket records, searchability, and read operations without mutation.

---

## 3. Database Schema

### Tables Created / Altered
- `support_ticket_priorities`: id, code, name, description, rank_order, is_active, display_color, created_at, updated_at.
- `support_ticket_severities`: id, code, name, description, rank_order, is_active, display_color, created_at, updated_at.
- `support_ticket_urgencies`: id, code, name, description, rank_order, is_active, created_at, updated_at.
- `support_ticket_impacts`: id, code, name, description, scope_level, rank_order, is_active, requires_admin_override, customer_selectable, created_at, updated_at.
- `support_priority_matrix_rules`: id, rule_key, severity_code, urgency_code, impact_code, recommended_priority_code, description, is_active, created_at, updated_at.
- Altered `support_tickets`:
  - `severity VARCHAR(32) NOT NULL DEFAULT 'SEV_3'`
  - `urgency VARCHAR(32) NOT NULL DEFAULT 'MEDIUM'`
  - `customer_impact VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL_USER'`
  - `customer_reported_urgency VARCHAR(32)`
  - `customer_reported_impact VARCHAR(32)`
  - `recommended_priority VARCHAR(32)`
  - `priority_override_reason TEXT`

---

## 4. REST API Endpoints
Under `/api/v1/support/priority-classification`:
- `GET /summary`: Returns metadata counts and security invariants.
- `GET /options`: Role-aware options (customer vs support agent).
- `GET /priorities`: List active priorities.
- `GET /severities`: List active severities.
- `GET /urgencies`: List active urgencies.
- `GET /impacts`: List active impact definitions.
- `POST /recommend`: Deterministic priority recommendation evaluation.
- `PUT /tickets/{reference}`: Support agent updates ticket classification.
- Administrative endpoints under `/admin/*` for creating and toggling definitions.

