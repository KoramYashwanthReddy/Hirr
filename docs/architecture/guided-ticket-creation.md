# Module 27 — Role-Aware Support Request Creation & Guided Issue Reporting

## Overview
Module 27 delivers a role-aware, multi-step guided support request creation experience for HirrApp's Enterprise Support System (Phase 6, Module 2 of 5). It enables individual candidates and corporate organization members to report issues with dynamic taxonomy discovery, customer-reported urgency and impact, dynamic category-specific custom fields, and duplicate-submission protection via durable idempotency.

---

## Architectural Principles & Invariants

1. **Server-Derived Requester Context**:
   - The requester's identity (`userId`, `email`, `displayName`) is derived strictly from the Spring Security authentication context.
   - Requesters cannot impersonate other users or forge request identities.

2. **Role & Privilege Enforcement**:
   - Customers can self-report urgency (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) and customer impact (`INDIVIDUAL_USER`, `SINGLE_COMPANY`).
   - Customers are strictly blocked from submitting authoritative defect severities (e.g., `SEV_1`). Only support agents and platform admins with write permissions can set authoritative severities.

3. **Organizational Scope & Tenant Isolation**:
   - Company tenant scopes (`companyId`) are validated against verified team memberships and authorized company scopes.
   - Cross-tenant ticket creation attempts are rejected with `400 Bad Request`.

4. **Dynamic Taxonomy & Custom Fields**:
   - Active categories and matching subcategories are retrieved dynamically from the Module 22 classification engine.
   - Dynamic custom fields adapt to the selected category and subcategory without hardcoded forms.

5. **Durable Idempotency & Duplicate Submission Prevention**:
   - Requests carry an optional `Idempotency-Key` HTTP header.
   - Duplicate submissions within the 24-hour expiration window return the cached creation response without creating duplicate ticket entities.
   - Conflicting payloads with an identical key are rejected with `409 Conflict`.

---

## API Endpoints

- `GET /api/v1/support/ticket-requests/configuration`: Returns active guided reporting configuration including selectable categories, subcategories, and user's authorized company contexts.
- `GET /api/v1/support/ticket-requests/custom-fields?categoryId={id}&subcategoryId={id}`: Dynamically retrieves applicable custom fields for the selected taxonomy.
- `POST /api/v1/support/ticket-requests/guided-submit`: Submits a guided support request with role validation, dynamic custom field verification, and optional `Idempotency-Key` header.

