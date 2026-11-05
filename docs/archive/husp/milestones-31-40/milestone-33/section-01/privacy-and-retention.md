# Module 33 — Privacy, Security, and Data Retention Design

## 1. Privacy Principles
Search queries often contain sensitive data (names, salary ranges, internal project codes, personal interests). Module 33 incorporates comprehensive privacy safeguards:

1. **User Ownership & Isolation**:
   - Recent search records are strictly partitioned by `user_id`.
   - Access to `/api/v1/search/recent` requires valid JWT claims resolving to a `SearchPrincipal`.
   - Users cannot inspect, modify, or delete history records belonging to other users.
   - Deletion checks combine `id` and `user_id`. Attempting to delete another user's search entry returns `404 Not Found` rather than `403 Forbidden` to prevent object existence enumeration.

2. **Popular Query Anonymization & Aggregation**:
   - Popular search tables store aggregated query counts, never associating individual user IDs with popular terms.
   - **Minimum Unique User Threshold (`minUniqueUsers = 2`)**: A query must be submitted by at least 2 distinct users before it can appear in popular search results or suggestions.
   - Single-user idiosyncratic queries are blocked from cross-user exposure.
   - Exact volume numbers (`searchCount`, `uniqueUsersCount`) are omitted from client-facing responses; only relative ranking (`rank = 1, 2, 3...`) is returned.

3. **Multi-Tenant Boundary Enforcement**:
   - Queries executed within an enterprise tenant context (`tenant_id = 'tenant-xyz'`) are segregated in the popular search tables under that `tenant_id`.
   - Tenant-specific popular terms are never exposed to public or other tenant users.

## 2. Retention & Automated Pruning
Data accumulation is managed through automated, scheduled lifecycle policies:

1. **Per-User Bounded History**:
   - Configured via `hyrrapp.search.history.max-entries-per-user` (default: 20).
   - Upon recording a new search, if the user's total history exceeds 20 items, the oldest entries (sorted by `created_at ASC`) are immediately deleted.

2. **Time-Based Expiration (`retentionDays`)**:
   - Configured via `hyrrapp.search.history.retention-days` (default: 30 days).
   - Any recent search entries with `created_at < (now - retentionDays)` are eligible for deletion.
   - Service method `pruneExpiredHistory()` executes:
     ```java
     Instant threshold = Instant.now().minus(properties.getRetentionDays(), ChronoUnit.DAYS);
     int deleted = recentSearchHistoryRepository.deleteByCreatedAtBefore(threshold);
     ```
   - Can be triggered on a scheduled cron background job or maintenance worker.

3. **Explicit Right to be Forgotten (GDPR / CCPA)**:
   - Full history deletion is instantly available via `DELETE /api/v1/search/recent`.
   - All rows matching `user_id` are permanently removed from PostgreSQL within an atomic transaction.

