# MODULE 23 ACCEPTANCE CHECKLIST: TICKET PRIORITY, SEVERITY, URGENCY & CUSTOMER IMPACT CLASSIFICATION

## 1. Domain Model
- [x] Priority, severity, urgency, and customer impact have distinct, non-conflated representations.
- [x] The existing ticket model (`SupportTicketService`, `TicketDto`, `CreateTicketRequest`) is extended cleanly without secondary entities.
- [x] Classification values have stable, validated codes and rank orders.
- [x] Inactive definitions are rejected on new assignment while preserving readability on historical tickets.

## 2. Backend & APIs
- [x] Priority, severity, urgency, customer impact, and recommendations are persisted and queryable.
- [x] Invalid codes, unpermitted customer values, and inactive states are rejected with clear error messages.
- [x] Partial classification updates preserve unrelated ticket properties.
- [x] Administrative configuration endpoints enforce `hasAnyRole('ADMIN', 'SUPER_ADMIN')`.
- [x] Deterministic priority matrix evaluates recommendations with impact escalations.

## 3. Security & Tenant Isolation
- [x] Customers cannot forge authoritative `CRITICAL` or `URGENT` operational priority.
- [x] Customers cannot assign authoritative defect severity (`SEV_1`, `SEV_2`).
- [x] `PLATFORM_WIDE` and `MULTIPLE_COMPANIES` impact classifications require support agent or admin authority.
- [x] Customers without verified company scope cannot report `SINGLE_COMPANY` impact.
- [x] Cross-tenant ticket classification updates are rejected via anti-IDOR checks.

## 4. Frontend Integration
- [x] Customer ticket creation form exposes requested urgency and self-reported impact.
- [x] Support agent console provides an interactive classification triage editor.
- [x] Priority & Impact Policy Center tab provides administration tables for all dimensions and matrix rules.
- [x] Real-time recommendation updates dynamically as agents select severity, urgency, and impact.
- [x] Form inputs, validations, empty states, and KPI metrics are fully functional.

## 5. Data Integrity & Migration
- [x] Migration script `V239_1__ticket_priority_severity_urgency_and_impact_classification.sql` created.
- [x] Canonical `schema.sql` synchronized cleanly with `^^^` delimiters.
- [x] Public ticket references (`HIRR-XXXXXXXX`) remain immutable.
- [x] Historical data is safely preserved with default baselines (`SEV_3`, `MEDIUM`, `INDIVIDUAL_USER`, `NORMAL`).

## 6. Testing & Evidence
- [x] `TicketPriorityClassificationServiceTest`: 13 / 13 tests passed.
- [x] `SupportTicketServicePriorityTest`: 6 / 6 integration tests passed.
- [x] `TicketPriorityClassificationControllerTest`: 8 / 8 MockMvc tests passed.
- [x] `ticket-priority-governance.test.mjs`: 5 / 5 suites passed (40 / 40 tests across all support modules).

