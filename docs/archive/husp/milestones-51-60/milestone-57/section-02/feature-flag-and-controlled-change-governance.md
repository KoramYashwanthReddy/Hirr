# Module 57 — Feature Flags and Controlled Change Governance

## 1. Feature Flag Inventory and Defaults
Search feature flags provide dynamic operational kill switches without requiring code deployments:

| Flag Key | Purpose | Default State | Safe Fallback Behavior |
|---|---|---|---|
| `candidate-ranking-enabled` | Enables scoring for candidate profile search | `true` | Falls back to chronological sort (`updatedAt DESC`) |
| `job-ranking-enabled` | Enables scoring for job requisition search | `true` | Falls back to chronological sort (`postedAt DESC`) |
| `company-ranking-enabled` | Enables scoring for company search | `true` | Falls back to alphabetical sort (`name ASC`) |
| `document-ranking-enabled` | Enables scoring for document search | `true` | Falls back to chronological sort (`createdAt DESC`) |
| `cross-domain-diversification`| Blends multi-domain hits across top results | `true` | Returns results strictly ordered by raw score |
| `cross-domain-deduplication` | Deduplicates overlapping entity hits | `true` | Preserves all matching hits |

---

## 2. Governance Rules
- Flags are updated through `UpdateSearchConfigRequest.featureFlagUpdates`.
- Flag mutations increment the configuration version and are recorded in the audit trail.
- Toggling a flag invalidates search caches immediately to prevent stale cached query results from bypassing the toggled behavior.

