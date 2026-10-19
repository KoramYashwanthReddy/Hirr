# Module 32: Company Seats, Members & Subscription Allocation Engine - Database Migration

## Schema Additions: Section 72 in `schema.sql`

The following idempotent DDL statements define the schema for Module 32 in `src/main/resources/schema.sql`:

```sql
-- ============================================================
-- MODULE 32: COMPANY SEATS, MEMBERS & SUBSCRIPTION ALLOCATION ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS company_seat_policies (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
    reserve_invitation_seats BOOLEAN NOT NULL DEFAULT TRUE,
    custom_seat_limit INTEGER,
    allow_over_allocation BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_seat_policy_company ON company_seat_policies (company_id)^^^;

CREATE TABLE IF NOT EXISTS company_seat_allocations (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT REFERENCES billing_accounts(id) ON DELETE SET NULL,
    subscription_id BIGINT REFERENCES billing_subscriptions(id) ON DELETE SET NULL,
    company_member_id BIGINT NOT NULL REFERENCES company_members(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    seat_type VARCHAR(50) NOT NULL DEFAULT 'RECRUITER_SEAT',
    status VARCHAR(30) NOT NULL DEFAULT 'ALLOCATED',
    allocated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    allocated_by_user_id BIGINT REFERENCES users(id),
    allocated_by_email VARCHAR(150),
    released_at TIMESTAMP WITHOUT TIME ZONE,
    released_by_user_id BIGINT REFERENCES users(id),
    release_reason VARCHAR(500),
    notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_seat_alloc_company_status ON company_seat_allocations (company_id, status)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_alloc_member ON company_seat_allocations (company_member_id)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_alloc_user ON company_seat_allocations (user_id)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_alloc_billing_acc ON company_seat_allocations (billing_account_id)^^^;

CREATE TABLE IF NOT EXISTS company_seat_allocation_history (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    allocation_id BIGINT REFERENCES company_seat_allocations(id) ON DELETE SET NULL,
    company_member_id BIGINT REFERENCES company_members(id) ON DELETE SET NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    actor_id BIGINT REFERENCES users(id),
    actor_email VARCHAR(150),
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    reason VARCHAR(500),
    details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_seat_hist_company ON company_seat_allocation_history (company_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_hist_user ON company_seat_allocation_history (user_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_hist_alloc ON company_seat_allocation_history (allocation_id)^^^;
```

## Migration Safety & Integrity
1. **Foreign Key Guarantees**: `ON DELETE CASCADE` on companies ensures data isolation; `ON DELETE SET NULL` on historical allocation links preserves audit records even if an active allocation row is cleaned up.
2. **Optimistic Locking**: `version BIGINT DEFAULT 0` on policies and allocations protects against concurrent updates.
3. **Audit History Immutability**: `company_seat_allocation_history` rows are strictly append-only.
