# Module 54: Recruiter Talent Pools & Pipeline Management

## 1. Overview
Talent pools enable recruitment organizations to organize, categorize, tag, and track candidate relationships across current and future hiring cycles without being bound to an open job requisition.

---

## 2. Pool Capabilities & Lifecycles

### 2.1 Creation & Categorization
- Pools are scoped strictly to the hiring company tenant.
- Standard categories include:
  - `ENGINEERING`
  - `DESIGN`
  - `PRODUCT`
  - `FUTURE_PIPELINE`
  - `SILVER_MEDALISTS` (final-stage candidates who were not extended an offer on a specific requisition but are pre-qualified for future openings)
  - `GENERAL`
- Active pool names must be unique within the company.

### 2.2 Pool Membership & Lifecycle
- Candidate members are added to a pool with an explicit `source` (`MANUAL`, `SAVED_COHORT`, or `REDISCOVERY`) and an optional `inclusion_reason`.
- Duplicate active memberships for the same candidate in the same pool are prevented by the unique partial database index:
  ```sql
  CREATE UNIQUE INDEX uq_talent_pool_active_member ON talent_pool_members (pool_id, candidate_user_id) WHERE status = 'ACTIVE';
  ```
- When a candidate is removed from a pool, the membership status transitions to `REMOVED`, capturing the removal timestamp and the ID of the recruiter who removed them.

### 2.3 Member Tags
- Recruiters can assign multi-value tags to candidates within pools (e.g. `high-priority`, `distributed-systems`, `staff-potential`).
- Tags are automatically normalized (trimmed and lowercased) and indexed for high-speed cohort filtering.

### 2.4 Recruiter Candidate Notes
- Recruiters can attach structured notes to candidates across the company's recruitment operations.
- Notes support granular visibility:
  - `TEAM`: Visible to all recruiters and hiring managers in the company.
  - `PRIVATE`: Restricted exclusively to the authoring recruiter.
- Recruiter notes are strictly confidential to the hiring organization and are never visible to the candidate.

### 2.5 Activity Timeline & Auditing
Every significant mutation to a talent pool triggers an auditable log entry in `talent_pool_activity_logs`:
- `POOL_CREATED`
- `POOL_UPDATED`
- `POOL_ARCHIVED`
- `CANDIDATE_ADDED`
- `CANDIDATE_REMOVED`
- `TAG_ADDED`
- `TAG_REMOVED`
- `NOTE_ADDED`

