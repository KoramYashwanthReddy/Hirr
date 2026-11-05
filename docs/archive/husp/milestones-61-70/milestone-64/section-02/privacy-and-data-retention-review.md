# HirrApp Unified Search Platform (HUSP) — Module 64
## Data Privacy, Retention, and Expiration Review

### 1. Privacy Principles
The context processing engine observes strict privacy-by-design standards:
- **No Sensitive PII Persistence in Context**: Context records store only search terms, skills, locations, and filter values. Raw resume bodies, candidate contact details, or PII are never retained in context state.
- **No Inferential Profiling**: The engine only tracks explicit criteria entered by the user. It does not infer unstated demographic, religious, political, or sensitive personal attributes.

### 2. Retention and Cleanup Policy
1. **Sliding Session Expiration**:
   - `expires_at` is set to `LocalDateTime.now().plusHours(2)` upon each active refinement.
   - When a session has been idle for $> 2$ hours, it expires automatically.
2. **Automated Purging**:
   - Repository method `deleteExpiredContexts(cutoff)` enables automated scheduled cleanup of inactive records.
3. **User-Initiated Deletion**:
   - Calling `POST /reset` immediately purges active context records and history snapshots for that session.
   - User account deletion triggers cascade deletion of all associated session context records across `search_session_contexts` and `search_session_context_snapshots`.

