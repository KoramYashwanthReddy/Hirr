# Module 32: Concurrency, Tenant Isolation & Role-Based Security

## 1. Concurrency Protection Strategy

Under concurrent seat allocation requests (e.g. Scenario A: 1 available seat with 2 administrators submitting concurrent allocation requests for different members), Module 32 guarantees that committed active allocations never exceed the enforced seat capacity.

### Mechanics:
1. **JVM Barrier**: `ConcurrentHashMap<Long, Object> companyLocks` synchronizes threads by `companyId`, ensuring serial evaluation of capacity within the JVM.
2. **Pessimistic Database Lock**: `CompanyRepository.findByIdForUpdate(companyId)` issues `SELECT FOR UPDATE` on the company row inside the Spring `@Transactional` boundary, preventing race conditions across multi-node clusters.
3. **Atomic Verification**: Total capacity is evaluated dynamically against active allocations (`countByCompanyIdAndStatus`) and active unexpired reservations.
4. **Result**: Exactly one transaction successfully persists the allocation and history; the second transaction encounters `SeatCapacityExceededException` (HTTP 409 Conflict) and rolls back cleanly.

---

## 2. Tenant Isolation & IDOR Protection

All operations are guarded by `BillingOwnershipGuard`:
- Every request validates that the caller is authenticated and an active member of `companyId`.
- Members belonging to other organizations are denied with `TenantAccessViolationException` (HTTP 403 Forbidden).
- Cross-tenant injection attacks (e.g. passing a member ID from Company B when allocating in Company A) are rejected with `IneligibleSeatMemberException` (HTTP 400 Bad Request).

---

## 3. Role-Based Access Control (RBAC) Matrix

| Operation | Company Owner | Company Admin | Recruiter / Hiring Mgr | Super Admin |
| :--- | :--- | :--- | :--- | :--- |
| **View Seat Inventory** | Allowed | Allowed | Denied (403) | Allowed |
| **Allocate Seat** | Allowed | Allowed | Denied (403) | Allowed |
| **Release Seat** | Allowed | Allowed | Denied (403) | Allowed |
| **Reassign Seat** | Allowed | Allowed | Denied (403) | Allowed |
| **View History** | Allowed | Allowed | Denied (403) | Allowed |
| **Update Policy** | Allowed | Allowed | Denied (403) | Allowed |
| **Adjust Custom Limit** | Denied (403) | Denied (403) | Denied (403) | Allowed |
| **Directory Oversight** | Denied (403) | Denied (403) | Denied (403) | Allowed |

---

## 4. Member Departure & Offboarding

When a member leaves or is removed from the company:
- `releaseSeatForMember(companyId, memberId, reason)` is triggered.
- All active allocations for that member transition to `REVOKED`.
- Allocation history is preserved with action `REVOKED` and actor `SYSTEM_OFFBOARDING`.
- Capacity is automatically restored to the available pool.
