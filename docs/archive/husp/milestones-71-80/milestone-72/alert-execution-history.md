# HirrApp Unified Search Platform (HUSP) — Module 72
## Alert Execution History & Audit Ledger

### 1. Overview

To maintain enterprise transparency, compliance, and observability, every evaluation of an automated search alert is immutably recorded in the `search_alert_execution_history` table.

Recruiters, hiring teams, and job seekers can inspect the audit trail via the Frontend Alert History Modal or via the REST endpoint:
`GET /api/v1/search/saved/{searchId}/history`

### 2. Schema

```sql
CREATE TABLE IF NOT EXISTS search_alert_execution_history (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(64) NOT NULL UNIQUE,
    saved_search_id BIGINT NOT NULL REFERENCES search_saved_searches(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL,
    started_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    total_matches INT NOT NULL DEFAULT 0,
    new_matches_count INT NOT NULL DEFAULT 0,
    notification_status VARCHAR(50) NOT NULL DEFAULT 'NOT_SENT',
    failure_reason VARCHAR(1000)
);

CREATE INDEX IF NOT EXISTS idx_alert_hist_search_started
    ON search_alert_execution_history(saved_search_id, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_alert_hist_user
    ON search_alert_execution_history(user_id);
CREATE INDEX IF NOT EXISTS idx_alert_hist_status
    ON search_alert_execution_history(status);
```

### 3. Execution Status Codes

| Status | Meaning |
|---|---|
| `RUNNING` | Evaluation is currently executing in background or user request. |
| `COMPLETED` | Evaluation finished successfully; new results (if any) delivered. |
| `COMPLETED_WITH_ERRORS` | Evaluation found new results but notification dispatch failed. |
| `FAILED` | Evaluation failed due to search engine or timeout exception. |
| `SKIPPED` | Evaluation skipped due to lock contention or disabled alert. |

### 4. Audit Metadata Captured

Each execution entry records:
- Unique `executionId` (e.g. `exec_3f91a789bc...`).
- Timestamp of execution initiation (`startedAt`) and completion (`completedAt`).
- Total match count in canonical search index (`totalMatches`).
- Count of newly matched documents (`newMatchesCount`).
- Notification dispatch outcome (`notificationStatus`).
- Detailed diagnostic error message (`failureReason`) if an issue occurs.

