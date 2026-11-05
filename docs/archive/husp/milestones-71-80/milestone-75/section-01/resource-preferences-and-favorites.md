# HUSP Module 75: Resource Preferences and Favorites

## Starring, Pinning, and Resource Access Telemetry

### 1. Unified Resource Preferences

Preferences allow users to customize their interaction with any HUSP resource without altering the underlying resource entities.

Stored in `search_workspace_resource_preferences`:
- `user_id`: Tenant user identifier
- `resource_type`: `SAVED_SEARCH`, `SEARCH_TEMPLATE`, `SEARCH_REPORT`, etc.
- `resource_id`: String identifier
- `is_favorite`: Boolean starring flag
- `is_pinned`: Boolean pinning flag
- `access_count`: Cumulative access counter
- `last_accessed_at`: High-precision timestamp of last access

---

### 2. Preference Toggling Workflow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Workspace UI
    participant Ctrl as SearchWorkspaceController
    participant Svc as SearchWorkspaceService
    participant Repo as SearchWorkspaceResourcePreferenceRepository

    User->>UI: Click Star / Pin Button
    UI->>Ctrl: POST /api/v1/search/workspace/preferences
    Ctrl->>Svc: toggleResourcePreference(principal, request)
    Svc->>Repo: findByUserIdAndResourceTypeAndResourceId(...)
    alt Exists
        Svc->>Repo: Update favorite/pinned and updatedAt
    else New
        Svc->>Repo: Insert new preference record
    end
    Svc-->>Ctrl: Return resolved WorkspaceResourceItemDto
    Ctrl-->>UI: 200 OK with updated state
    UI-->>User: Immediate UI star/pin animation
```

---

### 3. Access Tracking Telemetry

Whenever a user executes or views a saved search, template, or report from the workspace, the frontend issues a lightweight background notification:
```http
POST /api/v1/search/workspace/resources/{type}/{resourceId}/access
```
This updates `last_accessed_at = NOW()` and increments `access_count`, driving intelligent "Recently Accessed" and "Most Frequent" sort orders.

