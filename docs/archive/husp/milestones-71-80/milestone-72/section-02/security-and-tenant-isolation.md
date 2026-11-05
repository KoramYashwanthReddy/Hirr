# HirrApp Unified Search Platform (HUSP) — Module 72
## Security and Multi-Tenant Isolation

### 1. Principle of Isolation

Saved searches and search alerts operate strictly within the authenticated principal's identity and organizational tenant boundaries:
1. **Ownership Enforcement**:
   - Every saved search records `owner_user_id` and `tenant_id`.
   - All mutate, execute, history, and delete endpoints enforce ownership check:
     `savedSearch.getOwnerUserId().equals(principal.getId())`
   - Unauthorized attempts yield `ResourceNotFoundException` or `AccessDeniedException`, preventing ID enumeration or cross-tenant visibility.
2. **Deterministic Search Authorization**:
   - When a saved search is executed (either on-demand or via the automated alert worker), it runs through HUSP's access-controlled search orchestration.
   - Candidates or confidential requisitions that the user does not have permission to view are filtered out before results are evaluated or delivered.
3. **Structured Query Sanitization**:
   - Search definitions are serialized into structured JSON conforming to `SavedSearchCriteriaDto`.
   - Raw OpenSearch/Elasticsearch query fragments, SQL scripts, Lucene syntax injection, and regex bombs are rejected during schema validation.

### 2. Rate Limiting and Quota Protection
- Background schedulers process due alerts in bounded pages of 50 to prevent memory spikes.
- Background worker concurrency is controlled via Redis locks (`husp:alert:lock:{id}`).
- Users can have up to 100 active saved searches per account.

