# Module 52: Billing Configuration & Controlled Plan Publishing Console — Architecture Specification

## 1. Executive Summary

Module 52 establishes an enterprise-grade administration and publishing governance engine for subscription plans and global billing configuration within HirrApp. It bridges the plan catalog domain, authoritative pricing engine, subscription lifecycle management, Redis multi-instance caching, transactional audit trails, and the Super Admin user interface.

## 2. Core Architectural Principles

1. **Server-Authoritative Commercial Safety:**
   - Client applications never calculate financial terms or determine publication readiness.
   - Plan versions and price changes are drafted in complete isolation from the public catalog.
   - A draft plan price modification (e.g., ₹999/month to ₹1,499/month) cannot be resolved by checkout sessions or public catalog queries.
   - Existing active subscriptions are contractually locked to their initial agreed rate and plan version. They are never silently repriced when a new version is published.
   - Historical invoices, credit ledgers, and payment transaction records remain strictly immutable.

2. **Controlled Publication Lifecycle Finite State Machine (FSM):**
   ```
   [DRAFT] <───────────────────────────── (Revert on Reject / Resumed Editing)
      │
      ▼ (Server-side Validation)
   [VALIDATED]
      │
      ├──────────────────────────────────────────┐ (If Approval Required)
      │                                          ▼
      │                                  [PENDING_APPROVAL]
      │                                          │
      │                                          ▼ (Reviewer Approval - Separation of Duties)
      ├──────────────────────────────────────────┘
      │
      ├───────────────────────┐ (If Future Effective Date)
      │                       ▼
      │                  [SCHEDULED]
      │                       │
      │ (Immediate Publish)   ▼ (Automated Worker at Scheduled Time)
      ▼                       ▼
   [PUBLISHED] ────────────────────────── (Previous active version superseded/retired)
      │
      ▼ (Sunset Notice)
   [DEPRECATED] ── (Hidden from new checkouts; existing renewals preserved)
      │
      ▼ (All active subscriptions migrated or terminated)
   [RETIRED]
   ```

3. **Separation of Duties (Four-Eyes Principle):**
   - When `approval_required_for_publication` is enabled and `allow_self_approval` is disabled, the system enforces that the author (`createdBy` or `updatedBy`) cannot approve their own draft version (`AccessDeniedException`).
   - Approval records the authenticated reviewer, timestamp, and sign-off justification.

4. **Deterministic Redis Cache Invalidation:**
   - Public catalog endpoints query through `SubscriptionCacheService`.
   - Upon immediate or scheduled publication, the system calls `subscriptionCacheService.invalidateCatalog(...)`, bumping generation tokens to eliminate stale cache reads across distributed instances.

5. **Full Auditability:**
   - Every sensitive administrative operation records an audit event in `BillingAuditTrailService` under category `PLAN_PRICING`.
