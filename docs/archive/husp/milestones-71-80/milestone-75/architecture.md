# HUSP Module 75: Architecture Specification

## Search Workspace and Reusable Search Management

### 1. Architectural Overview

Module 75 introduces the **Search Workspace Layer** within the Hirr Unified Search Platform (HUSP). Rather than creating duplicate storage or isolated silos for search-related resources, Module 75 acts as a centralized aggregation, organization, and access control plane over previously implemented search capabilities:
- **Module 71**: Personalized search preferences (`UserSearchPreferences`)
- **Module 72**: Saved searches and automated alerts (`SavedSearch`, `SearchAlertDelivery`)
- **Module 73**: Search execution history and reusable templates (`SearchExecutionHistory`, `SearchTemplate`)
- **Module 74**: Search result exports and report files (`SearchReport`, `SearchExportJob`)

```mermaid
graph TD
    UI[Unified Search Workspace UI] --> Controller[SearchWorkspaceController]
    Controller --> Service[SearchWorkspaceService]
    
    subgraph Module 75 Workspace Storage
        Service --> ColRepo[SearchWorkspaceCollectionRepository]
        Service --> ColItemRepo[SearchWorkspaceCollectionItemRepository]
        Service --> PrefRepo[SearchWorkspaceResourcePreferenceRepository]
        Service --> SetRepo[SearchWorkspaceUserSettingsRepository]
    end
    
    subgraph Authoritative HUSP Subsystems
        Service --> SS[SavedSearchRepository]
        Service --> Tmpl[SearchTemplateRepository]
        Service --> Rpt[SearchReportRepository]
        Service --> Hist[SearchExecutionHistoryRepository]
    end
```

---

### 2. Core Architectural Principles

1. **Non-Destructive Aggregation & Reference Integrity**:
   - Collections hold references (`resourceType`, `resourceId`) to underlying entities.
   - Deleting a collection or removing an item from a collection **never** deletes the underlying saved search, template, or report.
2. **Multi-Tenant Isolation & Ownership Enforcement**:
   - Every workspace collection, item, preference, and setting is strictly bound to `(tenant_id, user_id)`.
   - Access attempts against resources owned by another user/tenant trigger immediate access rejection.
3. **Dynamic Resource Resolution**:
   - When displaying collection items or favorite lists, the workspace layer dynamically retrieves current titles, descriptions, and statuses from the authoritative repositories.
   - If an underlying resource was deleted independently, the workspace marks it as `status = "UNAVAILABLE"` with title `"[Deleted Resource]"` without crashing or dropping data.
4. **Decoupled User Preferences & Access Telemetry**:
   - Favorites (`isFavorite`), pins (`isPinned`), and access timestamps (`lastAccessedAt`) are tracked in `search_workspace_resource_preferences`.
   - Recording an access event touches `lastAccessedAt` and increments `accessCount` without modifying the core resource schema.

