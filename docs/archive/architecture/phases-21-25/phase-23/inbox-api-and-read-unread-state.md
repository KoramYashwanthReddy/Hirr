# Module 23 — Inbox API and Read/Unread State Management

## 1. API Endpoints and Contract Specifications

The Notification Inbox API is exposed under `/api/v1/notifications` with full tenant isolation, role-based authorization, and idempotent transitions.

| Method | Endpoint | Description | Idempotent |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/notifications` | Paginated notifications with optional status, category, and type filters | Yes |
| `GET` | `/api/v1/notifications/unread-count` | Authoritative count of unread notifications | Yes |
| `GET` | `/api/v1/notifications/{id}` | Single notification detail with tenant validation | Yes |
| `PATCH/POST/PUT` | `/api/v1/notifications/{id}/read` | Mark individual notification as read (`readAt = now()`) | Yes |
| `PATCH/POST/PUT` | `/api/v1/notifications/{id}/unread` | Revert notification to unread (`readAt = null`) | Yes |
| `POST` | `/api/v1/notifications/read-all` | Atomic bulk update marking all unread notifications read | Yes |
| `DELETE` | `/api/v1/notifications/{id}` | Logical dismissal (`DISMISSED` lifecycle state) | Yes |

---

## 2. Filtering Semantics and Resolution

The inbox query accepts three orthogonal dimensions:
1. **Status**:
   - `UNREAD`: Matches notifications where `readAt IS NULL`.
   - `READ`: Matches notifications where `readAt IS NOT NULL`.
   - `ALL` (or omitted): Ignores read status.
2. **Category**:
   - `RECRUITMENT`: Resolves to `INTERVIEW_INVITATION`, `OFFER_LETTER`, `STATUS_CHANGE`.
   - `APPLICATION`: Resolves to `APPLICATION_SUBMITTED`, `APPLICATION_STATUS_UPDATE`.
   - `SECURITY`: Resolves to `ACCOUNT_RECOVERY`, `SECURITY_ALERT`, `PASSWORD_CHANGED`.
   - `ADMINISTRATIVE`: Resolves to `COMPLIANCE_DIGEST`, `SYSTEM_ALERT`.
3. **Type**: Direct matching against `NotificationType` enum values.

---

## 3. Read and Unread State Transitions

```mermaid
stateDiagram-v2
    [*] --> Unread: Creation (readAt = null)
    Unread --> Read: markAsRead (readAt = Instant.now())
    Read --> Unread: markAsUnread (readAt = null)
    Unread --> Dismissed: deleteNotification (lifecycle = DISMISSED)
    Read --> Dismissed: deleteNotification (lifecycle = DISMISSED)
    Dismissed --> [*]
```

### Idempotency and Race Protection
- Repeated calls to `markAsRead` do not overwrite the initial `readAt` timestamp, preserving audit fidelity.
- Re-marking an already unread item as unread returns HTTP 200 with the unchanged unread resource.
- The `read-all` operation executes as an atomic bulk UPDATE in PostgreSQL:
  ```sql
  UPDATE notifications
  SET read_at = :now, updated_at = :now
  WHERE recipient_id = :userId
    AND (company_id = :companyId OR company_id IS NULL)
    AND read_at IS NULL
    AND lifecycle_status != 'DISMISSED'
  ```
- This avoids row-by-row N+1 updates and prevents deadlocks during concurrent web requests.

