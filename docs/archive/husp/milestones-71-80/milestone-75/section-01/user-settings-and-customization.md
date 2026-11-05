# HUSP Module 75: User Settings and Customization

## Workspace User Preferences and Layout Customization

### 1. User Settings Entity

Stored in `search_workspace_user_settings`:
- `user_id`: Unique user key
- `tenant_id`: Tenant context
- `default_view`: Default tab upon opening workspace (`OVERVIEW`, `COLLECTIONS`, `LIBRARY`, `ACTIVITY`)
- `preferred_sort`: Default sorting order in the resource library (`MODIFIED_DESC`, `NAME_ASC`, `CREATED_DESC`, etc.)
- `default_collection_id`: Optional target collection for quick saving
- `compact_view`: Boolean toggle controlling dense layout mode for resource cards
- `updated_at`: Timestamp of latest modification

---

### 2. Customization Options

| Setting | Type | Allowed Values | Default |
| :--- | :--- | :--- | :--- |
| `defaultView` | Enum | `OVERVIEW`, `COLLECTIONS`, `LIBRARY`, `ACTIVITY` | `OVERVIEW` |
| `preferredSort` | Enum | `MODIFIED_DESC`, `NAME_ASC`, `NAME_DESC`, `CREATED_DESC`, `MOST_FREQUENT` | `MODIFIED_DESC` |
| `defaultCollectionId` | String | Valid collection ID or null | `null` |
| `compactView` | Boolean | `true`, `false` | `false` |

---

### 3. Client Storage & Fallbacks

When a user opens the Search Workspace, `getUserSettings()` is queried to restore layout configurations. If no settings exist yet, the backend automatically seeds a default row with `defaultView = OVERVIEW` and `preferredSort = MODIFIED_DESC`.

