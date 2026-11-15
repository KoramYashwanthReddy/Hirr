# Module 26 — Customer Support Portal & Personalized Support Dashboard

## Overview
Module 26 establishes the customer-facing experience for HirrApp's Enterprise Support System (Phase 6, Module 1 of 5). It provides individual candidates, customer organizations, and corporate members with a personalized dashboard consolidating support request statuses, real-time ticket metrics, attention-required alerts, customer-visible audit timelines, and company tenant context switching.

---

## Architectural Principles & Invariants

1. **Personalized Aggregation Without Duplicate Storage**:
   - Dashboard metrics (`totalTickets`, `openTickets`, `inProgressTickets`, `awaitingCustomerAction`, `resolvedTickets`, `closedTickets`) aggregate directly from canonical support ticket entities without denormalized divergence.
   - Calculations strictly map to validated Module 24 lifecycle states.

2. **Tenant Isolation & Company Context Switching**:
   - The customer can toggle between personal requests (`companyId = null`) and company-scoped requests (`companyId = COMP-XXX`).
   - Tenant boundary access policies prevent cross-tenant ticket enumeration or unauthorized status disclosure.

3. **Strict Visibility Boundary**:
   - Historical activity feeds strictly filter out `INTERNAL_ONLY` events, internal agent notes, and internal triage discussions.
   - Only `CUSTOMER_VISIBLE` and public milestone events appear on the customer dashboard.
   - Support agent identities are sanitized to privacy-preserving display labels (e.g., `Alice S.`, `Support Specialist`).

4. **Attention-Required Workflow**:
   - Tickets transitioned into `WAITING_FOR_CUSTOMER` status trigger the primary Attention Required callout banner.
   - The banner prominently displays the `waitingReason` recorded during agent transition, giving the candidate immediate actionable direction.

---

## API Endpoints

- `GET /api/v1/support/customer/dashboard?companyId={companyId}&recentLimit={recentLimit}`: Comprehensive personalized dashboard payload.
- `GET /api/v1/support/customer/dashboard/summary?companyId={companyId}`: Metric summary counters.
- `GET /api/v1/support/customer/dashboard/attention-required?companyId={companyId}`: Dedicated tickets awaiting user action.
- `GET /api/v1/support/customer/dashboard/recent-tickets?companyId={companyId}&limit={limit}`: Bounded recent ticket listing.
- `GET /api/v1/support/customer/tickets?companyId={companyId}&status={status}&page={page}&size={size}`: Paginated ticket retrieval for customer portal.

