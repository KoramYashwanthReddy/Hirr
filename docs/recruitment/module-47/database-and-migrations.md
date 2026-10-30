# Database & Migration Report — Salary Transparency & Offer Comparison

## 1. Migration Overview

- **Migration File**: `src/main/resources/db/manual/V111_1__salary_transparency_and_offer_comparison_workspace.sql`
- **Domain**: `RECRUITMENT_COMPENSATION_TRANSPARENCY`
- **Database Engine**: PostgreSQL 15+ compatible
- **Compatibility**: Non-destructive, forward-compatible, expand-contract compliant.

---

## 2. Table Definition: `candidate_saved_comparisons`

```sql
CREATE TABLE IF NOT EXISTS candidate_saved_comparisons (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    notes VARCHAR(2000),
    items_json TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cand_saved_comp_candidate_id 
    ON candidate_saved_comparisons(candidate_id);

CREATE INDEX IF NOT EXISTS idx_cand_saved_comp_cand_created 
    ON candidate_saved_comparisons(candidate_id, created_at DESC);
```

---

## 3. Storage Strategy & Drift Prevention

Rather than cloning entire snapshots of job descriptions and offer terms into `candidate_saved_comparisons`, the table stores a compact JSON array of references:
```json
[
  { "sourceType": "JOB_ADVERTISEMENT", "sourceId": 101 },
  { "sourceType": "PERSONAL_OFFER", "sourceId": 201 }
]
```

**Benefits**:
1. **Zero Data Drift**: If an offer is renegotiated, extended, or expired, the saved workspace immediately reflects current reality upon load.
2. **Confidentiality Enforcement**: When opening a saved comparison, current authorization is re-verified. If a candidate is no longer authorized to view a withdrawn offer, it cannot be leaked from stale cache.
3. **Storage Efficiency**: Workspaces require negligible disk storage.

