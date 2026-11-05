# Data Retention, Privacy, and Pruning Policies

## 1. Compliance & Privacy Boundaries

- **User Isolation**: A user can only inspect, filter, or delete their own search execution history (`user_id = principal.getId()`).
- **Tenant Isolation**: When operating within an enterprise context, company-scoped queries are partitioned by `company_id`.
- **Exclusion of Keystrokes**: Autocomplete keystrokes and suggestions are never stored in `search_execution_histories`.

---

## 2. Retention Window & Pruning

- **90-Day Retention**: By default, search execution records expire 90 days after execution.
- **Automated Sweeper**: `SearchHistoryService.pruneOldHistory(90)` deletes records where `executed_at < NOW() - 90 days`.
- **Right to Erasure (GDPR / CCPA)**: Calling `DELETE /api/v1/search/history` permanently purges the user's entire history across all tenant shards immediately.

