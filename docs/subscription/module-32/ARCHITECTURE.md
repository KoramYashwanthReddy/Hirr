# Module 32: Company Seats, Members & Subscription Allocation Engine

## Architectural Overview

Module 32 delivers an enterprise-grade, tenant-isolated seat inventory, allocation, and member lifecycle engine for the HirrApp multi-tenant SaaS application. It integrates company subscription entitlements with individual company team memberships to guarantee authoritative capacity enforcement, prevent over-allocation, and maintain audit records of every allocation event.

---

## 1. Domain Model & Core Concepts

### 1.1 Authoritative Seat Inventory
- **Total Permitted Seats**: Determined strictly on the server:
  1. `CompanySeatPolicyEntity.customSeatLimit`: If explicitly configured (e.g. by Super Admin override or bespoke contract).
  2. Active Subscription: Evaluated against subscription plan tier (`ENTERPRISE` = -1 unlimited, `PRO` = 10, default paid = 3).
  3. Default Tier: Fallback to baseline company expected recruiters / free quota (1 seat).
- **Allocated Seats**: Total count of active allocations (`SeatAllocationStatus.ALLOCATED`) for the organization.
- **Reserved Seats**: When `reserveInvitationSeats = true` (default), pending unexpired invitations consume seat capacity to prevent race conditions during candidate onboarding.
- **Available Seats**: `Math.max(0, Total - Allocated - Reserved)` (or `-1` if unlimited).
- **Over-Allocation**: If a downgrade or limit reduction drops total capacity below current allocations, existing seats remain intact (`isOverAllocated = true`, `overAllocatedCount = Allocated - Total`), but new allocations are rejected with `409 Conflict (SeatCapacityExceededException)`.

---

## 2. Key Entities

1. **`CompanySeatPolicyEntity` (`company_seat_policies`)**:
   - Organization-specific seat policy settings.
   - `reserveInvitationSeats` (default `true`): Whether pending invitations reserve capacity.
   - `customSeatLimit`: Super Admin override for custom contracts or pilots.
   - `allowOverAllocation`: Flag for grandfathered or soft-limit policies.

2. **`CompanySeatAllocationEntity` (`company_seat_allocations`)**:
   - Represents an allocated seat to a specific `CompanyMember` and `User`.
   - References `Company`, `BillingAccount`, `Subscription`, `CompanyMember`, and `User`.
   - Lifecycle Statuses: `ALLOCATED`, `SUSPENDED`, `RELEASED`, `REVOKED`.
   - Optimistic locking via `version`.

3. **`CompanySeatAllocationHistoryEntity` (`company_seat_allocation_history`)**:
   - Immutable audit trail recording every state change, actor, reason, and transition.
   - Actions: `ALLOCATED`, `RELEASED`, `REASSIGNED`, `REVOKED`, `SUSPENDED`, `CAPACITY_ADJUSTED`.

---

## 3. High-Contention Concurrency Architecture

- **In-JVM Barrier**: `ConcurrentHashMap<Long, Object> companyLocks` synchronizes threads targeting the same company, ensuring atomic calculation and persistence.
- **Pessimistic DB Row Lock**: `CompanyRepository.findByIdForUpdate(companyId)` locks the company row during transactions in multi-instance environments.
- **Atomic Verification**: Total capacity vs. consumed seats (allocated + reserved) is verified inside the locked critical section before persisting `CompanySeatAllocationEntity`.
