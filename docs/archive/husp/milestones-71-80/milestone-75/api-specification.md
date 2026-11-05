# HUSP Module 75: REST API Specification

## Search Workspace Endpoints (`/api/v1/search/workspace`)

All endpoints require authentication via Bearer token or principal headers. Multi-tenancy and user ownership are enforced on every request.

---

### 1. Workspace Overview

#### `GET /api/v1/search/workspace/overview`
Retrieves consolidated workspace statistics, pinned quick-access items, starred favorites, recent collections, and user preferences.

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Workspace overview retrieved successfully",
  "data": {
    "totalSavedSearches": 12,
    "totalTemplates": 5,
    "activeAlerts": 3,
    "totalReports": 8,
    "totalCollections": 4,
    "totalPinned": 2,
    "totalFavorites": 6,
    "pinnedResources": [ ... ],
    "favoriteResources": [ ... ],
    "recentActivity": [ ... ],
    "recentCollections": [ ... ],
    "settings": {
      "defaultView": "OVERVIEW",
      "preferredSort": "MODIFIED_DESC",
      "defaultCollectionId": null,
      "compactView": false
    }
  }
}
```

---

### 2. Collection Management

#### `GET /api/v1/search/workspace/collections`
Returns all collections created by the authenticated user, ordered by `updatedAt DESC`.

#### `POST /api/v1/search/workspace/collections`
Creates a new search workspace collection.

**Request Body:**
```json
{
  "name": "Q1 Executive Engineering Search",
  "description": "Shortlisted candidate searches and templates",
  "color": "#0A66C2",
  "icon": "briefcase"
}
```

#### `GET /api/v1/search/workspace/collections/{collectionId}`
Retrieves collection details and all contained items with resolved titles, descriptions, and statuses.

#### `PUT /api/v1/search/workspace/collections/{collectionId}`
Updates collection name, description, color, or icon.

#### `DELETE /api/v1/search/workspace/collections/{collectionId}`
Deletes the collection and purges item links. Underlying saved searches and templates are preserved.

#### `POST /api/v1/search/workspace/collections/{collectionId}/items`
Adds a search resource to the collection after validating ownership.

**Request Body:**
```json
{
  "resourceType": "SAVED_SEARCH",
  "resourceId": "ss_91a0c84fe2",
  "notes": "Primary search pipeline for Tech Leads"
}
```

#### `DELETE /api/v1/search/workspace/collections/{collectionId}/items/{itemId}`
Removes an item from the collection.

#### `PUT /api/v1/search/workspace/collections/{collectionId}/reorder`
Reorders items within the collection based on an ordered array of item IDs.

---

### 3. Preferences, Favorites, and Pinning

#### `POST /api/v1/search/workspace/preferences`
Toggles favorite and/or pinned status for a specific resource.

**Request Body:**
```json
{
  "resourceType": "SEARCH_TEMPLATE",
  "resourceId": "tmpl_eng_lead",
  "favorite": true,
  "pinned": true
}
```

#### `GET /api/v1/search/workspace/favorites`
Lists all favorite items marked by the user.

#### `GET /api/v1/search/workspace/pinned`
Lists all pinned quick-access items.

---

### 4. Unified Resource Library & Search

#### `GET /api/v1/search/workspace/resources`
Unified search and filtering across all resource types (`SAVED_SEARCH`, `SEARCH_TEMPLATE`, `SEARCH_REPORT`, `SEARCH_COLLECTION`).

**Query Parameters:**
- `query` (string, optional): Search term matching title, description, domain, or category
- `type` (enum, optional): Filter by `WorkspaceResourceType`
- `favoriteOnly` (boolean, optional): Filter for starred resources
- `pinnedOnly` (boolean, optional): Filter for pinned items
- `sort` (enum, optional): `NAME_ASC`, `NAME_DESC`, `CREATED_DESC`, `MODIFIED_DESC`, `LAST_ACCESSED_DESC`, `MOST_FREQUENT`

---

### 5. Activity, Settings, and Access Tracking

#### `GET /api/v1/search/workspace/activity?limit=20`
Consolidated activity feed showing recent executions, exports, and template updates.

#### `GET /api/v1/search/workspace/settings`
Retrieves workspace user preferences.

#### `PUT /api/v1/search/workspace/settings`
Updates default view (`OVERVIEW`, `COLLECTIONS`, `LIBRARY`, `ACTIVITY`), preferred sort order, and compact card mode.

#### `POST /api/v1/search/workspace/resources/{type}/{resourceId}/access`
Records resource access telemetry (`lastAccessedAt` and `accessCount`).

