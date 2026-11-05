# HirrApp Unified Search Platform (HUSP) — Module 64
## Context Lifecycle and Session Management Specification

### 1. Lifecycle States & Transitions
Search session context undergoes explicit lifecycle transitions:

```mermaid
stateDiagram-v2
    [*] --> NON_EXISTENT
    NON_EXISTENT --> ACTIVE : INITIAL_SEARCH
    ACTIVE --> ACTIVE : ADD / REMOVE / EXCLUDE / REPLACE / NARROW
    ACTIVE --> RESTORED : RESTORE (Reverts to prior snapshot)
    RESTORED --> ACTIVE : Further Refinement
    ACTIVE --> RESET : RESET (Wipes query criteria)
    RESET --> ACTIVE : New Query
    ACTIVE --> EXPIRED : Inactivity > 2 Hours
    EXPIRED --> NON_EXISTENT : Purge
```

### 2. PostgreSQL Storage Schema
Context persistence is implemented in PostgreSQL:

#### 2.1. `search_session_contexts` (Active State)
- `id` (`BIGINT`, PK): Auto-incrementing identifier.
- `session_id` (`VARCHAR(128)`, NOT NULL): Unique session identifier.
- `user_id` (`BIGINT`, NOT NULL): Authenticated user ID.
- `tenant_id` (`BIGINT`, NOT NULL): Organization tenant ID.
- `domain` (`VARCHAR(50)`, NOT NULL): Active search domain.
- `raw_query` (`TEXT`): Latest input query.
- `compiled_boolean_query` (`TEXT`): Latest compiled Boolean expression.
- `structured_context_json` (`TEXT`): Full serialized `SearchContextStateDto`.
- `context_version` (`INTEGER`, NOT NULL): Monotonically increasing version number.
- `last_operation` (`VARCHAR(50)`, NOT NULL): Last refinement operation applied.
- `created_at` (`TIMESTAMP`, NOT NULL): Context creation timestamp.
- `updated_at` (`TIMESTAMP`, NOT NULL): Context modification timestamp.
- `expires_at` (`TIMESTAMP`, NOT NULL): Expiration timestamp (sliding 2-hour window).

#### 2.2. `search_session_context_snapshots` (Historical Audit & Rollback)
- `id` (`BIGINT`, PK)
- `session_id`, `user_id`, `tenant_id`, `context_version`
- `domain`, `raw_query`, `compiled_boolean_query`, `structured_context_json`
- `operation_applied` (`VARCHAR(50)`, NOT NULL)
- `created_at` (`TIMESTAMP`, NOT NULL)

### 3. Expiration and Purging Policies
1. **Sliding Window**: Every successful refinement extends `expires_at` by 2 hours from current time.
2. **Scheduled Cleanup**: A database query `DELETE FROM search_session_contexts WHERE expires_at < :now` periodically removes expired sessions.
3. **Session Reset**: Calling `POST /api/v1/search/context/reset` deletes active state and records a baseline reset event.

